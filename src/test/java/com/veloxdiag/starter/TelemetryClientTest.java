package com.veloxdiag.starter;

import java.time.LocalDateTime;

import com.veloxdiag.starter.client.TelemetryClient;
import com.veloxdiag.starter.model.Telemetry;
import com.veloxdiag.starter.properties.VeloxDiagProperties;

public class TelemetryClientTest {

    public static void main(String[] args) {

        Telemetry telemetry = new Telemetry();

        telemetry.setApplicationName("CET_CELL");
        telemetry.setEndpoint("/login");
        telemetry.setMethod("POST");
        telemetry.setStatus(200);
        telemetry.setDurationMs(150L);
        telemetry.setTimestamp(LocalDateTime.now());

        VeloxDiagProperties properties = new VeloxDiagProperties();
        properties.setServerUrl("http://localhost:8080/api/telemetry");

        TelemetryClient client = new TelemetryClient(properties);

        client.sendTelemetry(telemetry);
    }
}