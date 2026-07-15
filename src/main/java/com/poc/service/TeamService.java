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
     * N+1 select fixed via SKILL.md Fix 1 (DTO projection): one flat JPQL projection
     * over {@code Team LEFT JOIN players} replaces {@code findAll()} + one
     * lazy-collection SELECT per team (11 SELECT -> 1 SELECT with the seed data).
     * Rows arrive ordered by team id then player id, so grouping preserves the
     * previous JSON contract exactly.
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
        return List.copyOf(teamsById.values());
    }

}
