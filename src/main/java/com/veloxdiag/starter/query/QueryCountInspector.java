package com.veloxdiag.starter.query;

import org.hibernate.resource.jdbc.spi.StatementInspector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Counts SQL statements executed by Hibernate, per-thread, and now also
 * captures the SQL text itself (not the count alone) so that requests which
 * turn out to be slow can have their SELECT statements EXPLAINed after the
 * fact — see SlowQueryExplainCapture.
 *
 * Uses a ThreadLocal rather than Hibernate's global Statistics API because
 * Statistics.getQueryExecutionCount() is a single counter shared across the
 * whole application — under concurrent requests, one user's queries would
 * bleed into another's count. Since Spring MVC pins each HTTP request to a
 * single thread by default (synchronous request handling), a ThreadLocal
 * counter gives an accurate per-request count even with many simultaneous
 * requests.
 *
 * Registered with Hibernate via HibernateQueryCountConfig, which sets this
 * as the "hibernate.session_factory.statement_inspector" property.
 */
public class QueryCountInspector implements StatementInspector {

    private static final ThreadLocal<Long> QUERY_COUNT = ThreadLocal.withInitial(() -> 0L);

    // Capped at 50 to bound memory for requests with pathological query counts
    // (e.g. an actual N+1 spike). We only need enough samples to explain a
    // representative few, not every single statement.
    private static final int MAX_CAPTURED_STATEMENTS = 50;
    private static final ThreadLocal<List<String>> CAPTURED_SQL = ThreadLocal.withInitial(ArrayList::new);

    @Override
    public String inspect(String sql) {
        QUERY_COUNT.set(QUERY_COUNT.get() + 1);

        List<String> captured = CAPTURED_SQL.get();
        if (captured.size() < MAX_CAPTURED_STATEMENTS) {
            captured.add(sql);
        }

        return sql;
    }

    /**
     * Call at the start of a request (e.g. in TelemetryFilter) to zero out
     * this thread's counter and captured SQL list before handling begins.
     */
    public static void reset() {
        QUERY_COUNT.set(0L);
        CAPTURED_SQL.set(new ArrayList<>());
    }

    /**
     * Call at the end of a request to read how many SQL statements Hibernate
     * executed on this thread since the last reset().
     */
    public static long get() {
        return QUERY_COUNT.get();
    }

    /**
     * Returns an unmodifiable snapshot of SQL statements captured on this
     * thread since the last reset(). Callers must copy anything they need
     * before clear() is invoked, since clear() removes the ThreadLocal entirely.
     */
    public static List<String> getCapturedSql() {
        return Collections.unmodifiableList(new ArrayList<>(CAPTURED_SQL.get()));
    }

    /**
     * Must be called at the end of every request (in a finally block) to
     * avoid leaking ThreadLocal state into thread-pool-reused threads.
     */
    public static void clear() {
        QUERY_COUNT.remove();
        CAPTURED_SQL.remove();
    }
}