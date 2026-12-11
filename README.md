# Playtest Manager

A system where game developers get their games playtested. Testers book a session, play the game,
report bugs, and earn tokens for every real bug they find. Developers pay for a playtest in tokens, and
each feature they want tested has its own price. It's the medical center case from the brief, but for
game dev. All money is simulated.

## Docs

- [`docs/Proposal.pdf`](docs/Proposal.pdf): the formal project proposal, following the six points in the guide
- [`docs/M1-Design.pdf`](docs/M1-Design.pdf): requirements, use cases, class diagram, token flow, ER diagram (M1).
  The diagram sources are in [`docs/design/`](docs/design/) (PlantUML), together with the scripts that build both PDFs.
- [`docs/report/`](docs/report/): notes per area (B, C, E) that feed the final report
- [`docs/brief/`](docs/brief/): the course brief and grading rubric

The final report and the user guide also live in [`docs/`](docs/).

## Team and areas

Every area has a GitHub issue with its task list. All five areas are merged into `main`.

| Area | What | Issue | Owner |
| --- | --- | --- | --- |
| A | Games, builds, playtests, sample data | [#1](../../issues/1) | Christoph Rintz |
| B | Sessions and bookings (conflict checks) | [#2](../../issues/2) | Kiril Petrovski |
| C | Reports and triage workflow (inheritance) | [#3](../../issues/3) | Will Kaspersen |
| D | Tokens, reward rules, payouts (Strategy) | [#4](../../issues/4) | Declan van Dam |
| E | Users, access rules, record lock, audit log | [#5](../../issues/5) | Will Kaspersen (built), Elshan Ragimov (presents) |

Team: Christoph Rintz, Kiril Petrovski, Will Kaspersen, Declan van Dam, Elshan Ragimov.

## Requirements

- Java 21 (e.g. Eclipse Temurin 21)
- Nothing else. Maven comes with the project through the wrapper (`mvnw`).

## Build and run

```bash
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
./mvnw test                   # run all tests, coverage report in target/site/jacoco/index.html
./mvnw clean package          # build the executable JAR in target/
java -jar target/playtest-manager-0.1.0-SNAPSHOT.jar
```

Once it's running:

| What | Where |
| --- | --- |
| API | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| H2 console | http://localhost:8080/h2-console (JDBC URL `jdbc:h2:mem:playtestdb`, user `sa`, no password) |

## Trying the API

There's no password login: every request that changes something says who is calling with an `X-User-Id`
header, and the services check what that user's role allows (403 otherwise). See the
[area E notes](docs/report/area-e-users-lock-audit.md) for why. The
sample data loaded at startup has these users (all invented, emails are `<username>@example.com`):

| Id | User | Role |
| --- | --- | --- |
| 1 | Alex Rivera | Developer (owns "Lantern Keeper", 2000 tokens) |
| 2 | Sam Okafor | Developer (owns "Orbit Rush", 1500 tokens) |
| 3 | Tina Park | Tester on Windows (200 tokens) |
| 4 | Leo Novak | Tester on Android (80 tokens) |
| 5 | Quinn Larsen | QA lead |
| 6 | Fiona Hale | Finance |
| 7 | Adam Brooks | Admin |
| 8 | Mia Chen | Tester on Windows |
| 9 | Nadia Sorensen | Second QA lead (to show the record lock) |

```bash
curl localhost:8080/api/games
curl -X POST localhost:8080/api/games -H "X-User-Id: 1" -H "Content-Type: application/json" \
     -d '{"title":"Moss Garden","genre":"Cozy sim"}'
# 403: a tester can't create games
curl -X POST localhost:8080/api/games -H "X-User-Id: 3" -H "Content-Type: application/json" -d '{"title":"x"}'
```

### Tokens

1 token = 0.10 EUR (simulated). Tokens move like this:

1. A developer buys tokens: `POST /api/wallet/purchases`.
2. They create a playtest (it starts as a DRAFT) and add the features to test:
   `POST /api/playtests/{id}/features`. Each feature type has its own price, see `GET /api/feature-types`.
3. Opening the playtest takes the total from their wallet: `POST /api/playtests/{id}/open`.
4. Finance pays a tester for a confirmed bug out of that feature's pot, through a payout (see below).
5. Closing the playtest gives the tokens that were not paid out back: `POST /api/playtests/{id}/close`.
   This is refused while payouts are still waiting for finance, because there would be nothing left to pay them from.
6. Testers swap tokens for euros: `POST /api/wallet/cash-outs`.

Every step is saved as a transaction: `GET /api/wallet` and `GET /api/wallet/transactions` show your own.

```bash
curl localhost:8080/api/wallet -H "X-User-Id: 1"
curl -X POST localhost:8080/api/playtests/2/open -H "X-User-Id: 1"          # Alex pays 800 for the boss fight draft
```

### Rewards and payouts

Each playtest has a reward rule that decides what a confirmed bug earns (Strategy pattern):

- `SEVERITY_BOUNTY` (the default): 200 tokens for a critical bug, 80 for a major one, 20 for a minor one
  (20 / 8 / 2 euros). The developer can change the amounts.
- `FLAT`: the same amount for every bug.

The developer who owns the game can change the rule while the playtest is still a draft:
`PUT /api/playtests/{id}/reward-rule`. Amounts must be greater than 0.

Only VERIFIED bug reports are paid (and the ones after it: FIXED and CLOSED). Duplicates and rejected reports get nothing, and every bug is paid
at most once. Finance moves each payout through PENDING -> APPROVED -> PAID. Paying takes the tokens out of the pot
of the feature the bug was found in, and never more than that pot has left.
A payout can only be created while the playtest is open, and only if it fits in the pot next to the payouts that are
still waiting, so every payout that is created can also be paid (and the playtest can always be closed afterwards).
Creating a payout and closing the playtest both lock the playtest row in the database, so when they happen at the
same moment they run one after the other and these checks still hold.

| What | Endpoint |
| --- | --- |
| Create a payout for a bug (finance) | `POST /api/bug-reports/{id}/payout` |
| Approve it (finance) | `POST /api/payouts/{id}/approve` |
| Pay it (finance) | `POST /api/payouts/{id}/pay` |
| A playtest's payouts | `GET /api/playtests/{id}/payouts` |
| Funded, paid, pending and left, per feature | `GET /api/playtests/{id}/token-overview` |

The sample data has five bug reports on the Orbit Rush beta (playtest 3). Two are already paid (Tina 200, Leo 80),
one has a payout of 20 waiting (payout 3), one is a duplicate and one is still NEW.

```bash
curl localhost:8080/api/playtests/3/token-overview
curl -X POST localhost:8080/api/payouts/3/approve -H "X-User-Id: 6"
curl -X POST localhost:8080/api/payouts/3/pay -H "X-User-Id: 6"
curl -X POST localhost:8080/api/bug-reports/3/payout -H "X-User-Id: 6"   # 409: bug 3 is a duplicate
```

### Reports and triage

Testers submit a bug (`POST /api/playtests/{id}/bug-reports`: feature, title, severity, steps to reproduce,
expected and actual result) or feedback (`POST /api/playtests/{id}/feedback-reports`: fun and difficulty 1-5,
comments) while the playtest is OPEN. Both are a `Report`; every report goes through the same workflow:

```
NEW -> IN_TRIAGE -> VERIFIED -> FIXED -> CLOSED
                 -> DUPLICATE | REJECTED        (final)
                 -> NEEDS_INFO -> IN_TRIAGE
```

Any other change is refused with 409. The QA lead makes every step with `POST /api/reports/{id}/status`; the
game's developer may also mark a VERIFIED bug FIXED. A duplicate needs its original:
`POST /api/bug-reports/{id}/duplicate` with `{"originalId": ...}`, and the earliest report always stays the
original. The QA lead can correct the severity until the bug is verified: `PUT /api/bug-reports/{id}/severity`.
A tester sees their own reports and the confirmed bugs of others; the developer, QA lead, finance and admin see
everything. `GET /api/builds/{id}/known-issues` lists a build's verified bugs (title and severity only).

Sample data: on the Orbit Rush beta (playtest 3) Quinn verified bugs 1, 2 and 4, marked 3 as a duplicate of 2,
and left 5 NEW. Report 6 is Leo's feedback.

```bash
curl localhost:8080/api/builds/3/known-issues
curl localhost:8080/api/playtests/3/reports -H "X-User-Id: 4"                 # Leo: no NEW report of Tina's
curl -X POST localhost:8080/api/reports/5/status -H "X-User-Id: 5" -H "Content-Type: application/json" \
     -d '{"status":"CLOSED"}'                                                 # 409: NEW -> CLOSED
curl -X POST localhost:8080/api/reports/5/status -H "X-User-Id: 5" -H "Content-Type: application/json" \
     -d '{"status":"IN_TRIAGE"}'
```

### Sessions and bookings

A developer adds time slots to a playtest: `POST /api/playtests/{id}/sessions` with a start time, duration,
capacity and platform. Testers book a place in an OPEN playtest's session: `POST /api/sessions/{id}/bookings`.
A booking is refused (409) when it overlaps another booking of the same tester, when the session is full, or when
the tester's platform is not the session's. Sessions that touch (10:00-11:00 and 11:00-12:00) are fine.
Booking writes a mock reminder to the log. A tester cancels before the start with `POST /api/bookings/{id}/cancel`;
after the start the developer records `POST /api/bookings/{id}/attended` or `/no-show`.
`GET /api/playtests/{id}/attendance` shows per tester how many sessions they attended and missed (developer
and finance only).

Sample data: Lantern Keeper (playtest 1, Windows) has sessions 1 (tomorrow 10:00-11:00, Tina booked) and
2 (11:00-12:00, one place). Orbit Rush (playtest 3, Android) has session 3 (yesterday, Leo attended) and session 4.

```bash
curl localhost:8080/api/playtests/1/sessions
curl -X POST localhost:8080/api/sessions/2/bookings -H "X-User-Id: 3"   # Tina books 11:00, touching is fine
curl -X POST localhost:8080/api/sessions/2/bookings -H "X-User-Id: 4"   # 409: Leo plays on Android
curl -X POST localhost:8080/api/sessions/2/bookings -H "X-User-Id: 8"   # 409: Tina took the only place
curl localhost:8080/api/bookings -H "X-User-Id: 3"                      # Tina's bookings
curl localhost:8080/api/playtests/3/attendance -H "X-User-Id: 6"        # finance: Leo attended 1 session
```

### Record lock and audit log

A QA lead who triages a report holds a **record lock** on it for 15 minutes after their last triage action. Any
triage step (status, duplicate, severity) takes or renews the lock. While Quinn holds it, Nadia's changes are
refused with 409; everyone can still read the report. A final status (DUPLICATE, REJECTED, CLOSED) drops the lock.

The **audit log** keeps who changed what, when, and old -> new, for: report status and severity, playtest budget
(adding a feature) and reward rule, and payout approval and payment. QA leads, finance and admins can read it.

| What | Endpoint |
| --- | --- |
| Lock a report (QA lead) | `POST /api/reports/{id}/lock` |
| Release it (holder or admin) | `DELETE /api/reports/{id}/lock` |
| Is it locked, by whom, until when | `GET /api/reports/{id}/lock` |
| History of one record | `GET /api/audit-log?recordType=REPORT&recordId=5` (`REPORT`, `PLAYTEST`, `PAYOUT`) |
| The 100 latest changes | `GET /api/audit-log` |
| Your own account / all accounts (admin) | `GET /api/users/me`, `GET /api/users` |

```bash
curl -X POST localhost:8080/api/reports/5/status -H "X-User-Id: 5" -H "Content-Type: application/json" \
     -d '{"status":"IN_TRIAGE"}'                                         # Quinn starts triage, takes the lock
curl -X PUT localhost:8080/api/bug-reports/5/severity -H "X-User-Id: 9" -H "Content-Type: application/json" \
     -d '{"severity":"MAJOR"}'                                           # 409: being triaged by Quinn Larsen
curl localhost:8080/api/reports/5/lock
curl -X DELETE localhost:8080/api/reports/5/lock -H "X-User-Id: 5"      # Quinn is done, Nadia can go ahead
curl "localhost:8080/api/audit-log?recordType=REPORT&recordId=5" -H "X-User-Id: 6"
```

All endpoints are listed in Swagger UI.

## Project structure

```
src/main/java/com/playtestmanager/
  controller/   REST endpoints, thin, no business rules
  service/      all business rules, unit tested with Mockito
  repository/   Spring Data JPA repositories
  model/        entities and enums (money = BigDecimal, statuses = enums)
  dto/          request/response objects, validated with @Valid
  exception/    PlaytestException + subclasses, GlobalExceptionHandler
  config/       sample data loader, clock
```

`model/` holds the JPA entities for every area: games, builds and playtests (A), sessions and bookings (B),
reports with `BugReport` and `FeedbackReport` as subclasses (C), wallets, token transactions, reward rules and
payouts (D), and users, record locks and audit entries (E), plus their enums.

## How we work

- Never commit straight to `main`. Make a branch per feature (`feature/booking-conflicts`), then
  open a pull request so someone else reviews it.
- Commit small and often, with messages that say what changed, like `Add session capacity check`.
- Write the unit tests together with the service method, using Arrange / Act / Assert and names like
  `bookSession_rejectsFullSession()`.
- Every business-rule error is a subclass of `PlaytestException`. Never `return null`, never use
  empty catch blocks, never call `printStackTrace()`.
- `./mvnw test` must be green before you merge.
- Log every piece of AI-assisted code in the table below.

## AI usage log

| Where in the code | Tool | What we asked for | What we changed | How we tested it |
| --- | --- | --- | --- | --- |
| Project skeleton (pom.xml, packages, empty model stubs) | Claude | Project setup from our proposal | Reviewed together | `mvnw test`, app starts |
| `GlobalExceptionHandler`, `ErrorResponse`, `PlaytestException` | Claude | Central error handling in the format the brief asks for | | `GlobalExceptionHandlerTest` |
| M1 diagrams (`docs/design/*.puml`), `docs/M1-Design.pdf` | Claude | Use-case, class and ER diagrams from our proposal and area split | | Checked against the proposal |
| Area A: `Game`, `Build`, `Playtest`, minimal `User` | Claude | Entities from our class diagram | | Used by the service tests and the sample data |
| Area A: `GameService`, `PlaytestService` | Claude | Services with the ownership, duplicate version and date rules from issue #1 | | `GameServiceTest`, `PlaytestServiceTest` (20 tests). Broke the date rule on purpose: 2 tests failed |
| Area A: controllers, DTOs, `SampleDataLoader`, extra cases in `GlobalExceptionHandler` | Claude | REST endpoints, request validation, invented sample data, 400 for a missing `X-User-Id` header | | `RequestValidationTest`, plus every error case tried with curl against the running app |
| Token flow: `Wallet`, `TokenTransaction`, `TestFeature`, `FeatureType`, `TokenLedgerService`, `TokenController`, playtest DRAFT/OPEN/CLOSED | Claude | Token transactions and different costs per tested feature, as the professor asked | | `TokenLedgerServiceTest` (17), `PlaytestServiceTest` (19), `TokenModelTest`, `TokenFlowIntegrationTest` checks that all balances match the transactions; every endpoint tried with curl |
| Formal proposal (`docs/Proposal.pdf`), updated M1 diagrams | Claude | Proposal following the six points in the guide, token flow added to the design | | Checked against the guide and the code |
| Area B: `PlaytestSession`, `Booking`, `SessionService`, `SessionController`, `NotificationService`, tester platform on `User` | Claude | Sessions and bookings with the overlap, capacity and platform rules from issue #2, attendance for the reward rules, attendance list per tester | | `SessionServiceTest` (28), `PlaytestSessionTest` (8), `SessionBookingIntegrationTest` (2) against H2 with the sample data. Broke the overlap rule on purpose (touching counted as overlap): 2 tests failed |
| Area C: `Report` workflow (`ReportStatus.nextStatuses`), `BugReport` details and duplicates, `FeedbackReport`, `ReportService`, `ReportController`, report DTOs and exceptions, FIXED counted as confirmed for payouts, sample reports triaged through the service | Claude | Bug and feedback reports with the triage workflow, the earliest-report-stays-original duplicate rule and the known-issues list from issue #3, built on the minimal `Report`/`BugReport` from area D | | `ReportWorkflowTest` (all 64 status pairs), `ReportServiceTest` (29), `ReportTriageIntegrationTest` (4) against H2 with the sample data. Let DUPLICATE and REJECTED move to CLOSED on purpose: 5 tests failed. Every endpoint tried with curl |
| `PlaytestService.closePlaytest`: no closing while payouts wait | Claude | Follow-up from the review of #9 | | `closePlaytest_rejectsWhilePayoutsAreWaiting`, `TokenFlowIntegrationTest` (sample beta with a pending payout) |
| Area E: `RecordLock`, `AuditEntry`, `RecordLockService`, `AuditService`, `UserService`/`UserController`, `AuditController`, email on `User`, lock and audit hooks in `ReportService`, `PlaytestService` and `PayoutService` | Claude | The record lock and audit log from issue #5, hooked into the triage, budget, reward rule and payout methods, plus user accounts. Built for Will | | `RecordLockServiceTest` (13), `AuditServiceTest` (5), `UserServiceTest` (4), `RecordLockTest` (4), 13 new tests in the Report (9), Payout (3) and Playtest (1) service tests, `RecordLockIntegrationTest` (4) and `RecordLockConcurrencyTest` (two QA leads lock at the same moment, one wins). Broke the expiry rule on purpose (a lock is never active): 8 tests failed. Every endpoint tried with curl |
| `PayoutService.createPayout`: only for open playtests, and waiting payouts count against the feature's pot | Claude | Follow-up from the reviews of #11 and #12: a payout that can never be paid would keep the playtest from closing | | `createPayout_rejectsBugOfAClosedPlaytest`, `createPayout_rejectsRewardBiggerThanWhatIsLeftAfterWaitingPayouts`, `createPayout_allowsRewardThatExactlyFillsTheRestOfThePot` |
