package com.veloxdiag.starter.query;

import com.veloxdiag.starter.client.TelemetryClient;
import com.veloxdiag.starter.model.ConnectionPoolMetricsRequest;
import com.veloxdiag.starter.properties.VeloxDiagProperties;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

import javax.sql.DataSource;
import java.time.LocalDateTime;

public class ConnectionPoolMetricsCollector {

    private static final Logger logger = LoggerFactory.getLogger(ConnectionPoolMetricsCollector.class);

    private final HikariPoolMXBean poolMXBean;
    private final int maxPoolSize;
    private final TelemetryClient telemetryClient;
    private final VeloxDiagProperties properties;

    public ConnectionPoolMetricsCollector(DataSource dataSource, TelemetryClient telemetryClient,
                                           VeloxDiagProperties properties) {
        HikariDataSource hikariDataSource = (HikariDataSource) dataSource;
        this.poolMXBean = hikariDataSource.getHikariPoolMXBean();
        this.maxPoolSize = hikariDataSource.getMaximumPoolSize();
        this.telemetryClient = telemetryClient;
        this.properties = properties;
    }

    @Scheduled(fixedRate = 60_000)
    public void reportSafely() {
        if (!properties.isEnabled()) {
            return;
        }
        try {
            report();
        } catch (Exception e) {
            logger.warn("[VeloxDiag] Connection pool metrics capture failed: {}", e.getMessage());
        }
    }

    private void report() {
        ConnectionPoolMetricsRequest request = new ConnectionPoolMetricsRequest(
                properties.getApplicationName(),
                poolMXBean.getActiveConnections(),
                poolMXBean.getIdleConnections(),
                poolMXBean.getTotalConnections(),
                poolMXBean.getThreadsAwaitingConnection(),
                maxPoolSize,
                LocalDateTime.now());

        telemetryClient.sendConnectionPoolMetrics(request);
    }
}