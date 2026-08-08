package com.veloxdiag.starter.properties;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "veloxdiag")
public class VeloxDiagProperties {

    private String applicationName;
    private String serverUrl;
    private boolean enabled = true;
    private String apiKey;
    private List<String> excludedPaths = new ArrayList<>();

    // Requests slower than this trigger EXPLAIN capture on their SELECT
    // statements (see SlowQueryExplainCapture). Kept independent of the
    // server-side slowRequestThresholdMs since this one controls extra DB load
    // on the CET_CELL side, not a diagnosis rule threshold -- a user may want
    // these to differ (e.g. only EXPLAIN truly severe outliers, not every
    // request the server would flag as merely "slow").
    private long explainThresholdMs = 2000L;

    public String getApplicationName() {
        return applicationName;
    }

    public void setApplicationName(String applicationName) {
        this.applicationName = applicationName;
    }

    public String getServerUrl() {
        return serverUrl;
    }

    public void setServerUrl(String serverUrl) {
        this.serverUrl = serverUrl;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public List<String> getExcludedPaths() {
        return excludedPaths;
    }

    public void setExcludedPaths(List<String> excludedPaths) {
        this.excludedPaths = excludedPaths;
    }

    public long getExplainThresholdMs() {
        return explainThresholdMs;
    }

    public void setExplainThresholdMs(long explainThresholdMs) {
        this.explainThresholdMs = explainThresholdMs;
    }
}