package com.poc.repository;

/**
 * Flat projection row for GET /teams (SKILL.md "jpa-nplus1-fix", Fix 1 — DTO
 * projection): one row per (team, player) pair produced by a single LEFT JOIN query;
 * {@code playerName} is {@code null} for a team without players. Kept next to
 * {@link TeamRepository}, whose JPQL constructor expression references it by
 * fully-qualified name.
 */
public record TeamPlayerRow(Long teamId, String teamName, String playerName) {
}
