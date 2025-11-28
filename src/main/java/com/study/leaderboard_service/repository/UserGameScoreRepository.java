package com.study.leaderboard_service.repository;

import com.study.leaderboard_service.dto.LeaderboardEntryDTO;
import com.study.leaderboard_service.entity.UserGameScoreEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

@Repository
public interface UserGameScoreRepository extends JpaRepository<UserGameScoreEntity,Long> {

    Optional<UserGameScoreEntity> findByUser_IdAndGame_Id(Long userId, Long gameId);

//    @Query(value = """
//        SELECT
//        ugs.user_id,
//        u.first_name || ' ' || u.last_name AS name,
//        SUM(ugs.total_score) AS total_score, -- Calculates the sum of scores across all games for that user
//        RANK() OVER (ORDER BY SUM(ugs.total_score) DESC) as current_rank,
//        u.gender as gender
//        FROM
//        user_game_score ugs
//        JOIN
//        "user" u ON ugs.user_id = u.id
//        GROUP BY
//        ugs.user_id, u.first_name, u.last_name, u.id -- Group by all non-aggregated columns from the user table
//        ORDER BY
//        total_score DESC
//        LIMIT ?1
//    """, nativeQuery = true)
//    Stream<LeaderboardEntryDTO> findTopScoresWithRank(int limit);
@Query(value = """
    SELECT
        ugs.user_id,
        u.first_name || ' ' || u.last_name AS name,
        CAST(SUM(ugs.total_score) AS BIGINT) AS score,  -- 3rd column: Cast SUM to BIGINT (Long)
        RANK() OVER (ORDER BY SUM(ugs.total_score) DESC)::BIGINT AS rank, -- 4th column: Cast RANK to BIGINT (Long)
        u.gender                                        -- 5th column: Add gender
    FROM
        user_game_score ugs
    JOIN
        "user" u ON ugs.user_id = u.id
    GROUP BY
        ugs.user_id, u.first_name, u.last_name, u.id, u.gender -- Must group by the new column
    ORDER BY
        score DESC
    LIMIT ?1 
""", nativeQuery = true)
Stream<LeaderboardEntryDTO> findTopScoresWithRank(int limit);
}
