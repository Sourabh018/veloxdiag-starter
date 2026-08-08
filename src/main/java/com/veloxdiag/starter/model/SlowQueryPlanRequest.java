package com.veloxdiag.starter.model;

/**
 * Payload sent to POST /api/slow-query-plans on the VeloxDiag server.
 * Field names match SlowQueryPlanController.SlowQueryPlanRequest on the server
 * side exactly, since this gets serialized directly to JSON by RestTemplate.
 */
public class SlowQueryPlanRequest {

    private String applicationName;
    private String endpoint;
    private Long requestDurationMs;
    private String sqlText;
    private String explainPlan;

    public SlowQueryPlanRequest() {
    }

    public SlowQueryPlanRequest(String applicationName, String endpoint, Long requestDurationMs,
                                 String sqlText, String explainPlan) {
        this.applicationName = applicationName;
        this.endpoint = endpoint;
        this.requestDurationMs = requestDurationMs;
        this.sqlText = sqlText;
        this.explainPlan = explainPlan;
    }

    public String getApplicationName() { return applicationName; }
    public void setApplicationName(String applicationName) { this.applicationName = applicationName; }

    public String getEndpoint() { return endpoint; }
    public void setEndpoint(String endpoint) { this.endpoint = endpoint; }

    public Long getRequestDurationMs() { return requestDurationMs; }
    public void setRequestDurationMs(Long requestDurationMs) { this.requestDurationMs = requestDurationMs; }

    public String getSqlText() { return sqlText; }
    public void setSqlText(String sqlText) { this.sqlText = sqlText; }

    public String getExplainPlan() { return explainPlan; }
    public void setExplainPlan(String explainPlan) { this.explainPlan = explainPlan; }
}