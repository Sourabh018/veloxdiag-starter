package com.veloxdiag.starter.model;

import java.time.LocalDateTime;

public class Telemetry {

    private String applicationName;
    private String endpoint;
    private String method;
    private Integer status;
    private Long durationMs;
    private LocalDateTime timestamp;

    // Added for N+1 query detection (Phase 1: data capture).
    // queryCount = number of SQL statements executed during this single request.
    // queryTimeMs = cumulative time spent in the database for this request.
    // Both are null/0 if Hibernate statistics aren't enabled on the monitored app.
    private Long queryCount;
    private Long queryTimeMs;

    public Telemetry() {
    }

    public String getApplicationName() {
        return applicationName;
    }

    public void setApplicationName(String applicationName) {
        this.applicationName = applicationName;
    }

    public String getEndpoint() {
        return endpoint;
    }

    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint;
    }

    public String getMethod() {
        return method;
    }

    public void setMethod(String method) {
        this.method = method;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public Long getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(Long durationMs) {
        this.durationMs = durationMs;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public Long getQueryCount() {
        return queryCount;
    }

    public void setQueryCount(Long queryCount) {
        this.queryCount = queryCount;
    }

    public Long getQueryTimeMs() {
        return queryTimeMs;
    }

    public void setQueryTimeMs(Long queryTimeMs) {
        this.queryTimeMs = queryTimeMs;
    }
}