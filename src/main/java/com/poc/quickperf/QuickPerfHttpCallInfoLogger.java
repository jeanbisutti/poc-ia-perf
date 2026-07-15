package com.poc.quickperf;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.quickperf.web.spring.QuickPerfHttpCallInfoWriter;

/**
 * Replica of QuickPerf live's {@code org.quickperf.web.spring.QuickPerfHttpCallHttpCallInfoLogger}
 * for the Spring Boot 3 bridge (kept symmetrical with {@link QuickPerfHttpCallWarningLogger}).
 * Logs the per-HTTP-call QuickPerf info report - e.g. the executed SQL when
 * {@code quickperf.database.sql.displayed=true} - at INFO level.
 */
public class QuickPerfHttpCallInfoLogger implements QuickPerfHttpCallInfoWriter {

    private static final Log LOGGER = LogFactory.getLog(QuickPerfHttpCallInfoLogger.class);

    @Override
    public void write(String quickPerfInfoReport) {
        LOGGER.info(quickPerfInfoReport);
    }

    @Override
    public void close() {
    }

}
