package com.poc.repository;

import com.poc.domain.Team;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface TeamRepository extends JpaRepository<Team, Long> {

    /**
     * Single-SELECT flat projection feeding {@code GET /teams} (SKILL.md Fix 1 — DTO
     * projection): selecting scalars into a record loads no managed entities and no
     * lazy proxies, so an N+1 is structurally impossible. Ordering (teams by id,
     * players by id) preserves the JSON contract of the previous implementation.
     */
    @Query("""
            select new com.poc.repository.TeamPlayerRow(t.id, t.name, p.name)
            from Team t
            left join t.players p
            order by t.id, p.id
            """)
    List<TeamPlayerRow> findTeamPlayerRows();

}
