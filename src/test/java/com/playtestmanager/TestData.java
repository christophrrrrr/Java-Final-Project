package com.playtestmanager;

import com.playtestmanager.model.Build;
import com.playtestmanager.model.Game;
import com.playtestmanager.model.Platform;
import com.playtestmanager.model.Playtest;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.User;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Ready-made entities for unit tests. Ids are normally set by the database,
 * so they are set here with ReflectionTestUtils.
 */
public final class TestData {

    public static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 25, 10, 0);

    private TestData() {
    }

    public static User user(Long id, Role role) {
        User user = new User("user" + id, "User " + id, role);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    public static Game game(Long id, User owner) {
        Game game = new Game("Lantern Keeper", "A puzzle platformer", "Puzzle", owner, NOW);
        ReflectionTestUtils.setField(game, "id", id);
        return game;
    }

    public static Build build(Long id, Game game) {
        Build build = new Build(game, "0.3.1", Platform.WINDOWS, "https://example.com/b.zip", NOW);
        ReflectionTestUtils.setField(build, "id", id);
        return build;
    }

    public static Playtest openPlaytest(Long id, Build build) {
        Playtest playtest = new Playtest(build, "Level 2 playtest", new BigDecimal("150.00"),
                LocalDate.of(2026, 11, 25), LocalDate.of(2026, 12, 9));
        ReflectionTestUtils.setField(playtest, "id", id);
        return playtest;
    }

    public static Playtest closedPlaytest(Long id, Build build) {
        Playtest playtest = openPlaytest(id, build);
        playtest.close();
        return playtest;
    }
}
