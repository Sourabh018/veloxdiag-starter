package com.veloxdiag.starter.query;

import com.veloxdiag.starter.client.TelemetryClient;
import com.veloxdiag.starter.model.ConnectionPoolMetricsRequest;
import com.veloxdiag.starter.properties.VeloxDiagProperties;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Mocks HikariDataSource/HikariPoolMXBean directly rather than standing up
 * a real connection pool against a live database — the class under test
 * only ever reads pool statistics off these two objects, so a real JDBC
 * connection would add nothing but test flakiness and a DB dependency this
 * project's test scope doesn't otherwise need.
 */
@ExtendWith(MockitoExtension.class)
class ConnectionPoolMetricsCollectorTest {

    @Mock
    private HikariDataSource hikariDataSource;

    @Mock
    private HikariPoolMXBean poolMXBean;

    @Mock
    private TelemetryClient telemetryClient;

    private VeloxDiagProperties properties;

    @BeforeEach
    void setUp() {
        lenient().when(hikariDataSource.getHikariPoolMXBean()).thenReturn(poolMXBean);
        lenient().when(hikariDataSource.getMaximumPoolSize()).thenReturn(10);

        properties = new VeloxDiagProperties();
        properties.setApplicationName("CET_CELL");
        properties.setEnabled(true);
    }

    @Test
    void reportSafely_doesNothing_whenDisabled() {
        properties.setEnabled(false);
        ConnectionPoolMetricsCollector collector =
                new ConnectionPoolMetricsCollector(hikariDataSource, telemetryClient, properties);

        collector.reportSafely();

        verifyNoInteractions(telemetryClient);
    }

    @Test
    void reportSafely_sendsPoolSnapshot_matchingHikariMXBeanValues() {
        when(poolMXBean.getActiveConnections()).thenReturn(3);
        when(poolMXBean.getIdleConnections()).thenReturn(2);
        when(poolMXBean.getTotalConnections()).thenReturn(5);
        when(poolMXBean.getThreadsAwaitingConnection()).thenReturn(1);

        ConnectionPoolMetricsCollector collector =
                new ConnectionPoolMetricsCollector(hikariDataSource, telemetryClient, properties);

        collector.reportSafely();

        ArgumentCaptor<ConnectionPoolMetricsRequest> captor =
                ArgumentCaptor.forClass(ConnectionPoolMetricsRequest.class);
        verify(telemetryClient, times(1)).sendConnectionPoolMetrics(captor.capture());

        ConnectionPoolMetricsRequest request = captor.getValue();
        assertEquals("CET_CELL", request.getApplicationName());
        assertEquals(3, request.getActiveConnections());
        assertEquals(2, request.getIdleConnections());
        assertEquals(5, request.getTotalConnections());
        assertEquals(1, request.getThreadsAwaitingConnection());
        // maxPoolSize is captured once at construction time from
        // getMaximumPoolSize() — it's pool configuration, not a live stat
        // like the four above, so it isn't re-read from poolMXBean per tick.
        assertEquals(10, request.getMaxPoolSize());
        assertNotNull(request.getTimestamp());
    }

    @Test
    void reportSafely_swallowsException_soSchedulerNeverDies() {
        when(poolMXBean.getActiveConnections()).thenReturn(0);
        when(poolMXBean.getIdleConnections()).thenReturn(0);
        when(poolMXBean.getTotalConnections()).thenReturn(0);
        when(poolMXBean.getThreadsAwaitingConnection()).thenReturn(0);

        ConnectionPoolMetricsCollector collector =
                new ConnectionPoolMetricsCollector(hikariDataSource, telemetryClient, properties);
        doThrow(new RuntimeException("server unreachable"))
                .when(telemetryClient).sendConnectionPoolMetrics(any());

        // Must not throw — same @Scheduled-must-survive-failures contract
        // as JvmMetricsCollector.
        collector.reportSafely();

        verify(telemetryClient, times(1)).sendConnectionPoolMetrics(any());
    }
}