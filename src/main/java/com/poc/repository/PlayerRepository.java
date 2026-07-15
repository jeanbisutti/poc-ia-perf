package com.poc.repository;

import com.poc.domain.Player;
import com.poc.web.PlayerDto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface PlayerRepository extends JpaRepository<Player, Long> {

    /**
     * Single-SELECT constructor-expression projection feeding {@code GET /players}
     * (SKILL.md Fix 1 — DTO projection): the to-one association is resolved by a join
     * inside the same query, so no managed entities and no lazy proxies are loaded.
     * Inner join is faithful to the previous implementation, which dereferenced
     * {@code player.getTeam().getName()} and required a non-null team. Ordered by
     * player id to preserve the JSON contract.
     */
    @Query("""
            select new com.poc.web.PlayerDto(p.id, p.name, t.name)
            from Player p
            join p.team t
            order by p.id
            """)
    List<PlayerDto> findPlayerDtos();

}
