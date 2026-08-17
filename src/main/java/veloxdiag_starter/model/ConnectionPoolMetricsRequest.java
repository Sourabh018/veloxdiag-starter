package com.veloxdiag.starter.model;

import java.time.LocalDateTime;

public class ConnectionPoolMetricsRequest {

    private String applicationName;
    private Integer activeConnections;
    private Integer idleConnections;
    private Integer totalConnections;
    private Integer threadsAwaitingConnection;
    private Integer maxPoolSize;
    private LocalDateTime timestamp;

    public ConnectionPoolMetricsRequest() {
    }

    public ConnectionPoolMetricsRequest(String applicationName, Integer activeConnections,
                                         Integer idleConnections, Integer totalConnections,
                                         Integer threadsAwaitingConnection, Integer maxPoolSize,
                                         LocalDateTime timestamp) {
        this.applicationName = applicationName;
        this.activeConnections = activeConnections;
        this.idleConnections = idleConnections;
        this.totalConnections = totalConnections;
        this.threadsAwaitingConnection = threadsAwaitingConnection;
        this.maxPoolSize = maxPoolSize;
        this.timestamp = timestamp;
    }

    public String getApplicationName() { return applicationName; }
    public void setApplicationName(String applicationName) { this.applicationName = applicationName; }

    public Integer getActiveConnections() { return activeConnections; }
    public void setActiveConnections(Integer activeConnections) { this.activeConnections = activeConnections; }

    public Integer getIdleConnections() { return idleConnections; }
    public void setIdleConnections(Integer idleConnections) { this.idleConnections = idleConnections; }

    public Integer getTotalConnections() { return totalConnections; }
    public void setTotalConnections(Integer totalConnections) { this.totalConnections = totalConnections; }

    public Integer getThreadsAwaitingConnection() { return threadsAwaitingConnection; }
    public void setThreadsAwaitingConnection(Integer threadsAwaitingConnection) { this.threadsAwaitingConnection = threadsAwaitingConnection; }

    public Integer getMaxPoolSize() { return maxPoolSize; }
    public void setMaxPoolSize(Integer maxPoolSize) { this.maxPoolSize = maxPoolSize; }

    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
}