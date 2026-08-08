package com.veloxdiag.starter.query;

import com.veloxdiag.starter.client.TelemetryClient;
import com.veloxdiag.starter.model.SlowQueryPlanRequest;
import com.veloxdiag.starter.properties.VeloxDiagProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Runs EXPLAIN (not EXPLAIN ANALYZE) against captured SELECT statements from a
 * request that turned out to be slow, and forwards the plan text to the server.
 *
 * IMPORTANT — this replaces an earlier NULL-substitution approach that was
 * verified (via manual side-by-side EXPLAIN comparison in Supabase's SQL
 * console) to be actively broken: Postgres recognizes "WHERE x = NULL" as
 * always-false and short-circuits to a trivial zero-row plan
 * ("One-Time Filter: false"), never reaching the real joins/scans at all.
 * That meant the feature could never detect a real Seq Scan, no matter how
 * badly indexed a table was.
 *
 * Fix: sample a real, non-null value from the actual referenced column for
 * each '?' parameter, and bind it via PreparedStatement (no manual string
 * quoting — avoids injection/type-formatting issues entirely). This only
 * works for the parameter patterns Hibernate actually generates in this
 * codebase's captured queries: "alias.column = ?" and
 * "alias.column IN (?, ?, ...)". If any parameter in a statement can't be
 * confidently resolved this way, that whole statement is skipped rather than
 * falling back to NULL — since NULL substitution is now known to produce a
 * misleading "looks fine" result rather than an honestly inconclusive one.
 *
 * Deliberate scoping decisions carried over from the original design:
 * 1. SELECT-only (EXPLAIN ANALYZE would unsafely re-execute writes).
 * 2. Runs entirely off the request thread (@Async).
 * 3. "Seq Scan" string-matching happens server-side, not here.
 */
public class SlowQueryExplainCapture {

    private static final Logger logger = LoggerFactory.getLogger(SlowQueryExplainCapture.class);

    // Matches "alias.column" immediately followed by "= ?" or "IN (?, ?, ...)".
    // Captures: group(1)=alias, group(2)=column, group(3)="?" if plain "=" match,
    // group(4)=the ?,?,... body if IN match.
    // Deliberately narrow — covers exactly the Hibernate-generated shapes seen
    // in this project's captured SQL (e.g. "e1_0.student_id=?",
    // "e1_0.id in (?,?,?)"), not general SQL.
    private static final Pattern PARAM_PATTERN = Pattern.compile(
            "(\\w+)\\.(\\w+)\\s*(?:=\\s*(\\?)|in\\s*\\(([\\?,\\s]+)\\))",
            Pattern.CASE_INSENSITIVE
    );

    // Matches "FROM table alias" or "JOIN table alias", to build an
    // alias -> real table name map for resolving PARAM_PATTERN matches.
    private static final Pattern ALIAS_PATTERN = Pattern.compile(
            "(?:from|join)\\s+(\\w+)\\s+(\\w+)",
            Pattern.CASE_INSENSITIVE
    );

    private final DataSource dataSource;
    private final TelemetryClient telemetryClient;
    private final VeloxDiagProperties properties;

    public SlowQueryExplainCapture(DataSource dataSource, TelemetryClient telemetryClient,
                                    VeloxDiagProperties properties) {
        this.dataSource = dataSource;
        this.telemetryClient = telemetryClient;
        this.properties = properties;
    }

    @Async("telemetryTaskExecutor")
    public void captureIfSlow(List<String> capturedSql, String endpoint, long durationMs) {
        logger.debug("captureIfSlow called: endpoint={} durationMs={} threshold={} capturedSqlCount={}",
                endpoint, durationMs, properties.getExplainThresholdMs(), capturedSql.size());

        if (durationMs < properties.getExplainThresholdMs()) {
            logger.debug("Below explain threshold, skipping.");
            return;
        }

        Set<String> uniqueSelectStatements = new LinkedHashSet<>();
        for (String sql : capturedSql) {
            if (sql != null && sql.trim().toLowerCase().startsWith("select")) {
                uniqueSelectStatements.add(sql);
            }
        }

        logger.debug("uniqueSelectStatements={}", uniqueSelectStatements.size());

        if (uniqueSelectStatements.isEmpty()) {
            logger.debug("No SELECT statements captured, skipping.");
            return;
        }

        try (Connection connection = dataSource.getConnection()) {
            // Cached per captureIfSlow() call (i.e. per slow request), so the
            // same column sampled for multiple statements/params in this
            // request only costs one extra query, not one per occurrence.
            Map<String, Object> sampledValueCache = new HashMap<>();

            for (String sql : uniqueSelectStatements) {
                explainWithSampledValues(connection, sql, endpoint, durationMs, sampledValueCache);
            }
        } catch (SQLException e) {
            logger.warn("Could not obtain DB connection for EXPLAIN capture: {}", e.getMessage());
        }
    }

    private void explainWithSampledValues(Connection connection, String sql, String endpoint,
                                           long durationMs, Map<String, Object> sampledValueCache) {

        Map<String, String> aliasToTable = extractAliasToTable(sql);
        List<Object> boundValues = resolveParameterValues(connection, sql, aliasToTable, sampledValueCache);

        if (boundValues == null) {
            // Could not confidently resolve every parameter in this statement —
            // skip it rather than fall back to a known-misleading NULL plan.
            logger.debug("Could not resolve real values for all parameters, skipping statement.");
            return;
        }

        try (PreparedStatement statement = connection.prepareStatement("EXPLAIN " + sql)) {
            for (int i = 0; i < boundValues.size(); i++) {
                statement.setObject(i + 1, boundValues.get(i));
            }

            try (ResultSet resultSet = statement.executeQuery()) {
                StringBuilder planText = new StringBuilder();
                while (resultSet.next()) {
                    planText.append(resultSet.getString(1)).append("\n");
                }

                SlowQueryPlanRequest planRequest = new SlowQueryPlanRequest(
                        properties.getApplicationName(),
                        endpoint,
                        durationMs,
                        sql,
                        planText.toString().trim()
                );

                telemetryClient.sendSlowQueryPlan(planRequest);
                logger.debug("Explained with {} real sampled value(s).", boundValues.size());
            }

        } catch (SQLException e) {
            // A single un-EXPLAIN-able statement shouldn't block explaining
            // the rest of this request's other statements — skip and move on.
            logger.warn("Could not EXPLAIN statement, skipping: {}", e.getMessage());
        }
    }

    /**
     * Walks the SQL in parameter order, resolving each '?' to a real sampled
     * value from its referenced column. Returns null (not a partial list) if
     * ANY parameter can't be resolved — a statement is only explained if every
     * one of its parameters got a real value, since a mix of real + NULL
     * values would still risk the same short-circuit problem for the NULL ones.
     */
    private List<Object> resolveParameterValues(Connection connection, String sql,
                                                  Map<String, String> aliasToTable,
                                                  Map<String, Object> sampledValueCache) {
        List<Object> values = new ArrayList<>();
        Matcher matcher = PARAM_PATTERN.matcher(sql);

        while (matcher.find()) {
            String alias = matcher.group(1);
            String column = matcher.group(2);
            String table = aliasToTable.get(alias);

            if (table == null) {
                return null; // unresolved alias — bail on this whole statement
            }

            Object sampledValue = sampleColumnValue(connection, table, column, sampledValueCache);
            if (sampledValue == null) {
                return null; // couldn't get a real value — bail on this whole statement
            }

            boolean isEqualsMatch = matcher.group(3) != null;
            if (isEqualsMatch) {
                values.add(sampledValue);
            } else {
                // IN (?, ?, ...) — count how many '?' are in this group and
                // repeat the same sampled value for each position. It doesn't
                // need to be N distinct values, just non-null ones, to avoid
                // the always-false short-circuit.
                String inGroup = matcher.group(4);
                long placeholderCount = inGroup.chars().filter(c -> c == '?').count();
                for (int i = 0; i < placeholderCount; i++) {
                    values.add(sampledValue);
                }
            }
        }

        return values;
    }

    private Object sampleColumnValue(Connection connection, String table, String column,
                                      Map<String, Object> cache) {
        String cacheKey = table + "." + column;
        if (cache.containsKey(cacheKey)) {
            return cache.get(cacheKey);
        }

        String query = "SELECT " + column + " FROM " + table + " WHERE " + column + " IS NOT NULL LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(query);
             ResultSet resultSet = statement.executeQuery()) {

            Object value = resultSet.next() ? resultSet.getObject(1) : null;
            cache.put(cacheKey, value);
            return value;

        } catch (SQLException e) {
            logger.warn("Could not sample value for {}: {}", cacheKey, e.getMessage());
            cache.put(cacheKey, null);
            return null;
        }
    }

    private Map<String, String> extractAliasToTable(String sql) {
        Map<String, String> aliasToTable = new HashMap<>();
        Matcher matcher = ALIAS_PATTERN.matcher(sql);
        while (matcher.find()) {
            String table = matcher.group(1);
            String alias = matcher.group(2);
            aliasToTable.put(alias, table);
        }
        return aliasToTable;
    }
}