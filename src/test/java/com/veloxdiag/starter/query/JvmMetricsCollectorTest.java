package com.veloxdiag.starter.query;

import com.veloxdiag.starter.client.TelemetryClient;
import com.veloxdiag.starter.model.JvmMetricsRequest;
import com.veloxdiag.starter.properties.VeloxDiagProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Covers the two things most likely to silently break without anyone
 * noticing (this class only ever runs on a 60s @Scheduled timer, never
 * exercised by a manual request the way TelemetryFilter is):
 *
 * 1. The disabled-flag short-circuit — veloxdiag.enabled=false must mean
 *    zero calls to TelemetryClient, not just "don't crash."
 * 2. The first-tick-reports-zero-delta behavior documented in
 *    JvmMetricsCollector's report() — MXBean totals are lifetime
 *    cumulative, so the very first report after construction must never
 *    report a misleading multi-day GC total as if it happened in one tick.
 *
 * Deliberately does NOT try to mock java.lang.management's static
 * ManagementFactory beans (would need a static-mocking library not in
 * this project's test dependencies) — instead relies on the real JVM's
 * beans, which is safe here because the two behaviors above hold
 * regardless of whatever GC activity the test JVM has actually done.
 */
@ExtendWith(MockitoExtension.class)
class JvmMetricsCollectorTest {

    @Mock
    private TelemetryClient telemetryClient;

    private VeloxDiagProperties properties;

    @BeforeEach
    void setUp() {
        properties = new VeloxDiagProperties();
        properties.setApplicationName("CET_CELL");
        properties.setEnabled(true);
    }

    @Test
    void reportSafely_doesNothing_whenDisabled() {
        properties.setEnabled(false);
        JvmMetricsCollector collector = new JvmMetricsCollector(telemetryClient, properties);

        collector.reportSafely();

        verifyNoInteractions(telemetryClient);
    }

    @Test
    void reportSafely_sendsPlausibleHeapSnapshot_withZeroDeltaOnFirstTick() {
        JvmMetricsCollector collector = new JvmMetricsCollector(telemetryClient, properties);

        collector.reportSafely();

        ArgumentCaptor<JvmMetricsRequest> captor = ArgumentCaptor.forClass(JvmMetricsRequest.class);
        verify(telemetryClient, times(1)).sendJvmMetrics(captor.capture());

        JvmMetricsRequest request = captor.getValue();
        assertEquals("CET_CELL", request.getApplicationName());
        assertNotNull(request.getTimestamp());
        assertTrue(request.getHeapUsedMb() >= 0, "heapUsedMb should never be negative");

        // The class's own contract: lastTotalGcTimeMs/lastTotalGcCount start
        // at 0, so previousTimeMs == 0 on the very first call, and the delta
        // is defined to be reported as 0 rather than the full lifetime total.
        assertEquals(0L, request.getGcPauseMsSinceLastReport().longValue());
        assertEquals(0, request.getGcCountSinceLastReport().intValue());
    }

    @Test
    void reportSafely_swallowsException_soSchedulerNeverDies() {
        JvmMetricsCollector collector = new JvmMetricsCollector(telemetryClient, properties);
        doThrow(new RuntimeException("server unreachable")).when(telemetryClient).sendJvmMetrics(org.mockito.ArgumentMatchers.any());

        // Must not throw — a @Scheduled method that throws stops its own
        // future executions, which would silently kill JVM reporting for
        // the app's whole lifetime after a single transient failure.
        collector.reportSafely();

        verify(telemetryClient, times(1)).sendJvmMetrics(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void reportSafely_doesNotCallClient_whenDisabledEvenAfterPriorEnabledCall() {
        JvmMetricsCollector collector = new JvmMetricsCollector(telemetryClient, properties);
        collector.reportSafely();
        verify(telemetryClient, times(1)).sendJvmMetrics(org.mockito.ArgumentMatchers.any());

        properties.setEnabled(false);
        collector.reportSafely();

        // Still exactly one call total — the second, disabled tick added none.
        verify(telemetryClient, times(1)).sendJvmMetrics(org.mockito.ArgumentMatchers.any());
    }
}