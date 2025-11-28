package com.study.leaderboard_service.controller;

import com.study.leaderboard_service.dto.LeaderboardEntryDTO;
import com.study.leaderboard_service.dto.ScoreUpdateDTO;
import com.study.leaderboard_service.service.LeaderBoardService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RequestMapping("api/v1/leaderboard")
@RestController
public class ScoreController {

    private static final Logger log = LoggerFactory.getLogger(ScoreController.class);

    private final LeaderBoardService leaderboardService;

    // Constructor injection for the service dependency
    public ScoreController(LeaderBoardService leaderboardService) {
        this.leaderboardService = leaderboardService;
    }

    @PostMapping("/score")
    public ResponseEntity<String> updateScore(@RequestBody ScoreUpdateDTO scoreUpdate) {
        if (scoreUpdate.userId() == null || scoreUpdate.gameId() == null || scoreUpdate.scoreChange() == null) {
            log.warn("Received incomplete score update request: {}", scoreUpdate);
            return ResponseEntity.badRequest().body("User ID, Game ID, and Score Change must be provided.");
        }

        log.info("Processing score update: User={}, Game={}, Change={}",
                scoreUpdate.userId(), scoreUpdate.gameId(), scoreUpdate.scoreChange());

        try {
            leaderboardService.updateScore(
                    scoreUpdate.userId(),
                    scoreUpdate.gameId(),
                    scoreUpdate.scoreChange()
            );
            return ResponseEntity.status(HttpStatus.CREATED).body("Score updated successfully.");

        } catch (RuntimeException e) {
            // Catches RuntimeExceptions thrown by the service (e.g., User or Game not found)
            log.error("Failed to update score: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        } catch (Exception e) {
            log.error("An unexpected error occurred during score update.", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("An internal error occurred.");
        }
    }

    @GetMapping("/leaderboard")
    public ResponseEntity<List<LeaderboardEntryDTO>> getLeaderboard(
            @RequestParam(name = "limit", required = false) Integer limit) {

        int finalLimit = (limit != null && limit > 0) ? limit : 10;

        try {
            // The service layer method no longer accepts a gameId
            List<LeaderboardEntryDTO> leaderboard = leaderboardService.getLeaderboard(finalLimit);

            if (leaderboard.isEmpty()) {
                return new ResponseEntity<>(HttpStatus.NO_CONTENT);
            }
            return new ResponseEntity<>(leaderboard, HttpStatus.OK);

        } catch (Exception e) {
            // Log the error for debugging
            System.err.println("Failed to fetch global leaderboard: " + e.getMessage());
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

}
