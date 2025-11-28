package com.study.leaderboard_service.repository;

import com.study.leaderboard_service.entity.GamesEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GamesRepository extends JpaRepository<GamesEntity,Long> {
}
