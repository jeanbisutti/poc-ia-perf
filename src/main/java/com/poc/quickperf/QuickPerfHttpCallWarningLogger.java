package com.poc.quickperf;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.quickperf.web.spring.QuickPerfHttpCallWarningWriter;

/**
 * Replica of QuickPerf live's {@code org.quickperf.web.spring.QuickPerfHttpCallHttpCallWarningLogger}
 * (package-private in quick-perf-live-springboot2 0.12, hence not reusable directly).
 * Logs the per-HTTP-call QuickPerf warning report - e.g. the
 * {@code * [WARNING] N+1 select suspicion - 11 SELECT} block - at WARN level.
 */
public class QuickPerfHttpCallWarningLogger implements QuickPerfHttpCallWarningWriter {

    private static final Log LOGGER = LogFactory.getLog(QuickPerfHttpCallWarningLogger.class);

    @Override
    public void write(String quickPerfWarningReport) {
        LOGGER.warn(quickPerfWarningReport);
    }

    @Override
    public void close() {
    }

}
