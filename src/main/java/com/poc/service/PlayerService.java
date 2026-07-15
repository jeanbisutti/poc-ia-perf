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
     * N+1 fix (SKILL.md "jpa-nplus1-fix", Fix 1 — DTO projection, the decision-table
     * choice for a read-only list/API response): the endpoint is served by ONE JPQL
     * constructor-expression query building the {@link PlayerDto}s directly from
     * scalars (player id/name + LEFT-JOINed team name). No managed entities are
     * loaded, so no lazy {@code team} proxies exist and the former N+1 (1 SELECT for
     * the players + 1 SELECT per distinct team = 11 SELECT with the 10 seeded teams)
     * is structurally impossible: the request now needs exactly 1 SELECT regardless
     * of the row count.
     */
    @Transactional(readOnly = true)
    public List<PlayerDto> getPlayersWithTeamName() {
        return playerRepository.findPlayerDtos();
    }

}
