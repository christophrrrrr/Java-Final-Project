package com.playtestmanager.config;

import com.playtestmanager.dto.FeatureRequest;
import com.playtestmanager.dto.FeatureResponse;
import com.playtestmanager.dto.PlaytestRequest;
import com.playtestmanager.dto.SessionRequest;
import com.playtestmanager.model.Booking;
import com.playtestmanager.model.BugReport;
import com.playtestmanager.model.Build;
import com.playtestmanager.model.FeatureType;
import com.playtestmanager.model.Game;
import com.playtestmanager.model.Platform;
import com.playtestmanager.model.PlaytestSession;
import com.playtestmanager.model.ReportStatus;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.Severity;
import com.playtestmanager.model.TestFeature;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.BookingRepository;
import com.playtestmanager.repository.BugReportRepository;
import com.playtestmanager.repository.BuildRepository;
import com.playtestmanager.repository.GameRepository;
import com.playtestmanager.repository.PayoutRepository;
import com.playtestmanager.repository.PlaytestRepository;
import com.playtestmanager.repository.PlaytestSessionRepository;
import com.playtestmanager.repository.TestFeatureRepository;
import com.playtestmanager.repository.TokenTransactionRepository;
import com.playtestmanager.repository.UserRepository;
import com.playtestmanager.service.PayoutService;
import com.playtestmanager.service.PlaytestService;
import com.playtestmanager.service.SessionService;
import com.playtestmanager.service.TokenLedgerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Loads invented sample data at startup so the app can be demoed straight away.
 * Other areas add their sample data (sessions, reports, payouts) here too.
 *
 * <p>Tokens are moved through the services, not saved directly, so every balance has matching transactions.
 *
 * <p>User ids for the X-User-Id header: 1-2 developers, 3-4 testers, 5 QA lead, 6 finance, 7 admin, 8 tester.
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
    private final TestFeatureRepository featureRepository;
    private final BugReportRepository bugReportRepository;
    private final PayoutRepository payoutRepository;
    private final PayoutService payoutService;
    private final SessionService sessionService;
    private final PlaytestSessionRepository sessionRepository;
    private final BookingRepository bookingRepository;
    private final Clock clock;

    public SampleDataLoader(UserRepository userRepository, GameRepository gameRepository,
                            BuildRepository buildRepository, PlaytestRepository playtestRepository,
                            TokenTransactionRepository transactionRepository, PlaytestService playtestService,
                            TokenLedgerService tokenLedgerService, TestFeatureRepository featureRepository,
                            BugReportRepository bugReportRepository, PayoutRepository payoutRepository,
                            PayoutService payoutService, SessionService sessionService,
                            PlaytestSessionRepository sessionRepository, BookingRepository bookingRepository,
                            Clock clock) {
        this.userRepository = userRepository;
        this.gameRepository = gameRepository;
        this.buildRepository = buildRepository;
        this.playtestRepository = playtestRepository;
        this.transactionRepository = transactionRepository;
        this.playtestService = playtestService;
        this.tokenLedgerService = tokenLedgerService;
        this.featureRepository = featureRepository;
        this.bugReportRepository = bugReportRepository;
        this.payoutRepository = payoutRepository;
        this.payoutService = payoutService;
        this.sessionService = sessionService;
        this.sessionRepository = sessionRepository;
        this.bookingRepository = bookingRepository;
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
        User tina = userRepository.save(new User("tina.tester", "Tina Park", Role.TESTER, Platform.WINDOWS));
        User leo = userRepository.save(new User("leo.tester", "Leo Novak", Role.TESTER, Platform.ANDROID));
        userRepository.save(new User("quinn.qa", "Quinn Larsen", Role.QA_LEAD));
        User fiona = userRepository.save(new User("fiona.finance", "Fiona Hale", Role.FINANCE));
        userRepository.save(new User("adam.admin", "Adam Brooks", Role.ADMIN));
        userRepository.save(new User("mia.tester", "Mia Chen", Role.TESTER, Platform.WINDOWS));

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

        // Bug reports (area C will add the real triage). The beta uses the standard bounties: 200 / 80 / 20.
        TestFeature racesFeature = featureRepository.findById(races.id()).orElseThrow();
        TestFeature frameRateFeature = featureRepository.findById(frameRate.id()).orElseThrow();
        BugReport crash = bug(racesFeature, tina, "Crash when two players cross the finish line at the same time",
                Severity.CRITICAL, ReportStatus.VERIFIED, now);
        BugReport slowIce = bug(frameRateFeature, leo, "Frame rate drops to 15 fps on the ice planet",
                Severity.MAJOR, ReportStatus.VERIFIED, now);
        bug(frameRateFeature, tina, "Ice planet is slow", Severity.MAJOR, ReportStatus.DUPLICATE, now);
        BugReport typo = bug(racesFeature, leo, "Typo in the lobby: 'Wating for players'",
                Severity.MINOR, ReportStatus.VERIFIED, now);
        bug(racesFeature, tina, "Car colours are too similar", Severity.MINOR, ReportStatus.NEW, now);

        // Finance pays Tina 200 for the crash and Leo 80 for the slow ice planet; the typo payout (20) waits
        payInFull(fiona, crash);
        payInFull(fiona, slowIce);
        payoutService.createPayout(fiona.getId(), typo.getId());

        // Sessions: Lantern Keeper (Windows) tomorrow 10:00-11:00 and 11:00-12:00, back to back. Tina booked the first.
        LocalDateTime tomorrowTen = today.plusDays(1).atTime(LocalTime.of(10, 0));
        Long morning = sessionService.createSession(alex.getId(), level2,
                new SessionRequest(tomorrowTen, 60, 3, Platform.WINDOWS)).id();
        sessionService.createSession(alex.getId(), level2,
                new SessionRequest(tomorrowTen.plusHours(1), 60, 1, Platform.WINDOWS));
        sessionService.bookSession(tina.getId(), morning);

        // Orbit Rush (Android): an evening session yesterday that Leo attended, saved directly because the service
        // only creates sessions in the future. Shows attendance data for the reward rules.
        PlaytestSession lastEvening = sessionRepository.save(new PlaytestSession(
                playtestRepository.getReferenceById(beta), today.minusDays(1).atTime(LocalTime.of(18, 0)), 90, 4,
                Platform.ANDROID));
        Booking leoBooking = new Booking(lastEvening, leo, now.minusDays(2));
        leoBooking.markAttended();
        bookingRepository.save(leoBooking);
        sessionService.createSession(sam.getId(), beta,
                new SessionRequest(today.plusDays(2).atTime(LocalTime.of(18, 0)), 90, 4, Platform.ANDROID));

        log.info("Sample data loaded: {} users, {} games, {} builds, {} playtests, {} bug reports, {} payouts, "
                        + "{} token transactions, {} sessions, {} bookings", userRepository.count(),
                gameRepository.count(), buildRepository.count(), playtestRepository.count(),
                bugReportRepository.count(), payoutRepository.count(), transactionRepository.count(),
                sessionRepository.count(), bookingRepository.count());
    }

    /** Runs a payout through the whole workflow: create, approve, pay. */
    private void payInFull(User finance, BugReport bug) {
        Long payoutId = payoutService.createPayout(finance.getId(), bug.getId()).id();
        payoutService.approvePayout(finance.getId(), payoutId);
        payoutService.payPayout(finance.getId(), payoutId);
    }

    private BugReport bug(TestFeature feature, User author, String title, Severity severity, ReportStatus status,
                          LocalDateTime now) {
        BugReport bug = new BugReport(feature, author, title, severity, now);
        bug.changeStatus(status);
        return bugReportRepository.save(bug);
    }
}
