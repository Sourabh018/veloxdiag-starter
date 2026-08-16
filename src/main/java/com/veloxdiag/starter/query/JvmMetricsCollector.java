package com.veloxdiag.starter.query;

import com.veloxdiag.starter.client.TelemetryClient;
import com.veloxdiag.starter.model.JvmMetricsRequest;
import com.veloxdiag.starter.properties.VeloxDiagProperties;
import org.springframework.scheduling.annotation.Scheduled;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Phase 2.1 — periodic JVM/GC capture, NOT per-request like TelemetryFilter.
 * Heap usage and GC activity move on their own timescale; sampling every
 * request would be wasteful and noisy. @Scheduled below fires on a fixed
 * interval instead, reusing the same TelemetryClient/async-executor/
 * X-API-KEY path the rest of the starter already uses to reach the server.
 *
 * MXBean values (getCollectionTime/getCollectionCount) are lifetime
 * cumulative totals, not per-interval — this class tracks the last-seen
 * totals and reports only the delta since the previous tick, matching what
 * the server's JvmMetrics entity expects (see its javadoc there).
 */
public class JvmMetricsCollector {

    private final MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
    private final List<GarbageCollectorMXBean> gcBeans = ManagementFactory.getGarbageCollectorMXBeans();

    private final AtomicLong lastTotalGcTimeMs = new AtomicLong(0);
    private final AtomicLong lastTotalGcCount = new AtomicLong(0);

    private final TelemetryClient telemetryClient;
    private final VeloxDiagProperties properties;

    public JvmMetricsCollector(TelemetryClient telemetryClient, VeloxDiagProperties properties) {
        this.telemetryClient = telemetryClient;
        this.properties = properties;
    }

    // Fixed 60s interval — frequent enough to catch a GC-thrashing episode
    // during a demo/investigation window, infrequent enough not to add
    // meaningful load. Not currently exposed as a configurable property
    // (veloxdiag.jvm-metrics-interval-ms or similar) — revisit if a real
    // user asks for a different cadence.
    @Scheduled(fixedRate = 60_000)
    public void reportSafely() {
        if (!properties.isEnabled()) {
            return;
        }
        try {
            report();
        } catch (Exception e) {
            // Never let a reporting failure affect the monitored app itself —
            // same discipline TelemetryClient already follows for request
            // telemetry (catch, log, move on, don't rethrow).
            System.out.println("[VeloxDiag] JVM metrics capture failed: " + e.getMessage());
        }
    }

    private void report() {
        long heapUsedMb = memoryMXBean.getHeapMemoryUsage().getUsed() / (1024 * 1024);
        long heapMaxMb = memoryMXBean.getHeapMemoryUsage().getMax() / (1024 * 1024);

        long totalGcTimeMs = 0;
        long totalGcCount = 0;
        for (GarbageCollectorMXBean gcBean : gcBeans) {
            totalGcTimeMs += gcBean.getCollectionTime();
            totalGcCount += gcBean.getCollectionCount();
        }

        long previousTimeMs = lastTotalGcTimeMs.getAndSet(totalGcTimeMs);
        long previousCount = lastTotalGcCount.getAndSet(totalGcCount);

        // First tick after startup has no meaningful "previous" value —
        // report 0 rather than the full lifetime total, so the first data
        // point doesn't show a misleading spike.
        long gcPauseDeltaMs = previousTimeMs == 0 ? 0 : Math.max(0, totalGcTimeMs - previousTimeMs);
        long gcCountDelta = previousCount == 0 ? 0 : Math.max(0, totalGcCount - previousCount);

        JvmMetricsRequest request = new JvmMetricsRequest(
                properties.getApplicationName(),
                heapUsedMb,
                heapMaxMb,
                gcPauseDeltaMs,
                (int) gcCountDelta,
                LocalDateTime.now());

        telemetryClient.sendJvmMetrics(request);
    }
}