package com.poc.web;

import com.poc.service.TeamService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class TeamController {

    private final TeamService teamService;

    public TeamController(TeamService teamService) {
        this.teamService = teamService;
    }

    /** Deliberate N+1 select: 1 SELECT for the teams + 1 SELECT per team (lazy players). */
    @GetMapping("/teams")
    public List<TeamDto> getTeams() {
        return teamService.getTeamsWithPlayerNames();
    }

}
