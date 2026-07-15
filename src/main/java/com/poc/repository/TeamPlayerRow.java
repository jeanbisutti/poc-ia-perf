package com.poc.repository;

/**
 * Flat read-only projection row for {@code GET /teams} (SKILL.md Fix 1 — DTO
 * projection): one row per team/player pair, {@code playerName} null for a team
 * without players (LEFT JOIN). Colocated with its repository, as the skill advises.
 */
public record TeamPlayerRow(Long teamId, String teamName, String playerName) {
}
