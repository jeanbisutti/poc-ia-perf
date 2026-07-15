package com.poc.quickperf;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.quickperf.web.spring.QuickPerfHttpCallWriter;

import java.util.Collection;

import static java.lang.System.lineSeparator;

/**
 * Jakarta replica of QuickPerf live's {@code org.quickperf.web.spring.Report}
 * (package-private and javax.servlet-typed in quick-perf-live-springboot2 0.12,
 * hence not reusable on Spring Boot 3).
 *
 * <p>Produces the exact same report layout: if (and only if) some content was appended,
 * the report is prefixed with the HTTP call line built like QuickPerf live's
 * {@code HttpResponseReportRetriever}/{@code HttpUrlRetriever}
 * ({@code "<METHOD> <STATUS> <url-with-query-params>"}, e.g.
 * {@code "GET 200 http://localhost:8080/teams"}) and written to every
 * {@link QuickPerfHttpCallWriter}.
 */
final class HttpCallReport {

    private final StringBuilder reportBuilder = new StringBuilder();
    private final HttpServletRequest request;
    private final HttpServletResponse response;

    private HttpCallReport(HttpServletRequest request, HttpServletResponse response) {
        this.request = request;
        this.response = response;
    }

    static HttpCallReport of(HttpServletRequest request, HttpServletResponse response) {
        return new HttpCallReport(request, response);
    }

    void append(String reportPart) {
        reportBuilder.append(reportPart);
    }

    void writeWith(Collection<? extends QuickPerfHttpCallWriter> writers) throws Exception {
        if (reportBuilder.length() == 0) {
            return; // nothing to report for this HTTP call
        }
        appendHttpCallAtFirstPosition();
        for (QuickPerfHttpCallWriter writer : writers) {
            try (QuickPerfHttpCallWriter writerToClose = writer) {
                writerToClose.write(reportBuilder.toString());
            }
        }
    }

    private void appendHttpCallAtFirstPosition() {
        reportBuilder.insert(0, lineSeparator() + httpCallLine());
    }

    private String httpCallLine() {
        String method = request.getMethod();
        int status = response.getStatus();
        String urlWithQueryParams = request.getQueryString() == null
                ? request.getRequestURL().toString()
                : request.getRequestURL().append("?").append(request.getQueryString()).toString();
        return method + " " + status + " " + urlWithQueryParams;
    }

}
