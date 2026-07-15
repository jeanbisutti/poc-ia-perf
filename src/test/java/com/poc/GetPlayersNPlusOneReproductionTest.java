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
 * Reproduces the N+1 select captured by QuickPerf live on GET /players
 * (logs/quickperf-live.log: "N+1 select suspicion - 11 SELECT", observed twice):
 * 1 SELECT for the players ("select p1_0.id,p1_0.name,p1_0.team_id from player p1_0")
 * + 1 SELECT per distinct team for the LAZY {@code Player.team} {@code @ManyToOne}
 * association ("select t1_0.id,t1_0.name from team t1_0 where t1_0.id=?", Params 1..10)
 * touched while mapping to {@link com.poc.web.PlayerDto}.
 *
 * <p>quickperf.enabled=false only silences the QuickPerf LIVE runtime bridge in tests;
 * SQL counting for {@code @ExpectSelect} comes from the test-side issue-#196 workaround
 * (see src/test/resources/META-INF/spring/...AutoConfiguration.imports).
 */
@QuickPerfTest
@SpringBootTest(properties = "quickperf.enabled=false")
@AutoConfigureMockMvc
class GetPlayersNPlusOneReproductionTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @ExpectSelect(1) // efficient count: unpaginated read-only list => 1 SELECT
    void get_players_should_need_a_single_select() throws Exception {
        mockMvc.perform(get("/players"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(25))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].name").value("Marc Sole"))
                .andExpect(jsonPath("$[0].team").value("FC Barcelona"))
                .andExpect(jsonPath("$[24].id").value(25))
                .andExpect(jsonPath("$[24].name").value("Moritz Lang"))
                .andExpect(jsonPath("$[24].team").value("Borussia Dortmund"));
    }

}
