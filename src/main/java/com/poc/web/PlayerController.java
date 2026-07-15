package com.poc.web;

import com.poc.service.PlayerService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class PlayerController {

    private final PlayerService playerService;

    public PlayerController(PlayerService playerService) {
        this.playerService = playerService;
    }

    /** Deliberate N+1 select: 1 SELECT for the players + 1 SELECT per distinct team (lazy to-one). */
    @GetMapping("/players")
    public List<PlayerDto> getPlayers() {
        return playerService.getPlayersWithTeamName();
    }

}
