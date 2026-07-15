package com.poc.quickperf;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.quickperf.sql.SqlExecutions;
import org.quickperf.sql.SqlRecorderRegistry;
import org.quickperf.sql.select.analysis.SelectAnalysis;
import org.quickperf.sql.select.analysis.SelectAnalysisExtractor;
import org.quickperf.web.spring.HttpContentType;
import org.quickperf.web.spring.QuickPerfHttpCallInfoWriter;
import org.quickperf.web.spring.QuickPerfHttpCallWarningWriter;
import org.quickperf.web.spring.config.DatabaseConfig;
import org.quickperf.web.spring.config.UrlConfig;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

import static java.lang.System.lineSeparator;

/**
 * SPRING BOOT 3 (jakarta) BRIDGE replacing QuickPerf live 0.12's javax.servlet filters.
 *
 * <p>quick-perf-live-springboot2 0.12 implements its HTTP integration with two
 * {@code javax.servlet.Filter}s that cannot run on Spring Boot 3 (jakarta.servlet):
 * <ul>
 *   <li>{@code org.quickperf.web.spring.QuickPerfBeforeRequestServletFilter}
 *       (innermost, order {@code LOWEST_PRECEDENCE - 10}): registers per-request SQL
 *       recorders in QuickPerf's thread-local {@link SqlRecorderRegistry};</li>
 *   <li>{@code org.quickperf.web.spring.QuickPerfAfterRequestServletFilter}
 *       (outermost, order {@code HIGHEST_PRECEDENCE + 10}): after the request, runs the
 *       QuickPerf analyzers over the recorded SQL and writes the report.</li>
 * </ul>
 *
 * <p>This single jakarta {@code OncePerRequestFilter} reproduces the DATABASE part of
 * both filters (SQL display, N+1 select detection, SQL execution count threshold), with
 * recording, detection and report content delegated to the very same QuickPerf classes
 * the original filters use: {@link SqlRecorderRegistry}, {@link SqlExecutions},
 * {@link SelectAnalysisExtractor}, {@link HttpContentType}, {@link DatabaseConfig}
 * and {@link UrlConfig}. The SQL statements are captured by QuickPerf's own DataSource
 * proxy, installed by {@code org.quickperf.web.spring.DatasourceProxyAutoConfiguration}
 * (reused unchanged from the quickperf-live jar, see
 * {@code META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}).
 *
 * <p>The warning report format is identical to QuickPerf live's, e.g.:
 * <pre>
 * GET 200 http://localhost:8080/teams
 *     * [WARNING] N+1 select suspicion - 11 SELECT
 * </pre>
 *
 * <p>Deliberate deviations from the original javax filters, both commented below:
 * one filter instead of two (registration happens at the outermost position, a superset
 * of what the innermost original captured), and exceptions thrown by the filter chain
 * are always rethrown (the originals silently swallowed non-Servlet/IO throwables).
 *
 * <p>Features not bridged because they are unrelated to this POC (all disabled by
 * default in {@code DatabaseConfig}/{@code JvmConfig}/{@code TestGenerationConfig}):
 * heap allocation measurement, connection profiling, long-query detection, synchronous
 * HTTP call detection and test generation.
 */
@Order(Ordered.HIGHEST_PRECEDENCE + 10) // same order as QuickPerfAfterRequestServletFilter (outermost)
public class QuickPerfLiveHttpFilter extends OncePerRequestFilter {

    private final DatabaseConfig databaseConfig;

    private final UrlConfig urlConfig;

    private final List<QuickPerfHttpCallWarningWriter> warningWriters;

    private final List<QuickPerfHttpCallInfoWriter> infoWriters;

    public QuickPerfLiveHttpFilter(DatabaseConfig databaseConfig,
                                   UrlConfig urlConfig,
                                   List<QuickPerfHttpCallWarningWriter> warningWriters,
                                   List<QuickPerfHttpCallInfoWriter> infoWriters) {
        this.databaseConfig = databaseConfig;
        this.urlConfig = urlConfig;
        this.warningWriters = warningWriters;
        this.infoWriters = infoWriters;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        // Mirrors QuickPerfBeforeRequestServletFilter.quickPerfProcessing()
        RequestSqlExecutionsRecorder sqlRecorder = null;
        String url = request.getRequestURL().toString();
        if (!response.isCommitted() && !urlConfig.checkIfExcluded(url) && sqlAnalysisEnabled()) {
            try {
                sqlRecorder = new RequestSqlExecutionsRecorder();
                SqlRecorderRegistry.INSTANCE.register(sqlRecorder);
            } catch (Exception e) {
                logger.warn("Unexpected QuickPerf issue", e);
            }
        }

        try {
            filterChain.doFilter(request, response);
            // Deviation from the javax filters: they caught Throwable and rethrew only
            // ServletException/IOException, silently swallowing runtime exceptions.
            // Here the analysis runs in a finally block and every throwable propagates.
        } finally {
            if (sqlRecorder != null) {
                try {
                    // Mirrors the database part of QuickPerfAfterRequestServletFilter.quickPerfProcessing()
                    reportQuickPerfAnalysis(request, response, sqlRecorder);
                } catch (Exception e) {
                    logger.warn("Unexpected QuickPerf issue", e);
                } finally {
                    // Same per-request cleanup as QuickPerfAfterRequestServletFilter.unregisterListeners()
                    SqlRecorderRegistry.INSTANCE.clear();
                }
            }
        }
    }

    private boolean sqlAnalysisEnabled() {
        // Same activation conditions as QuickPerfBeforeRequestServletFilter (0.12 feature set)
        return databaseConfig.isSqlDisplayed()
                || databaseConfig.isNPlusOneSelectDetected()
                || databaseConfig.isSqlExecutionDetected();
    }

    private void reportQuickPerfAnalysis(HttpServletRequest request,
                                         HttpServletResponse response,
                                         RequestSqlExecutionsRecorder sqlRecorder) throws Exception {

        // Same HTTP content type gate as QuickPerfAfterRequestServletFilter
        HttpContentType httpContentType = new HttpContentType(response.getContentType());
        if (!(httpContentType.isHtml() || httpContentType.isJson()
                || httpContentType.isText() || httpContentType.isPdf())) {
            return;
        }

        HttpCallReport warnReport = HttpCallReport.of(request, response);
        HttpCallReport infoReport = HttpCallReport.of(request, response);

        SqlExecutions sqlExecutions = sqlRecorder.findRecord(null);

        // quickperf.database.sql.displayed
        if (databaseConfig.isSqlDisplayed()) {
            String sqlExecutionsAsString = sqlExecutions.toString();
            if (!sqlExecutionsAsString.isEmpty()) {
                infoReport.append(lineSeparator());
                infoReport.append("* SQL");
                infoReport.append(lineSeparator());
                String sqlExecutionsWithoutThreeLastLineBreaks =
                        sqlExecutionsAsString.substring(0, sqlExecutionsAsString.length() - 3);
                infoReport.append(sqlExecutionsWithoutThreeLastLineBreaks);
            }
        }

        // quickperf.database.n+1.detected / quickperf.database.n+1.threshold
        // Same detection and same report line as QuickPerfAfterRequestServletFilter,
        // delegating the analysis to QuickPerf's SelectAnalysisExtractor.
        if (databaseConfig.isNPlusOneSelectDetected()) {
            SelectAnalysis selectAnalysis = SelectAnalysisExtractor.INSTANCE.extractPerfMeasureFrom(sqlExecutions);
            if (selectAnalysis.getSameSelectTypesWithDifferentParamValues().evaluate()) {
                Long selectNumber = selectAnalysis.getSelectNumber().getValue();
                if (selectNumber.shortValue() >= databaseConfig.getNPlusOneSelectDetectionThreshold()) {
                    warnReport.append(lineSeparator()
                            + "\t* [WARNING] N+1 select suspicion" + " - " + selectNumber + " SELECT");
                }
            }
        }

        // quickperf.database.sql.execution.detected / quickperf.database.sql.execution.threshold
        if (databaseConfig.isSqlExecutionDetected()) {
            int sqlExecutionThreshold = databaseConfig.getSqlExecutionThreshold();
            int numberOfExecutions = sqlExecutions.getNumberOfExecutions();
            if (numberOfExecutions > sqlExecutionThreshold) {
                warnReport.append(lineSeparator()
                        + "\t* [WARNING] You have reached your SQL executions threshold"
                        + " : " + numberOfExecutions + " > " + sqlExecutionThreshold);
            }
        }

        // NOTE: "SQL without bind parameters" detection exists only in quickperf-live
        // 0.13-SNAPSHOT sources, not in the released 0.12 DatabaseConfig, so it is not bridged.

        warnReport.writeWith(warningWriters);
        infoReport.writeWith(infoWriters);
    }

}
