# Playtest Manager

A system where game developers get their games playtested. Testers book a session, play the game,
report bugs, and get a (simulated) reward for every real bug they find. It's the medical center case
from the brief, but for game dev.

## Docs

- [`docs/Proposal.pdf`](docs/Proposal.pdf): the project proposal (M0)
- [`docs/M1-Design.pdf`](docs/M1-Design.pdf): requirements, use cases, class diagram, ER diagram (M1). The diagram sources are in [`docs/design/`](docs/design/) (PlantUML).
- [`docs/brief/`](docs/brief/): the course brief and grading rubric

## Team and areas

Every area has a GitHub issue with its task list. Pick an area in the group chat and assign yourself to its issue.

| Area | What | Issue | Owner |
| --- | --- | --- | --- |
| A | Games, builds, playtests, sample data | [#1](../../issues/1) | Christoph Rintz |
| B | Sessions and bookings (conflict checks) | [#2](../../issues/2) | TBD |
| C | Reports and triage workflow (inheritance) | [#3](../../issues/3) | TBD |
| D | Reward rules, payouts, budget (Strategy) | [#4](../../issues/4) | TBD |
| E | Users, access rules, record lock, audit log | [#5](../../issues/5) | TBD |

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

There's no login yet (area E), so every request that changes something says who is calling with an
`X-User-Id` header. The sample data loaded at startup has these users (all invented):

| Id | User | Role |
| --- | --- | --- |
| 1 | Alex Rivera | Developer (owns "Lantern Keeper") |
| 2 | Sam Okafor | Developer (owns "Orbit Rush") |
| 3 | Tina Park | Tester |
| 4 | Leo Novak | Tester |
| 5 | Quinn Larsen | QA lead |
| 6 | Fiona Hale | Finance |
| 7 | Adam Brooks | Admin |

```bash
curl localhost:8080/api/games
curl -X POST localhost:8080/api/games -H "X-User-Id: 1" -H "Content-Type: application/json" \
     -d '{"title":"Moss Garden","genre":"Cozy sim"}'
# 403: a tester can't create games
curl -X POST localhost:8080/api/games -H "X-User-Id: 3" -H "Content-Type: application/json" -d '{"title":"x"}'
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
  config/       sample data loader, later security
```

The classes in `model/` are empty stubs that name the parts of the system. Each owner fills in the
fields, the JPA mapping and the relationships for their part.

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
