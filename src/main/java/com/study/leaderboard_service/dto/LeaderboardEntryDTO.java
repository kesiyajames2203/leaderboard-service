package com.study.leaderboard_service.dto;

public record LeaderboardEntryDTO(
        Long userId,
        String name,
        Long score,
        Long rank,
        String gender) {
}
