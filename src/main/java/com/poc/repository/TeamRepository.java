package com.poc.repository;

import com.poc.domain.Team;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface TeamRepository extends JpaRepository<Team, Long> {

    /**
     * SKILL.md "jpa-nplus1-fix", Fix 1 (DTO projection) for the read-only GET /teams
     * list: ONE flat constructor-expression query selecting only scalars — no managed
     * entities, hence no lazy proxies and structurally no N+1. LEFT JOIN keeps teams
     * without players; the service groups the rows into {@code TeamDto}s. The ORDER BY
     * makes the grouped output deterministic (teams by id, players by id within a team),
     * matching the previous {@code findAll()} + lazy-collection JSON.
     */
    @Query("""
            select new com.poc.repository.TeamPlayerRow(t.id, t.name, p.name)
            from Team t
            left join t.players p
            order by t.id, p.id
            """)
    List<TeamPlayerRow> findTeamPlayerRows();

}
