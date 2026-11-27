package com.playtestmanager.config;

import com.playtestmanager.dto.FeatureRequest;
import com.playtestmanager.dto.FeatureResponse;
import com.playtestmanager.dto.PlaytestRequest;
import com.playtestmanager.dto.RewardRequest;
import com.playtestmanager.model.Build;
import com.playtestmanager.model.FeatureType;
import com.playtestmanager.model.Game;
import com.playtestmanager.model.Platform;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.BuildRepository;
import com.playtestmanager.repository.GameRepository;
import com.playtestmanager.repository.PlaytestRepository;
import com.playtestmanager.repository.TokenTransactionRepository;
import com.playtestmanager.repository.UserRepository;
import com.playtestmanager.service.PlaytestService;
import com.playtestmanager.service.TokenLedgerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Loads invented sample data at startup so the app can be demoed straight away.
 * Other areas add their sample data (sessions, reports, payouts) here too.
 *
 * <p>Tokens are moved through the services, not saved directly, so every balance has matching transactions.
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
    private final TokenTransactionRepository transactionRepository;
    private final PlaytestService playtestService;
    private final TokenLedgerService tokenLedgerService;
    private final Clock clock;

    public SampleDataLoader(UserRepository userRepository, GameRepository gameRepository,
                            BuildRepository buildRepository, PlaytestRepository playtestRepository,
                            TokenTransactionRepository transactionRepository, PlaytestService playtestService,
                            TokenLedgerService tokenLedgerService, Clock clock) {
        this.userRepository = userRepository;
        this.gameRepository = gameRepository;
        this.buildRepository = buildRepository;
        this.playtestRepository = playtestRepository;
        this.transactionRepository = transactionRepository;
        this.playtestService = playtestService;
        this.tokenLedgerService = tokenLedgerService;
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
        User tina = userRepository.save(new User("tina.tester", "Tina Park", Role.TESTER));
        User leo = userRepository.save(new User("leo.tester", "Leo Novak", Role.TESTER));
        userRepository.save(new User("quinn.qa", "Quinn Larsen", Role.QA_LEAD));
        User fiona = userRepository.save(new User("fiona.finance", "Fiona Hale", Role.FINANCE));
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

        // Developers buy tokens: Alex 3000, Sam 4000
        tokenLedgerService.buyTokens(alex.getId(), 3000);
        tokenLedgerService.buyTokens(sam.getId(), 4000);

        // Lantern Keeper: open playtest with three features, 500 + 300 + 200 = 1000 tokens. Alex has 2000 left.
        Long level2 = playtestService.createPlaytest(alex.getId(), lanternLatest.getId(),
                new PlaytestRequest("Level 2 playtest", today, today.plusDays(14))).id();
        playtestService.addFeature(alex.getId(), level2, new FeatureRequest("Level 2: the flooded stairs",
                FeatureType.LEVEL));
        playtestService.addFeature(alex.getId(), level2, new FeatureRequest("Tutorial", FeatureType.TUTORIAL));
        playtestService.addFeature(alex.getId(), level2, new FeatureRequest("Pause and settings menus",
                FeatureType.UI_AND_MENUS));
        playtestService.openPlaytest(alex.getId(), level2);

        // Lantern Keeper: a draft that is not paid for yet, to show opening in the demo
        Long bossDraft = playtestService.createPlaytest(alex.getId(), lanternLatest.getId(),
                new PlaytestRequest("Boss fight playtest", today.plusDays(7), today.plusDays(21))).id();
        playtestService.addFeature(alex.getId(), bossDraft, new FeatureRequest("The Drowned Warden",
                FeatureType.BOSS_FIGHT));

        // Orbit Rush: open playtest, 1500 + 1000 = 2500 tokens. Sam has 1500 left.
        Long beta = playtestService.createPlaytest(sam.getId(), orbitBeta.getId(),
                new PlaytestRequest("Closed beta round 1", today.minusDays(3), today.plusDays(10))).id();
        FeatureResponse races = playtestService.addFeature(sam.getId(), beta,
                new FeatureRequest("Online races", FeatureType.MULTIPLAYER));
        FeatureResponse frameRate = playtestService.addFeature(sam.getId(), beta,
                new FeatureRequest("Frame rate on older phones", FeatureType.PERFORMANCE));
        playtestService.openPlaytest(sam.getId(), beta);

        // Finance pays two rewards: Tina 200 for a crash, Leo 80 for a performance bug
        tokenLedgerService.payReward(fiona.getId(), races.id(), new RewardRequest(tina.getId(), 200L,
                "Crash when two players cross the finish line at the same time"));
        tokenLedgerService.payReward(fiona.getId(), frameRate.id(), new RewardRequest(leo.getId(), 80L,
                "Frame rate drops to 15 fps on the ice planet"));

        log.info("Sample data loaded: {} users, {} games, {} builds, {} playtests, {} token transactions",
                userRepository.count(), gameRepository.count(), buildRepository.count(),
                playtestRepository.count(), transactionRepository.count());
    }
}
