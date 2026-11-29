# Area B: Sessions and bookings (Kiril Petrovski)

Material for the final report, the demo and the Q&A. Issue #2, PR #10.

## 1. Report section (copy into the report PDF)

### Requirements
- A developer adds time slots (sessions) to a playtest: start time, duration, capacity and the platform the
  tester must play on.
- A tester books a place in a session, and can cancel it before the session starts.
- After a session starts, the developer records for each booking whether the tester came (ATTENDED) or not
  (NO_SHOW).
- A booking sends a reminder (mock notification, written to the log).
- Rules:
  - a tester cannot book two sessions that overlap in time (409)
  - a full session cannot be booked (409)
  - the tester's platform must match the session's (409)

### Classes
| Class | Role |
| --- | --- |
| `PlaytestSession` (entity) | One time slot of a `Playtest`. Knows its `endTime()` and whether it `overlaps(other)` another session. |
| `Booking` (entity) | One tester's place in one session. Status BOOKED → CANCELLED, ATTENDED or NO_SHOW. |
| `BookingStatus`, `SessionStatus` (enums) | Fixed sets of states, as the brief asks. |
| `SessionService` | Every rule above. Unit tested with Mockito, with no database. |
| `NotificationService` | The mock reminder. Swapping it for real e-mail doesn't touch `SessionService`. |
| `SessionController` | Thin REST layer: reads `X-User-Id`, calls the service, returns DTOs. |
| `SessionRequest`, `SessionResponse`, `BookingResponse`, `AttendanceResponse` (DTOs) | The API never exposes entities. `SessionRequest` is checked with `@Valid` (15–480 minutes, capacity 1–100). |
| `SessionConflictException`, `SessionFullException`, `PlatformMismatchException`, `InvalidBookingStateException` | Subclasses of `PlaytestException`. `GlobalExceptionHandler` turns them into the shared error body. |

Relationships: `Playtest 1 — * PlaytestSession 1 — * Booking * — 1 User (tester)`.

### Design decisions
- **When two sessions overlap.** A session covers `[start, start + duration)`: the start minute is included,
  the end minute is not. Two sessions overlap when
  `a.start < b.end && b.start < a.end`, so 10:00–11:00 and 11:00–12:00 touch but don't overlap. A tester can
  book back-to-back sessions. The rule lives on the entity (`PlaytestSession.overlaps`), so it is tested without
  Spring.
- **What counts towards capacity.** Every booking that isn't CANCELLED. A no-show still used the place, so it
  still counts. Cancelling frees the place.
- **Only BOOKED can change.** CANCELLED, ATTENDED and NO_SHOW are final. The service throws
  `InvalidBookingStateException` (409). The entity also refuses, as a safety net.
- **Time rules:**
  - cancelling only before the start
  - recording attendance only after the start
  - creating a session only in the future and within the playtest's dates
  - "now" comes from an injected `Clock`, so tests use a fixed time
- **Who may do what.** The caller is identified by the `X-User-Id` header, like the other areas:
  - only TESTERs book
  - a tester cancels only their own booking
  - only the developer who owns the game creates sessions, records attendance and sees who booked
  - attendance per tester is visible to that developer and to FINANCE
- **Concurrency (the last free place).** `bookSession` loads the session with a pessimistic write lock
  (`PlaytestSessionRepository.findByIdForUpdate`) inside the `@Transactional` service method. Two testers
  booking the last place at the same moment are handled one after the other: the second one sees the session
  as full and gets `SessionFullException`.
- **The link to rewards (area D).** Attendance is stored as `BookingStatus.ATTENDED`. Area D can read it with
  `SessionService.findAttendedBookings(playtestId)`, `BookingRepository.countBySessionPlaytestIdAndTesterIdAndStatus`
  or `GET /api/playtests/{id}/attendance`, for a "flat reward per attended session" rule.

### Endpoints
| Method and path | Who | What |
| --- | --- | --- |
| `POST /api/playtests/{id}/sessions` | owning developer | create a session |
| `GET /api/playtests/{id}/sessions` | anyone | sessions with places taken and left |
| `GET /api/sessions/{id}` | anyone | one session |
| `POST /api/sessions/{id}/bookings` | tester | book (all three rules checked) |
| `GET /api/sessions/{id}/bookings` | owning developer | who booked |
| `GET /api/bookings` | caller | my bookings |
| `POST /api/bookings/{id}/cancel` | the booking's tester | cancel before the start |
| `POST /api/bookings/{id}/attended`, `/no-show` | owning developer | record attendance after the start |
| `GET /api/playtests/{id}/attendance` | owning developer, finance | attended and no-show count per tester |

### Testing summary
- `SessionServiceTest`: 28 JUnit 5 + Mockito tests, Arrange / Act / Assert, with a normal and an error case for
  every rule.
  - overlap: an overlapping session is rejected, the same session twice is rejected, a touching session
    (11:00 right after 10:00–11:00) is allowed
  - capacity: the last free place (2 of 3 taken) can be booked, a full session (3 of 3) is rejected
  - platform: another platform is rejected, a tester with no platform is rejected
  - access: a non-tester can't book, a tester can't cancel someone else's booking, another developer can't
    record attendance, a tester can't see attendance
  - state and time: a draft playtest, a session that already started, cancelling after the start, recording
    before the start, recording twice
- `PlaytestSessionTest`: 8 tests on the entity: overlap edge cases (shared time, one inside the other, same
  time, touching, gap) and the booking state rules.
- `SessionBookingIntegrationTest`: 2 `@SpringBootTest` tests against H2 with the sample data, checking the real
  repository queries (capacity count, attendance per playtest).
- Checked that the tests can fail: changed `overlaps` to count touching sessions as overlapping, and 2 tests
  failed. Changed back.

### AI usage log entry
| Where in the code | Tool | What we asked for | What we changed | How we tested it |
| --- | --- | --- | --- | --- |
| Area B: `PlaytestSession`, `Booking`, `SessionService`, `SessionController`, `NotificationService`, tester platform on `User` | Claude | Sessions and bookings with the overlap, capacity and platform rules from issue #2, attendance for the reward rules | Clearer message for booking the same session twice, extra sample tester for the "full" demo | 38 tests (see above). Broke the overlap rule on purpose: 2 tests failed. Every endpoint tried with curl |

## 2. Demo script (about 2 minutes, Swagger UI or curl)

Sample users: 1 Alex (developer, Lantern Keeper), 3 Tina (tester, Windows), 4 Leo (tester, Android),
6 Fiona (finance), 8 Mia (tester, Windows).

1. **Show the sessions.** `GET /api/playtests/1/sessions`: tomorrow 10:00–11:00 (Tina already booked, 2 places
   left) and 11:00–12:00 (1 place).
2. **Touching is fine.** Tina books the 11:00 session: `POST /api/sessions/2/bookings` with `X-User-Id: 3` →
   201. Point out the reminder line in the console: `[mock notification] To tina.tester: ...`.
3. **Full session.** Mia tries the same session: `X-User-Id: 8` → 409 "Session 2 is already full".
4. **Wrong platform.** Leo (Android) tries session 1: `X-User-Id: 4` → 409 "needs a WINDOWS tester".
5. **Overlap.** As Alex, create a session at 10:30 tomorrow:
   `POST /api/playtests/1/sessions` with `X-User-Id: 1` and
   `{"startTime":"<tomorrow>T10:30:00","durationMinutes":60,"capacity":5,"platform":"WINDOWS"}`.
   Tina tries to book it → 409 "Session … overlaps session … that you already booked".
6. **Attendance for rewards.** As Fiona: `GET /api/playtests/3/attendance` with `X-User-Id: 6` → Leo attended
   1 session. As Tina (`X-User-Id: 3`) → 403. This is the data a per-session reward pays on.
7. **Tests.** Run `SessionServiceTest` in IntelliJ: 28 green.

## 3. Questions you may be asked, with short answers
- *Why `<` and not `<=` in `overlaps`?* So sessions that only touch are not counted as overlapping. The test
  `overlaps_falseForSessionsThatTouch` fails if it is changed.
- *What happens if two testers take the last place at the same time?* The session row is locked
  (`PESSIMISTIC_WRITE`) while booking, so the second one waits, then sees the session as full and gets a 409.
- *Why does a no-show still count towards capacity?* The tester held the place until the session started, so
  nobody else could have used it.
- *Why is the overlap check in Java and not in SQL?* A tester has only a few BOOKED bookings, and in Java the rule
  sits on the entity and is easy to unit test. In SQL it would be a custom query.
- *Where is the tester's platform?* `User.platform`, added by area B. Area E owns `User`.
- *How do you test time rules without waiting?* `SessionService` takes a `Clock`, and the tests pass
  `Clock.fixed(...)`.
