package com.poc.service;

import com.poc.repository.PlayerRepository;
import com.poc.web.PlayerDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class PlayerService {

    private final PlayerRepository playerRepository;

    public PlayerService(PlayerRepository playerRepository) {
        this.playerRepository = playerRepository;
    }

    /**
     * DELIBERATE N+1 SELECT (this POC is the "broken" baseline on purpose):
     * <ol>
     *   <li>{@code findAll()} executes 1 SELECT loading all players;</li>
     *   <li>mapping each player to a DTO touches the LAZY {@code team} to-one
     *       association, which initializes each team proxy with 1 additional SELECT
     *       per distinct team.</li>
     * </ol>
     * With 25 seeded players spread over 10 teams this request executes
     * 1 + 10 = 11 SELECT statements.
     * Do not "fix" this here: QuickPerf live must detect it at runtime.
     */
    @Transactional(readOnly = true)
    public List<PlayerDto> getPlayersWithTeamName() {
        return playerRepository.findAll().stream()
                .map(player -> new PlayerDto(
                        player.getId(),
                        player.getName(),
                        player.getTeam().getName()))        // lazy to-one -> 1 SELECT per distinct team
                .toList();
    }

}
