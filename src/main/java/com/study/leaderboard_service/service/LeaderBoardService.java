package com.study.leaderboard_service.service;

import com.study.leaderboard_service.dto.LeaderboardEntryDTO;

import java.util.List;

public interface LeaderBoardService {

    void updateScore(Long userId, Long gameId, long scoreChange);

    List<LeaderboardEntryDTO> getLeaderboard(int limit);

    void calculateDailyWinnersAndReset();

}
