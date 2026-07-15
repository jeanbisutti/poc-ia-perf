package com.poc.repository;

import com.poc.domain.Player;
import com.poc.web.PlayerDto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface PlayerRepository extends JpaRepository<Player, Long> {

    /**
     * SKILL.md "jpa-nplus1-fix", Fix 1 (DTO projection) for the read-only GET /players
     * list: ONE JPQL constructor-expression query selecting only scalars (p.id, p.name,
     * t.name) straight into {@link PlayerDto} — no managed entities, hence no lazy
     * {@code Player.team} proxies and structurally no N+1. Explicit LEFT JOIN so a
     * player without a team would still be listed; ORDER BY p.id keeps the previous
     * {@code findAll()} JSON ordering.
     */
    @Query("""
            select new com.poc.web.PlayerDto(p.id, p.name, t.name)
            from Player p
            left join p.team t
            order by p.id
            """)
    List<PlayerDto> findPlayerDtos();

}
