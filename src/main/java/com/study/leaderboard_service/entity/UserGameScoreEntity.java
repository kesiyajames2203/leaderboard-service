package com.study.leaderboard_service.entity;

import com.study.leaderboard_service.dto.UserGameScoreId;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
@IdClass(UserGameScoreId.class)
@Table(name = "user_game_score")
public class UserGameScoreEntity {

    @Id
    @ManyToOne // This defines the Foreign Key relationship
    @JoinColumn(name = "user_id") // Maps to the user_id column in the database
    private UserEntity user;

    @Id
    @ManyToOne // This defines the Foreign Key relationship
    @JoinColumn(name = "game_id") // Maps to the game_id column in the database
    private GamesEntity game;

    private Long totalScore;

    public UserGameScoreEntity(UserEntity user, GamesEntity game, Long totalScore) {
        this.user = user;
        this.game = game;
        this.totalScore = totalScore;
    }
    public UserGameScoreEntity(){}
}

