package com.poc.service;

import com.poc.repository.TeamPlayerRow;
import com.poc.repository.TeamRepository;
import com.poc.web.TeamDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class TeamService {

    private final TeamRepository teamRepository;

    public TeamService(TeamRepository teamRepository) {
        this.teamRepository = teamRepository;
    }

    /**
     * N+1 fix (SKILL.md "jpa-nplus1-fix", Fix 1 — DTO projection, the decision-table
     * choice for a read-only list/API response): the endpoint is served by ONE flat
     * constructor-expression query (team id/name + player name, LEFT JOIN so a team
     * without players keeps an empty list) whose rows are grouped in memory into
     * {@link TeamDto}s. No managed entities are loaded, so no lazy proxies exist and
     * the former N+1 (1 SELECT for the teams + 1 SELECT per team for the lazy
     * {@code players} collection = 11 SELECT with the 10 seeded teams) is structurally
     * impossible: the request now needs exactly 1 SELECT regardless of the row count.
     */
    @Transactional(readOnly = true)
    public List<TeamDto> getTeamsWithPlayerNames() {
        Map<Long, TeamDto> teamsById = new LinkedHashMap<>();
        for (TeamPlayerRow row : teamRepository.findTeamPlayerRows()) {
            TeamDto team = teamsById.computeIfAbsent(
                    row.teamId(),
                    id -> new TeamDto(id, row.teamName(), new ArrayList<>()));
            if (row.playerName() != null) {
                team.players().add(row.playerName());
            }
        }
        return new ArrayList<>(teamsById.values());
    }

}
