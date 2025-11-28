package com.study.leaderboard_service.dto;

import java.io.Serializable;
import java.util.Objects;

// Composite Key Class (required for @IdClass)
public class UserGameScoreId implements Serializable {
    private Long user;
    private Long game;

    // --- Constructors ---
    public UserGameScoreId() {}
    public UserGameScoreId(Long user, Long game) {
        this.user = user;
        this.game = game;
    }

    // --- Getters and Setters ---
    public Long getUser() { return user; }
    public void setUser(Long user) { this.user = user; }
    public Long getGame() { return game; }
    public void setGame(Long game) { this.game = game; }

    // --- Crucial overrides for JPA composite key ---
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        UserGameScoreId that = (UserGameScoreId) o;
        return Objects.equals(user, that.user) &&
                Objects.equals(game, that.game);
    }

    @Override
    public int hashCode() {
        return Objects.hash(user, game);
    }
}
