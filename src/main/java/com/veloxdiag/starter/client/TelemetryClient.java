package com.veloxdiag.starter.client;

import java.time.Duration;

import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.web.client.RestTemplate;

import com.veloxdiag.starter.model.ConnectionPoolMetricsRequest;
import com.veloxdiag.starter.model.JvmMetricsRequest;
import com.veloxdiag.starter.model.SlowQueryPlanRequest;
import com.veloxdiag.starter.model.Telemetry;
import com.veloxdiag.starter.properties.VeloxDiagProperties;

public class TelemetryClient {

    private final RestTemplate restTemplate;
    private final VeloxDiagProperties properties;

    private static final int MAX_ATTEMPTS = 2;
    private static final long RETRY_DELAY_MS = 500;

    public TelemetryClient(VeloxDiagProperties properties) {
        this.properties = properties;
        this.restTemplate = new RestTemplateBuilder()
                .setConnectTimeout(Duration.ofSeconds(2))
                .setReadTimeout(Duration.ofSeconds(3))
                .build();
    }

    @Async("telemetryTaskExecutor")
    public void sendTelemetry(Telemetry telemetry) {

        HttpHeaders headers = new HttpHeaders();
        if (properties.getApiKey() != null && !properties.getApiKey().isBlank()) {
            headers.set("X-API-KEY", properties.getApiKey());
        }

        HttpEntity<Telemetry> requestEntity = new HttpEntity<>(telemetry, headers);

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {

            try {

                ResponseEntity<Telemetry> response =
                        restTemplate.postForEntity(
                                properties.getServerUrl()+ "/api/telemetry",
                                requestEntity,
                                Telemetry.class);

                System.out.println("Telemetry Sent : " + response.getStatusCode());
                return;

            } catch (Exception e) {

                System.out.println("Telemetry attempt " + attempt + " failed : " + e.getMessage());

                if (attempt < MAX_ATTEMPTS) {
                    try {
                        Thread.sleep(RETRY_DELAY_MS);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                } else {
                    System.out.println("Telemetry giving up after " + MAX_ATTEMPTS + " attempts.");
                }
            }
        }
    }

    @Async("telemetryTaskExecutor")
    public void sendSlowQueryPlan(SlowQueryPlanRequest plan) {

        HttpHeaders headers = new HttpHeaders();
        if (properties.getApiKey() != null && !properties.getApiKey().isBlank()) {
            headers.set("X-API-KEY", properties.getApiKey());
        }

        HttpEntity<SlowQueryPlanRequest> requestEntity = new HttpEntity<>(plan, headers);

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {

            try {

                ResponseEntity<Object> response =
                        restTemplate.postForEntity(
                                properties.getServerUrl() + "/api/slow-query-plans",
                                requestEntity,
                                Object.class);

                System.out.println("Slow query plan sent : " + response.getStatusCode());
                return;

            } catch (Exception e) {

                System.out.println("Slow query plan attempt " + attempt + " failed : " + e.getMessage());

                if (attempt < MAX_ATTEMPTS) {
                    try {
                        Thread.sleep(RETRY_DELAY_MS);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                } else {
                    System.out.println("Slow query plan giving up after " + MAX_ATTEMPTS + " attempts.");
                }
            }
        }
    }

    @Async("telemetryTaskExecutor")
    public void sendJvmMetrics(JvmMetricsRequest metrics) {

        HttpHeaders headers = new HttpHeaders();
        if (properties.getApiKey() != null && !properties.getApiKey().isBlank()) {
            headers.set("X-API-KEY", properties.getApiKey());
        }

        HttpEntity<JvmMetricsRequest> requestEntity = new HttpEntity<>(metrics, headers);

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {

            try {

                ResponseEntity<Object> response =
                        restTemplate.postForEntity(
                                properties.getServerUrl() + "/api/jvm-metrics",
                                requestEntity,
                                Object.class);

                System.out.println("JVM metrics sent : " + response.getStatusCode());
                return;

            } catch (Exception e) {

                System.out.println("JVM metrics attempt " + attempt + " failed : " + e.getMessage());

                if (attempt < MAX_ATTEMPTS) {
                    try {
                        Thread.sleep(RETRY_DELAY_MS);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                } else {
                    System.out.println("JVM metrics giving up after " + MAX_ATTEMPTS + " attempts.");
                }
            }
        }
    }

    @Async("telemetryTaskExecutor")
    public void sendConnectionPoolMetrics(ConnectionPoolMetricsRequest metrics) {

        HttpHeaders headers = new HttpHeaders();
        if (properties.getApiKey() != null && !properties.getApiKey().isBlank()) {
            headers.set("X-API-KEY", properties.getApiKey());
        }

        HttpEntity<ConnectionPoolMetricsRequest> requestEntity = new HttpEntity<>(metrics, headers);

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {

            try {

                ResponseEntity<Object> response =
                        restTemplate.postForEntity(
                                properties.getServerUrl() + "/api/connection-pool-metrics",
                                requestEntity,
                                Object.class);

                System.out.println("Connection pool metrics sent : " + response.getStatusCode());
                return;

            } catch (Exception e) {

                System.out.println("Connection pool metrics attempt " + attempt + " failed : " + e.getMessage());

                if (attempt < MAX_ATTEMPTS) {
                    try {
                        Thread.sleep(RETRY_DELAY_MS);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                } else {
                    System.out.println("Connection pool metrics giving up after " + MAX_ATTEMPTS + " attempts.");
                }
            }
        }
    }
}