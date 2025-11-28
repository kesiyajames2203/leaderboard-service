package com.study.leaderboard_service.dto;

public record ScoreUpdateDTO(
        Long userId,
        Long gameId,
        Long scoreChange
) {
}
