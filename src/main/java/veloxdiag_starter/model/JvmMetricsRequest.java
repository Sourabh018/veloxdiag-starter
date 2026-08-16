package com.veloxdiag.starter.model;

import java.time.LocalDateTime;

/**
 * Payload for POST /api/jvm-metrics — field names match
 * com.veloxdiag.server.entity.JvmMetrics on the server exactly, since
 * Spring binds the JSON body directly onto that entity there (same pattern
 * Telemetry/SlowQueryPlanRequest already follow).
 */
public class JvmMetricsRequest {

    private String applicationName;
    private Long heapUsedMb;
    private Long heapMaxMb;
    private Long gcPauseMsSinceLastReport;
    private Integer gcCountSinceLastReport;
    private LocalDateTime timestamp;

    public JvmMetricsRequest() {
    }

    public JvmMetricsRequest(String applicationName, Long heapUsedMb, Long heapMaxMb,
                              Long gcPauseMsSinceLastReport, Integer gcCountSinceLastReport,
                              LocalDateTime timestamp) {
        this.applicationName = applicationName;
        this.heapUsedMb = heapUsedMb;
        this.heapMaxMb = heapMaxMb;
        this.gcPauseMsSinceLastReport = gcPauseMsSinceLastReport;
        this.gcCountSinceLastReport = gcCountSinceLastReport;
        this.timestamp = timestamp;
    }

    public String getApplicationName() { return applicationName; }
    public void setApplicationName(String applicationName) { this.applicationName = applicationName; }

    public Long getHeapUsedMb() { return heapUsedMb; }
    public void setHeapUsedMb(Long heapUsedMb) { this.heapUsedMb = heapUsedMb; }

    public Long getHeapMaxMb() { return heapMaxMb; }
    public void setHeapMaxMb(Long heapMaxMb) { this.heapMaxMb = heapMaxMb; }

    public Long getGcPauseMsSinceLastReport() { return gcPauseMsSinceLastReport; }
    public void setGcPauseMsSinceLastReport(Long gcPauseMsSinceLastReport) { this.gcPauseMsSinceLastReport = gcPauseMsSinceLastReport; }

    public Integer getGcCountSinceLastReport() { return gcCountSinceLastReport; }
    public void setGcCountSinceLastReport(Integer gcCountSinceLastReport) { this.gcCountSinceLastReport = gcCountSinceLastReport; }

    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
}