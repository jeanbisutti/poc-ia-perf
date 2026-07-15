package com.poc;

import org.junit.jupiter.api.Test;
import org.quickperf.junit5.QuickPerfTest;
import org.quickperf.sql.annotation.ExpectSelect;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Reproduces the N+1 select captured by QuickPerf live on {@code GET /teams}
 * (logs/quickperf-live.log: "* [WARNING] N+1 select suspicion - 11 SELECT", observed
 * twice): 1 SELECT loading all teams, then 1 SELECT per team to initialize the LAZY
 * {@code Team#players} collection while mapping to DTOs — the SQL detail in the log
 * shows {@code select p1_0.team_id,... from player p1_0 where p1_0.team_id=?} repeated
 * for {@code Params (1)..(10)}.
 *
 * <p>{@code quickperf.enabled=false} only silences the QuickPerf LIVE runtime bridge in
 * tests; SQL counting for {@code @ExpectSelect} comes from the test-side workaround for
 * <a href="https://github.com/quick-perf/quickperf/issues/196">quickperf issue #196</a>.
 *
 * <p>MockMvc (mock web environment) is required: QuickPerf records SQL in a
 * thread-local recorder, so the HTTP call must execute on the test thread.
 */
@QuickPerfTest
@SpringBootTest(properties = "quickperf.enabled=false")
@AutoConfigureMockMvc
class GetTeamsNPlusOneReproductionTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @ExpectSelect(1) // efficient count: unpaginated read-only list endpoint => 1 SELECT
    void get_teams_should_need_a_single_select() throws Exception {
        mockMvc.perform(get("/teams"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(10))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].name").value("FC Barcelona"))
                .andExpect(jsonPath("$[0].players.length()").value(3))
                .andExpect(jsonPath("$[0].players[0]").value("Marc Sole"));
    }

}
