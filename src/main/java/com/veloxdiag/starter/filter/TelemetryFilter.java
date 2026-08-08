package com.veloxdiag.starter.filter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import com.veloxdiag.starter.client.TelemetryClient;
import com.veloxdiag.starter.model.Telemetry;
import com.veloxdiag.starter.properties.VeloxDiagProperties;
import com.veloxdiag.starter.query.QueryCountInspector;
import com.veloxdiag.starter.query.SlowQueryExplainCapture;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class TelemetryFilter extends OncePerRequestFilter {

    private static final Logger logger = LoggerFactory.getLogger(TelemetryFilter.class);

    private final TelemetryClient telemetryClient;
    private final VeloxDiagProperties properties;
    private final SlowQueryExplainCapture slowQueryExplainCapture;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public TelemetryFilter(
            TelemetryClient telemetryClient,
            VeloxDiagProperties properties,
            SlowQueryExplainCapture slowQueryExplainCapture) {

        this.telemetryClient = telemetryClient;
        this.properties = properties;
        this.slowQueryExplainCapture = slowQueryExplainCapture;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        if (!properties.isEnabled() || isExcluded(request.getRequestURI())) {
            filterChain.doFilter(request, response);
            return;
        }

        // Reset this thread's query counter and captured-SQL list before
        // handling begins. If the consuming app doesn't use JPA/Hibernate,
        // QueryCountInspector is never registered and these simply stay empty.
        QueryCountInspector.reset();

        long startTime = System.currentTimeMillis();

        try {
            filterChain.doFilter(request, response);
        } finally {

            long endTime = System.currentTimeMillis();
            long duration = endTime - startTime;
            long queryCount = QueryCountInspector.get();

            // Must read captured SQL BEFORE clear() removes the ThreadLocal —
            // clear() wipes both the count and the SQL list together.
            List<String> capturedSql = QueryCountInspector.getCapturedSql();

            // Always clear ThreadLocal state, even on exceptions, so it
            // doesn't leak into the next request that reuses this thread
            // from the servlet container's thread pool.
            QueryCountInspector.clear();

            Telemetry telemetry = new Telemetry();

            telemetry.setApplicationName(properties.getApplicationName());
            telemetry.setEndpoint(request.getRequestURI());
            telemetry.setMethod(request.getMethod());
            telemetry.setStatus(response.getStatus());
            telemetry.setDurationMs(duration);
            telemetry.setTimestamp(LocalDateTime.now());
            telemetry.setQueryCount(queryCount);

            telemetryClient.sendTelemetry(telemetry);

            logger.debug("Invoking captureIfSlow for {} duration={}", request.getRequestURI(), duration);

            // Fire-and-forget: this method is @Async internally, so it returns
            // immediately regardless of whether the request was slow. The
            // threshold check happens inside captureIfSlow() itself.
            slowQueryExplainCapture.captureIfSlow(capturedSql, request.getRequestURI(), duration);
        }
    }

    private boolean isExcluded(String requestUri) {
        if (properties.getExcludedPaths() == null) {
            return false;
        }
        for (String pattern : properties.getExcludedPaths()) {
            if (pathMatcher.match(pattern, requestUri)) {
                return true;
            }
        }
        return false;
    }
}