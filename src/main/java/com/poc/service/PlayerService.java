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
     * N+1 select fixed via SKILL.md Fix 1 (DTO projection): a single JPQL
     * constructor-expression query joining {@code Player} to {@code Team} replaces
     * {@code findAll()} + one lazy to-one SELECT per distinct team
     * (11 SELECT -> 1 SELECT with the seed data).
     */
    @Transactional(readOnly = true)
    public List<PlayerDto> getPlayersWithTeamName() {
        return playerRepository.findPlayerDtos();
    }

}
