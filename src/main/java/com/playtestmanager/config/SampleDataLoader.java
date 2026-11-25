package com.playtestmanager.config;

import com.playtestmanager.model.Build;
import com.playtestmanager.model.Game;
import com.playtestmanager.model.Platform;
import com.playtestmanager.model.Playtest;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.BuildRepository;
import com.playtestmanager.repository.GameRepository;
import com.playtestmanager.repository.PlaytestRepository;
import com.playtestmanager.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Loads invented sample data at startup so the app can be demoed straight away.
 * Other areas add their sample data (sessions, reports, payouts) here too.
 *
 * <p>User ids for the X-User-Id header: 1-2 developers, 3-4 testers, 5 QA lead, 6 finance, 7 admin.
 */
@Component
public class SampleDataLoader implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SampleDataLoader.class);

    private final UserRepository userRepository;
    private final GameRepository gameRepository;
    private final BuildRepository buildRepository;
    private final PlaytestRepository playtestRepository;
    private final Clock clock;

    public SampleDataLoader(UserRepository userRepository, GameRepository gameRepository,
                            BuildRepository buildRepository, PlaytestRepository playtestRepository, Clock clock) {
        this.userRepository = userRepository;
        this.gameRepository = gameRepository;
        this.buildRepository = buildRepository;
        this.playtestRepository = playtestRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();

        User alex = userRepository.save(new User("alex.dev", "Alex Rivera", Role.DEVELOPER));
        User sam = userRepository.save(new User("sam.dev", "Sam Okafor", Role.DEVELOPER));
        userRepository.save(new User("tina.tester", "Tina Park", Role.TESTER));
        userRepository.save(new User("leo.tester", "Leo Novak", Role.TESTER));
        userRepository.save(new User("quinn.qa", "Quinn Larsen", Role.QA_LEAD));
        userRepository.save(new User("fiona.finance", "Fiona Hale", Role.FINANCE));
        userRepository.save(new User("adam.admin", "Adam Brooks", Role.ADMIN));

        Game lantern = gameRepository.save(new Game("Lantern Keeper",
                "A puzzle platformer about guiding light through a flooded tower.", "Puzzle platformer", alex, now));
        Game orbit = gameRepository.save(new Game("Orbit Rush",
                "Arcade racing around tiny planets.", "Arcade racer", sam, now));

        buildRepository.save(new Build(lantern, "0.3.0", Platform.WINDOWS,
                "https://example.com/builds/lantern-keeper-0.3.0.zip", now.minusDays(14)));
        Build lanternLatest = buildRepository.save(new Build(lantern, "0.3.1", Platform.WINDOWS,
                "https://example.com/builds/lantern-keeper-0.3.1.zip", now.minusDays(2)));
        Build orbitBeta = buildRepository.save(new Build(orbit, "1.0.0-beta", Platform.ANDROID,
                "https://example.com/builds/orbit-rush-1.0.0-beta.apk", now.minusDays(5)));

        playtestRepository.save(new Playtest(lanternLatest, "Level 2 playtest", new BigDecimal("150.00"),
                today, today.plusDays(14)));
        playtestRepository.save(new Playtest(orbitBeta, "Closed beta round 1", new BigDecimal("300.00"),
                today.minusDays(3), today.plusDays(10)));

        log.info("Sample data loaded: {} users, {} games, {} builds, {} playtests", userRepository.count(),
                gameRepository.count(), buildRepository.count(), playtestRepository.count());
    }
}
