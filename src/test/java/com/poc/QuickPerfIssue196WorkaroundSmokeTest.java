package com.poc;

import com.poc.domain.Team;
import com.poc.repository.TeamRepository;
import org.junit.jupiter.api.Test;
import org.quickperf.junit5.QuickPerfTest;
import org.quickperf.sql.annotation.ExpectSelect;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Smoke test proving that the workaround for
 * <a href="https://github.com/quick-perf/quickperf/issues/196">quickperf issue #196</a>
 * works on Spring Boot 3.
 *
 * <p>quick-perf-springboot2-sql-starter 1.1.0 only registers
 * {@code org.quickperf.spring.boot.QuickPerfProxyBeanAutoConfiguration} (the
 * auto-configuration that proxies the {@code javax.sql.DataSource} bean so QuickPerf can
 * count SQL statements) through the legacy {@code META-INF/spring.factories} mechanism,
 * which Spring Boot 3 ignores. The workaround is the test resource file
 * {@code META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}.
 *
 * <p>Why a green run proves the workaround: {@code quickperf.enabled=false} switches off
 * the QuickPerf live runtime integration (the main-classpath
 * {@code DatasourceProxyAutoConfiguration} and the Spring Boot 3 bridge are both
 * {@code @ConditionalOnProperty("quickperf.enabled")}), so the ONLY thing that can proxy
 * the DataSource here is the starter's auto-configuration registered by the workaround
 * file. If the workaround were missing or broken, no SQL would be recorded, QuickPerf
 * would count 0 SELECT instead of 1, and {@code @ExpectSelect(1)} would fail the test.
 */
@QuickPerfTest
@SpringBootTest(properties = "quickperf.enabled=false")
class QuickPerfIssue196WorkaroundSmokeTest {

    @Autowired
    private TeamRepository teamRepository;

    @Test
    @ExpectSelect(1)
    void should_load_all_teams_with_exactly_one_select() {
        // Exactly ONE select: the lazy players collections are deliberately NOT touched.
        List<Team> teams = teamRepository.findAll();

        assertThat(teams).hasSize(10); // seeded by data.sql
    }

}
