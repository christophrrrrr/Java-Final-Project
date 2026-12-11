# Area C: Reports and triage (Will Kaspersen)

Material for the final report, the demo and the Q&A. Issue #3.

## 1. Report section (copy into the report PDF)

### Requirements
- A tester submits a **bug report** (feature, title, severity, steps to reproduce, expected and actual result)
  or a **feedback report** (fun and difficulty from 1 to 5, comments) for an OPEN playtest.
- A QA lead triages every report through a fixed workflow. Any other status change is refused with
  `InvalidStatusTransitionException` (409):

  ```
  NEW -> IN_TRIAGE -> VERIFIED -> FIXED -> CLOSED
                   -> DUPLICATE            (final)
                   -> REJECTED             (final)
                   -> NEEDS_INFO -> IN_TRIAGE
  ```
- When a bug is marked as a duplicate, the earliest report stays the original.
- Each build has a known-issues list: its verified bugs, title and severity only.

### Classes
| Class | Role |
| --- | --- |
| `Report` (abstract entity) | What every report shares: playtest, author, status, submitted time, and `changeStatus`, which enforces the workflow. |
| `BugReport` (entity) | Extends `Report`: feature, title, severity, steps, expected/actual result, `duplicateOf`. Knows `isConfirmed()` (used by payouts) and `isEarlierThan(other)`. |
| `FeedbackReport` (entity) | Extends `Report`: fun and difficulty rating (1–5), comments. Same workflow, never paid. |
| `ReportStatus` (enum) | The 8 statuses and the workflow itself: `nextStatuses()`, `canMoveTo(next)`, `isFinal()`. |
| `ReportService` | Every rule: who submits, who triages, the duplicate rule, severity changes, who sees what, known issues. Unit tested with Mockito. |
| `ReportController` | Thin REST layer: reads `X-User-Id`, calls the service, returns DTOs. |
| `BugReportRequest`, `FeedbackReportRequest`, `StatusChangeRequest`, `DuplicateRequest`, `SeverityRequest`, `ReportResponse`, `KnownIssueResponse` (DTOs) | The API never exposes entities. Requests are checked with `@Valid`. |
| `InvalidStatusTransitionException`, `InvalidDuplicateException`, `InvalidReportStateException` | Subclasses of `PlaytestException`, all 409. |

Relationships: `Playtest 1 — * Report * — 1 User (author)`, `BugReport * — 1 TestFeature`,
`BugReport * — 0..1 BugReport (duplicateOf)`.

### Design decisions
- **Inheritance.** `Report` is abstract, with `BugReport` and `FeedbackReport` as subclasses, stored in one table
  (`SINGLE_TABLE`, column `report_type`). One table keeps "all reports of a playtest" a single simple query, and
  the workflow lives once in the parent class. The cost is that subclass columns must be nullable.
- **The workflow lives in the enum.** `ReportStatus.nextStatuses()` is the whole transition table in one
  `switch`. `Report.changeStatus` asks `canMoveTo` and throws if the answer is no, so the rule can't be skipped
  from any service, the sample data or a test.
- **DUPLICATE, REJECTED and CLOSED are final.** Payouts (area D) pay confirmed bugs, which includes CLOSED. If a
  duplicate or rejected bug could move on to CLOSED, it would become payable. Making them final closes that gap.
- **FIXED counts as confirmed.** A bug goes VERIFIED → FIXED → CLOSED. Before this change, payouts only accepted
  VERIFIED or CLOSED, so a bug that had already been fixed could not be paid until it was closed.
  `BugReport.isConfirmed()` now accepts all three.
- **The earliest report stays the original.** `markDuplicate` refuses when the chosen original was submitted
  after the report being marked, and says which way round it should be. Same timestamp: the lower id wins. If the
  chosen original is itself a duplicate, the link follows it to its original, so every duplicate points straight
  at the first report. When a bug that already has duplicates is itself marked as a duplicate, its duplicates are
  moved to the new original (each move is audited), so no chain is ever stored. The original must be in the same
  playtest and must not be rejected; an original can still be rejected later, its duplicates then stay DUPLICATE.
- **DUPLICATE only through its own endpoint.** A duplicate without an original is meaningless, so the generic
  status endpoint refuses DUPLICATE and points to `/duplicate`.
- **Severity is frozen once verified.** The QA lead can correct it during triage. After VERIFIED the reward
  amount depends on it, so changing it would change what finance pays.
- **Who may do what** (via `X-User-Id`, like the other areas):
  - only TESTERs submit reports
  - only the QA lead triages; the game's developer may only mark a VERIFIED bug FIXED
  - a tester sees their own reports and other testers' *confirmed* bugs, never others' unverified ones
  - the game's developer, QA leads, finance and admins see every report
  - the known-issues list is public, so it shows only title and severity

### Left for area E
The issue for area E (#5) owns the **record lock** (a QA lead locks a report while triaging it, 409 for a
second QA lead, expires after 15 minutes) and the **audit log** (including severity changes). The hooks are
ready: every triage action goes through `ReportService.changeStatus`, `markDuplicate` or `changeSeverity`, so the
lock check and the audit entry each go in one place per action.

### Endpoints
| Method and path | Who | What |
| --- | --- | --- |
| `POST /api/playtests/{id}/bug-reports` | tester | submit a bug |
| `POST /api/playtests/{id}/feedback-reports` | tester | submit feedback |
| `GET /api/playtests/{id}/reports` | caller | the reports the caller may see, oldest first |
| `GET /api/reports/{id}` | caller | one report (403 for another tester's unverified report) |
| `POST /api/reports/{id}/status` | QA lead (developer: FIXED only) | one step in the workflow |
| `POST /api/bug-reports/{id}/duplicate` | QA lead | mark as duplicate of an earlier report |
| `PUT /api/bug-reports/{id}/severity` | QA lead | correct the severity before verification |
| `GET /api/builds/{id}/known-issues` | anyone | verified bugs of a build, most severe first |

### Testing summary
- `ReportWorkflowTest`: every one of the 64 status pairs. The 8 allowed changes are applied, the 56 others throw
  and leave the status unchanged. Also checks the final statuses, `isConfirmed`, `markDuplicateOf`,
  `isEarlierThan` and the feedback rating bounds.
- `ReportServiceTest`: 29 JUnit 5 + Mockito tests, Arrange / Act / Assert, a normal and an error case for every
  rule: submitting (non-tester, closed playtest, feature of another playtest), triage (QA lead, tester, owning and
  other developer, DUPLICATE through the status endpoint), duplicates (newer original refused, chain to the
  first report, other playtest, itself, rejected original), severity (during triage, after verification),
  visibility (tester, developer, finance) and known issues.
- `ReportTriageIntegrationTest`: 4 `@SpringBootTest` tests against H2 with the sample data. A new bug goes
  submitted → triaged → verified → paid by finance; the sample duplicate points at the earlier report and
  cannot be paid; known issues come back in severity order.
- Checked that the tests can fail: let DUPLICATE and REJECTED move to CLOSED, and 5 tests failed. Changed back.

### AI usage log entry
| Where in the code | Tool | What we asked for | What we changed | How we tested it |
| --- | --- | --- | --- | --- |
| Area C: `Report` workflow (`ReportStatus.nextStatuses`), `BugReport` details and duplicates, `FeedbackReport`, `ReportService`, `ReportController`, report DTOs and exceptions, FIXED counted as confirmed for payouts, sample reports triaged through the service | Claude | Bug and feedback reports with the triage workflow, the earliest-report-stays-original duplicate rule and the known-issues list from issue #3, built on the minimal `Report`/`BugReport` from area D | | `ReportWorkflowTest` (all 64 status pairs), `ReportServiceTest` (29), `ReportTriageIntegrationTest` (4) against H2 with the sample data. Let DUPLICATE and REJECTED move to CLOSED on purpose: 5 tests failed. Every endpoint tried with curl |

## 2. Demo script (about 2 minutes, Swagger UI or curl)

Sample users: 3 Tina (tester), 4 Leo (tester), 5 Quinn (QA lead), 2 Sam (developer, Orbit Rush), 6 Fiona (finance).

1. **Known issues.** `GET /api/builds/3/known-issues`: three verified bugs, critical first, title and severity
   only.
2. **Who sees what.** `GET /api/playtests/3/reports` as Leo (`X-User-Id: 4`): his own reports and Tina's
   verified ones, not her NEW report 5 or her duplicate 3. As Quinn (`X-User-Id: 5`): all six.
3. **Forbidden jump.** Quinn moves report 5 straight to CLOSED:
   `POST /api/reports/5/status` with `{"status":"CLOSED"}` → 409 "A report cannot go from NEW to CLOSED, allowed
   next: [IN_TRIAGE]".
4. **The workflow.** Quinn sends `IN_TRIAGE`, then `NEEDS_INFO`, then `IN_TRIAGE` again. Each response lists
   `nextStatuses`.
5. **Earliest stays original.** Tina submits a new colours bug (`POST /api/playtests/3/bug-reports`, feature 5).
   Quinn tries to mark the old report 5 as a duplicate of the new one → 409 "5 stays the original". The other way
   round works after triaging the new one.
6. **Into payouts.** Quinn verifies report 5. Fiona: `POST /api/bug-reports/5/payout` with `X-User-Id: 6` →
   20 tokens pending. Duplicate 3 → 409.
7. **Tests.** Run `ReportWorkflowTest` and `ReportServiceTest` in IntelliJ.

## 3. Questions you may be asked, with short answers
- *Where is the transition table?* `ReportStatus.nextStatuses()`, one `switch`. `Report.changeStatus` is the
  only setter, so nothing can bypass it.
- *Why SINGLE_TABLE and not JOINED?* Listing every report of a playtest is one query with no joins. The price is
  nullable subclass columns, which the request validation and constructors make up for.
- *Why can't a duplicate be closed?* Payouts pay CLOSED bugs. A closed duplicate would be paid twice for the same bug.
- *What if two reports are submitted in the same second?* `isEarlierThan` falls back to the id, which the
  database hands out in order.
- *Can a tester read someone else's bug before it's verified?* No: 403 on `GET /api/reports/{id}`, and it is
  filtered out of the list. Tested in `getReport_testerCannotSeeUnverifiedReportOfAnotherTester`.
- *Why can't the severity change after verification?* The reward depends on it, so it must not move once the bug
  is payable.
