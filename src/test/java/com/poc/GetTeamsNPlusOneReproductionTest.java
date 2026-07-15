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
 * Reproduces the N+1 select captured by QuickPerf live on GET /teams
 * (logs/quickperf-live.log: "N+1 select suspicion - 11 SELECT", observed twice):
 * 1 SELECT for the teams ("select t1_0.id,t1_0.name from team t1_0") + 1 SELECT per
 * team for the LAZY {@code Team.players} {@code @OneToMany} collection
 * ("select p1_0.team_id,p1_0.id,p1_0.name from player p1_0 where p1_0.team_id=?",
 * Params 1..10) touched while mapping to {@link com.poc.web.TeamDto}.
 *
 * <p>quickperf.enabled=false only silences the QuickPerf LIVE runtime bridge in tests;
 * SQL counting for {@code @ExpectSelect} comes from the test-side issue-#196 workaround
 * (see src/test/resources/META-INF/spring/...AutoConfiguration.imports).
 */
@QuickPerfTest
@SpringBootTest(properties = "quickperf.enabled=false")
@AutoConfigureMockMvc
class GetTeamsNPlusOneReproductionTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @ExpectSelect(1) // efficient count: unpaginated read-only list => 1 SELECT
    void get_teams_should_need_a_single_select() throws Exception {
        mockMvc.perform(get("/teams"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(10))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].name").value("FC Barcelona"))
                .andExpect(jsonPath("$[0].players.length()").value(3))
                .andExpect(jsonPath("$[0].players[0]").value("Marc Sole"))
                .andExpect(jsonPath("$[9].name").value("Borussia Dortmund"))
                .andExpect(jsonPath("$[9].players.length()").value(3));
    }

}
