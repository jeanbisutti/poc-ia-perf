package com.poc.service;

import com.poc.domain.Player;
import com.poc.repository.TeamRepository;
import com.poc.web.TeamDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TeamService {

    private final TeamRepository teamRepository;

    public TeamService(TeamRepository teamRepository) {
        this.teamRepository = teamRepository;
    }

    /**
     * DELIBERATE N+1 SELECT (this POC is the "broken" baseline on purpose):
     * <ol>
     *   <li>{@code findAll()} executes 1 SELECT loading all teams;</li>
     *   <li>mapping each team to a DTO touches the LAZY {@code players} collection,
     *       which initializes it with 1 additional SELECT per team.</li>
     * </ol>
     * With 10 seeded teams this request executes 1 + 10 = 11 SELECT statements.
     * Do not "fix" this here: QuickPerf live must detect it at runtime.
     */
    @Transactional(readOnly = true)
    public List<TeamDto> getTeamsWithPlayerNames() {
        return teamRepository.findAll().stream()
                .map(team -> new TeamDto(
                        team.getId(),
                        team.getName(),
                        team.getPlayers().stream()          // lazy collection -> 1 SELECT per team
                                .map(Player::getName)
                                .toList()))
                .toList();
    }

}
