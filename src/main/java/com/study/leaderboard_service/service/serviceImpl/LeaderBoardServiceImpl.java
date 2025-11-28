package com.study.leaderboard_service.service.serviceImpl;

import com.study.leaderboard_service.dto.LeaderboardEntryDTO;
import com.study.leaderboard_service.entity.GamesEntity;
import com.study.leaderboard_service.entity.UserEntity;
import com.study.leaderboard_service.entity.UserGameScoreEntity;
import com.study.leaderboard_service.repository.GamesRepository;
import com.study.leaderboard_service.repository.UserGameScoreRepository;
import com.study.leaderboard_service.repository.UserRepository;
import com.study.leaderboard_service.service.LeaderBoardService;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.study.leaderboard_service.utils.Constants.DAILY_KEY_PREFIX;
import static com.study.leaderboard_service.utils.Constants.LEADERBOARD_KEY_PREFIX;

@Service
public class LeaderBoardServiceImpl implements LeaderBoardService {

    private static final Logger log = LoggerFactory.getLogger(LeaderBoardServiceImpl.class);

    private final RedisTemplate<String, Object> redisTemplate;
    private final UserGameScoreRepository userGameScoreRepository;
    private final UserRepository userRepository;
    private final GamesRepository gamesRepository;

    public LeaderBoardServiceImpl(RedisTemplate<String, Object> redisTemplate,
                                  UserGameScoreRepository userGameScoreRepository,
                                  UserRepository userRepository, GamesRepository gamesRepository) {
        this.redisTemplate = redisTemplate;
        this.userGameScoreRepository = userGameScoreRepository;
        this.userRepository = userRepository;
        this.gamesRepository = gamesRepository;
    }

    @Override
    @Transactional
    public void updateScore(Long userId, Long gameId, long scoreChange) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found: " + userId));
        GamesEntity game = gamesRepository.findById(gameId)
                .orElseThrow(() -> new RuntimeException("Game not found: " + gameId));

        UserGameScoreEntity score = userGameScoreRepository
                .findByUser_IdAndGame_Id(userId, gameId)
                .orElseGet(() -> new UserGameScoreEntity(user, game, 0L));
        long currentScore = score.getTotalScore() != null ? score.getTotalScore() : 0L;
        long newTotalScore = currentScore + scoreChange;
        score.setTotalScore(newTotalScore);
        userGameScoreRepository.save(score);
        log.info("Data saved in DB");

        try {
            String leaderboardKey = LEADERBOARD_KEY_PREFIX + gameId;
            String dailyKey = DAILY_KEY_PREFIX + gameId;

            // ZINCRBY atomically increments the score in the Sorted Set
            redisTemplate.opsForZSet().incrementScore(leaderboardKey, userId, scoreChange);
            redisTemplate.opsForZSet().incrementScore(dailyKey, userId, scoreChange);

        } catch (Exception e) {
            // Logging the error is sufficient. Since the PostgreSQL update succeeded,
            // the data is safe. Redis will be resynced on a read/fallback.
            log.error("Redis update failed for user {} in game {}: {}", userId, gameId, e.getMessage());
        }

    }

    @Override
    @Transactional
    public List<LeaderboardEntryDTO> getLeaderboard(int limit) {
        String key = LEADERBOARD_KEY_PREFIX ;
        try {
            // 1. Try Redis Query
            // ZREVRANGE fetches members and scores in descending order (highest score first)
            Set<ZSetOperations.TypedTuple<Object>> topUsers = redisTemplate.opsForZSet()
                    .reverseRangeWithScores(key, 0, limit - 1);

            if (topUsers == null || topUsers.isEmpty()) {
                // Redis is operational but the key is empty (e.g., first query or reset).
                // Fallback to PG to load the data, then cache it.
                return loadAndCacheLeaderboardFromPostgres(limit);
            }

            // 2. Map Redis Results to DTOs
            return topUsers.stream()
                    .map(tuple -> {
                        Long userId = (Long) tuple.getValue();
                        Long score = tuple.getScore().longValue();

                        // Fetch rank and user details separately
                        Long rank = redisTemplate.opsForZSet().reverseRank(key, userId);
                        String name = userRepository.findById(userId).map(UserEntity::getIdentifierWithGender).orElse("Unknown");

                        // Rank is 0-based in Redis, add 1 for 1-based display
                        return new LeaderboardEntryDTO(
                                userId,
                                name,
                                score,
                                rank != null ? rank + 1 : 0L,
                                null // Gender not needed for display leaderboard
                        );
                    })
                    .toList();

        } catch (Exception redisException) {
            // 3. Redis Connection Failed - FALLBACK TO POSTGRESQL
            System.err.println("Redis connection or operation failed. Falling back to PostgreSQL " + ": " + redisException.getMessage());
            return loadAndCacheLeaderboardFromPostgres(limit);
        }
    }

    @Override
    public void calculateDailyWinnersAndReset() {
        log.info("Starting scheduled daily winner calculation and reset job.");

        // Define the genders you need to filter for
        final List<String> targetGenders = List.of("Male", "Female");

        // Assume you have injected and can access GameRepository
        List<GamesEntity> games = gamesRepository.findAll();

        if (games.isEmpty()) {
            log.warn("No games found to calculate daily winners for.");
            return;
        }

        for (GamesEntity game : games) {
            Long gameId = game.getId();
            String dailyKey = DAILY_KEY_PREFIX + gameId;

            log.info("Processing daily winners for Game ID: {}", gameId);

            try {
                // 1. Get ALL scores for the day from the daily ZSET (0 to -1 means all)
                Set<ZSetOperations.TypedTuple<Object>> dailyScores = redisTemplate.opsForZSet()
                        .reverseRangeWithScores(dailyKey, 0, -1);

                if (dailyScores == null || dailyScores.isEmpty()) {
                    log.info("No scores recorded for game {} today. Skipping winner calculation.", gameId);
                    continue;
                }

                // 2. Fetch User details and Group entries by Gender
                Map<String, List<LeaderboardEntryDTO>> leadersByGender = dailyScores.stream()
                        .map(tuple -> {
                            Long userId = (Long) tuple.getValue();
                            Long score = tuple.getScore().longValue();

                            // Fetch user details to get gender
                            return userRepository.findById(userId)
                                    .map(user -> new LeaderboardEntryDTO(
                                            userId,
                                            user.getUserName(),
                                            score,
                                            0L, // Rank is irrelevant for winner calculation
                                            user.getGender() // Crucial for filtering
                                    ))
                                    .orElse(null);
                        })
                        .filter(entry -> entry != null && targetGenders.contains(entry.gender()))
                        .collect(Collectors.groupingBy(LeaderboardEntryDTO::gender));


                // 3. Determine and Log Winners (Highest score in each group)
                leadersByGender.forEach((gender, entries) -> {
                    // Since ZSET gives results in descending order, the entries list is already sorted
                    // by score (highest first). The first entry is the winner.
                    LeaderboardEntryDTO winner = entries.stream()
                            .max(Comparator.comparing(LeaderboardEntryDTO::score)) // Defensive check
                            .orElse(null);

                    if (winner != null) {
                        // TODO: Persist the winner information to a separate PostgreSQL table
                        log.info("🎉 Daily Winner for Game {} ({}) is User ID: {} (Score: {})",
                                gameId, gender, winner.userId(), winner.score());
                    }
                });

            } catch (Exception e) {
                log.error("Error during daily winner calculation for game {}: {}", gameId, e.getMessage(), e);
            } finally {
                // 4. RESET Daily Leaderboard (must happen regardless of calculation success)
                try {
                    Long deletedCount = redisTemplate.delete(List.of(dailyKey));
                    log.info("Daily leaderboard reset successfully for game {}. Keys deleted: {}", gameId, deletedCount);
                } catch (Exception e) {
                    log.error("FATAL: Failed to reset daily Redis key {}! Manual intervention may be required.", dailyKey, e);
                }
            }
        }

        log.info("Daily winner calculation and reset job finished.");

    }
    private List<LeaderboardEntryDTO> loadAndCacheLeaderboardFromPostgres(int limit) {
        // 1. Fetch results as a Stream of DTOs from the repository
        try (Stream<LeaderboardEntryDTO> resultsStream = userGameScoreRepository.findTopScoresWithRank(limit)) {

            // Collect the stream into a List first, as it can be consumed only once.
            List<LeaderboardEntryDTO> results = resultsStream.toList();

            if (results.isEmpty()) {
                return Collections.emptyList();
            }

            String key = LEADERBOARD_KEY_PREFIX;

            // --- Caching Logic (Consumption 1) ---

            // Prepare data for caching back into Redis (Cache-Aside Pattern)
            Set<ZSetOperations.TypedTuple<Object>> redisEntries = results.stream()
                    .map(dto -> ZSetOperations.TypedTuple.of(
                            // Get the userId from the DTO for the ZSET member
                            (Object) dto.userId(),
                            // Get the score from the DTO for the ZSET score
                            dto.score().doubleValue()
                    ))
                    .collect(Collectors.toSet());

            // Cache the data back into Redis ZSET
            try {
                redisTemplate.opsForZSet().add(key, redisEntries);
                System.out.println("PostgreSQL data loaded and cached into Redis key: " + key);
            } catch (Exception e) {
                System.err.println("Failed to cache PG results to Redis: " + e.getMessage());
            }

            // --- Filtering/Grouping Logic (Consumption 2) ---

            // Use the collected list for filtering and grouping, if needed.
            // Based on the code fragment, you are filtering by targetGenders and then grouping.
            // We'll return the original full results list for now, but you can integrate
            // the filtering/grouping here if the service method requires a filtered list.

        /* Map<String, List<LeaderboardEntryDTO>> groupedByGender = results.stream()
            .filter(entry -> entry != null && targetGenders.contains(entry.getGender()))
            .collect(Collectors.groupingBy(LeaderboardEntryDTO::getGender));
        */

            // 4. Return the full list of DTOs
            return results;

        } catch (Exception e) {
            System.err.println("Error fetching or processing leaderboard data: " + e.getMessage());
            // Handle database or stream closing errors gracefully
            return Collections.emptyList();
        }
    }
}
