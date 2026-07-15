package com.poc.quickperf;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.quickperf.web.spring.QuickPerfHttpCallInfoWriter;
import org.quickperf.web.spring.QuickPerfHttpCallWarningWriter;
import org.quickperf.web.spring.config.DatabaseConfig;
import org.quickperf.web.spring.config.UrlConfig;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import java.util.List;

/**
 * SPRING BOOT 3 BRIDGE FOR QUICKPERF LIVE 0.12.
 *
 * <p>quick-perf-live-springboot2 0.12 targets Spring Boot 2: its HTTP integration
 * ({@code org.quickperf.web.spring.QuickPerfBeforeRequestServletFilter} and
 * {@code QuickPerfAfterRequestServletFilter}) is written against {@code javax.servlet},
 * which does not exist on Spring Boot 3 (jakarta.servlet), and its
 * {@code META-INF/spring.factories} auto-configuration registration
 * ({@code WebLiveAutoconfiguration}, {@code DatasourceProxyAutoConfiguration})
 * is ignored by Spring Boot 3.
 *
 * <p>This auto-configuration replaces {@code WebLiveAutoconfiguration} on Spring Boot 3.
 * It mirrors its activation contract ({@code @ConditionalOnProperty("quickperf.enabled")},
 * servlet web application only) and wires:
 * <ul>
 *   <li>QuickPerf live's own configuration beans {@link DatabaseConfig} and
 *       {@link UrlConfig} (imported unchanged from the quick-perf-live-springboot2 jar;
 *       they are servlet-free and bind the documented {@code quickperf.*} properties,
 *       e.g. {@code quickperf.database.n+1.detected});</li>
 *   <li>the {@link QuickPerfLiveHttpFilter jakarta bridge filter} replacing the two
 *       javax filters;</li>
 *   <li>report writers implementing QuickPerf live's public
 *       {@link QuickPerfHttpCallWarningWriter}/{@link QuickPerfHttpCallInfoWriter}
 *       interfaces (the original logger implementations are package-private, so they
 *       are replicated in {@link QuickPerfHttpCallWarningLogger} and
 *       {@link QuickPerfHttpCallInfoLogger}).</li>
 * </ul>
 *
 * <p>The SQL recording pipeline itself (DataSource proxying through
 * net.ttddyy.dsproxy feeding {@code org.quickperf.sql.SqlRecorderRegistry}) needs no
 * bridging: QuickPerf live's {@code org.quickperf.web.spring.DatasourceProxyAutoConfiguration}
 * is servlet-free and is registered as-is in
 * {@code src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}.
 *
 * @see QuickPerfLiveHttpFilter
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(value = "quickperf.enabled")
@Import({ DatabaseConfig.class, UrlConfig.class })
public class QuickPerfLiveSpringBoot3BridgeAutoConfiguration {

    private static final Log LOGGER = LogFactory.getLog(QuickPerfLiveSpringBoot3BridgeAutoConfiguration.class);

    public QuickPerfLiveSpringBoot3BridgeAutoConfiguration(UrlConfig urlConfig) {
        // Same startup messages as quickperf-live's WebLiveAutoconfiguration
        LOGGER.info("Quickperf Live is enabled (Spring Boot 3 jakarta bridge)");
        LOGGER.info("Quickperf excluded urls: " + urlConfig.getExcludedUrls());
    }

    @Bean
    public QuickPerfHttpCallWarningLogger quickPerfHttpCallWarningLogger() {
        return new QuickPerfHttpCallWarningLogger();
    }

    @Bean
    public QuickPerfHttpCallInfoLogger quickPerfHttpCallInfoLogger() {
        return new QuickPerfHttpCallInfoLogger();
    }

    @Bean
    public QuickPerfLiveHttpFilter quickPerfLiveHttpFilter(DatabaseConfig databaseConfig,
                                                           UrlConfig urlConfig,
                                                           List<QuickPerfHttpCallWarningWriter> warningWriters,
                                                           List<QuickPerfHttpCallInfoWriter> infoWriters) {
        return new QuickPerfLiveHttpFilter(databaseConfig, urlConfig, warningWriters, infoWriters);
    }

}
