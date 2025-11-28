package com.study.leaderboard_service.utils;

import com.study.leaderboard_service.service.LeaderBoardService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

public class SchedulerClass {

    private static final Logger log = LoggerFactory.getLogger(SchedulerClass.class);
    private final LeaderBoardService leaderboardService;

    public SchedulerClass(LeaderBoardService leaderboardService) {
        this.leaderboardService = leaderboardService;
    }
    @Scheduled(cron = "0 0 0 * * *", zone = "Asia/Kolkata")
    public void runDailyLeaderboardJob() {
        log.info(">>>> [SCHEDULER] Triggered daily job for winner calculation and reset. Time: 00:00 AM IST");

        try {
            // Call the implemented service logic
            leaderboardService.calculateDailyWinnersAndReset();
            log.info(">>>> [SCHEDULER] Daily job executed successfully.");
        } catch (Exception e) {
            log.error(">>>> [SCHEDULER] Daily job failed due to an unexpected error.", e);
        }
    }
}
