package com.poc.quickperf;

import net.ttddyy.dsproxy.ExecutionInfo;
import net.ttddyy.dsproxy.QueryInfo;
import org.quickperf.TestExecutionContext;
import org.quickperf.sql.SqlExecutions;
import org.quickperf.sql.SqlRecorder;
import org.quickperf.sql.SqlRecorderRegistry;

import java.util.List;

/**
 * Replica of QuickPerf live's {@code org.quickperf.web.spring.SqlExecutionsRecorder}
 * (package-private in quick-perf-live-springboot2 0.12, hence not reusable directly).
 *
 * <p>One instance is registered per HTTP request in QuickPerf's thread-local
 * {@link SqlRecorderRegistry} by {@link QuickPerfLiveHttpFilter}. QuickPerf's DataSource
 * proxy ({@code org.quickperf.sql.config.DataSourceQuickPerfListener}, installed by
 * {@code org.quickperf.web.spring.DatasourceProxyAutoConfiguration}) pushes every JDBC
 * execution of the request thread into it as a QuickPerf {@link SqlExecutions} record.
 */
final class RequestSqlExecutionsRecorder implements SqlRecorder<SqlExecutions> {

    private final SqlExecutions sqlExecutions = new SqlExecutions();

    @Override
    public void addQueryExecution(ExecutionInfo execInfo, List<QueryInfo> queries, int listenerIdentifier) {
        sqlExecutions.add(execInfo, queries);
    }

    @Override
    public void startRecording(TestExecutionContext testExecutionContext) {
    }

    @Override
    public void stopRecording(TestExecutionContext testExecutionContext) {
    }

    @Override
    public SqlExecutions findRecord(TestExecutionContext testExecutionContext) {
        return sqlExecutions;
    }

    @Override
    public void cleanResources() {
        SqlRecorderRegistry.unregister(this);
    }

}
