# Area E: Users, access rules, record lock and audit log (Will Kaspersen)

Material for the final report, the demo and the Q&A. Issue #5. Built by Will Kaspersen on top of area C
(PR #12). Elshan Ragimov presents it, so sections 2 and 3 are the script and Q&A to present from.

## 1. Report section (copy into the report PDF)

### Requirements
- Every user has one role (DEVELOPER, TESTER, QA_LEAD, FINANCE, ADMIN), a username, display name, optional
  email, and for testers the platform they play on.
- Every rule about who may do what is checked in the service layer and refused with
  `UnauthorizedActionException` (403). For example a tester cannot triage and cannot see other testers'
  unverified reports.
- **Record lock.** A QA lead locks a report while triaging it. A second QA lead (or anyone else) who tries to
  change it gets `RecordLockedException` (409). The lock expires 15 minutes after the holder's last action.
  Other users can read the report meanwhile.
- The lock is taken inside a `@Transactional` service method, so two users can't both get it.
- **Audit log.** Changes to severity, report status, budget, reward rule and payout approval are logged: who,
  when, old -> new.

### Classes
| Class | Role |
| --- | --- |
| `User` (entity) | Username, display name, email, role, platform. `hasRole(role)`. |
| `RecordLock` (entity) | Report (unique), holder, locked at, expires at. `isActiveAt(now)`, `isHeldBy(user)`, `hand(user, now)`. `DURATION` = 15 minutes. |
| `AuditEntry` (entity) | Record type + id, field, old value, new value, changed by, changed at. No setters: entries are only added. |
| `AuditRecordType` (enum) | REPORT, PLAYTEST, PAYOUT. |
| `RecordLockService` | Lock, unlock, show; `claim` and `requireNotLockedByOther` for `ReportService`; `release` when a report is final. |
| `AuditService` | `record(...)` for the other services; `history` and `latest` for QA leads, finance and admins. |
| `UserService` | `requireUser` for every service, own account, list of all users (admin). |
| `AuditController`, `UserController` | Thin REST layer. |
| `RecordLockedException` | Subclass of `PlaytestException`, 409. |

Relationships: `Report 1 — 0..1 RecordLock * — 1 User (holder)`, `AuditEntry * — 1 User (changed by)`.
An audit entry points at its record by type and id, not by a foreign key.

### Design decisions
- **The lock is taken by the triage itself.** Every triage step in `ReportService` (`changeStatus`,
  `markDuplicate`, `changeSeverity`) calls `RecordLockService.claim` first. So the lock can't be forgotten: a QA
  lead who skips `POST /lock` still takes it with their first change. `POST /lock` exists to claim a report
  before the first change, e.g. while reading the steps to reproduce.
- **Why two users can't both get it.** Three layers, all inside one transaction:
  1. the existing lock row is read with `SELECT ... FOR UPDATE` (`@Lock(PESSIMISTIC_WRITE)`), so a second
     request waits until the first one commits, then sees the new holder;
  2. if there is no row yet, `report_id` is `unique`, so the database refuses the second insert, and the service
     turns that into `RecordLockedException`;
  3. the lock and the change it protects are in the same transaction, so a refused change also rolls back.
  `RecordLockConcurrencyTest` starts two threads at the same moment and checks that exactly one wins.
- **Expiry without a scheduler.** A lock is not deleted when it expires; it is just no longer active
  (`isActiveAt(now)`). The next user takes the row over. No background job, and `Clock` makes it testable.
- **Renewed on every action, released when final.** Each triage step gives the holder 15 more minutes. When a
  report reaches DUPLICATE, REJECTED or CLOSED, nobody triages it any more, so the lock is dropped.
- **The developer marking FIXED doesn't take the lock.** That isn't triage, so they shouldn't block the QA lead
  for 15 minutes. They are still refused while a QA lead holds it.
- **Reading never needs the lock.** `getReport` and `listReports` don't touch it.
- **The audit entry is in the same transaction as the change.** If the change fails, the entry is rolled back;
  a change can never be saved without its entry. Nothing is logged when the value stays the same.
- **Old and new values as text.** One table for every kind of change. The values are what a person reads in
  the log (`MAJOR -> CRITICAL`, `800 -> 1100`, `SEVERITY_BOUNTY 200/80/20 -> FLAT 50`).
- **No password login.** Spring Security was an optional bonus in the issue. Adding it a few days before the
  deadline would change every endpoint, every curl example and every integration test of the other areas. The
  access rules are all in the services, which is where the brief wants them, and they are unit tested. The
  `X-User-Id` header stays the way to say who is calling.

### What is logged
| Record | Field | Where | Example |
| --- | --- | --- | --- |
| REPORT | status | `ReportService.changeStatus`, `markDuplicate` | `IN_TRIAGE -> DUPLICATE of report 2` |
| REPORT | severity | `ReportService.changeSeverity` | `MINOR -> MAJOR` |
| PLAYTEST | budget | `PlaytestService.addFeature` | `0 -> 800` |
| PLAYTEST | rewardRule | `PayoutService.setRewardRule` | `SEVERITY_BOUNTY 200/80/20 -> FLAT 50` |
| PAYOUT | status | `PayoutService.approvePayout`, `payPayout` | `PENDING -> APPROVED` |

### Who may do what
| Action | Allowed |
| --- | --- |
| Lock a report | QA lead |
| Release a lock | its holder, or an admin |
| See whether a report is locked | anyone |
| Read the audit log | QA lead, finance, admin |
| See all users | admin |
| See your own account | anyone |
| Triage, see reports | see area C |

### Endpoints
| Method and path | Who | What |
| --- | --- | --- |
| `POST /api/reports/{id}/lock` | QA lead | lock for 15 minutes, or renew |
| `DELETE /api/reports/{id}/lock` | holder or admin | release (204) |
| `GET /api/reports/{id}/lock` | anyone | `locked`, holder, until when |
| `GET /api/audit-log?recordType=&recordId=` | QA lead, finance, admin | one record's history, oldest first |
| `GET /api/audit-log` | QA lead, finance, admin | the 100 latest changes, newest first |
| `GET /api/users/me` | anyone | own account |
| `GET /api/users` | admin | all accounts |

### Testing summary
- `RecordLockTest` (4): 15 minutes, gone at exactly 15 minutes, renewal, handing over.
- `RecordLockServiceTest` (13, Mockito): free lock, second QA lead refused, holder renews, expired lock taken
  over, only QA leads, unknown report, lost insert race is a 409, release by holder / other QA lead (refused) /
  admin, lock shown while active and not after expiry, `requireNotLockedByOther`.
- `AuditServiceTest` (5): who / when / old / new saved, no entry for an unchanged value, history for a QA lead,
  tester refused, latest for finance.
- `UserServiceTest` (4): own account with email, unknown user, admin list, tester refused.
- 13 new tests in `ReportServiceTest`, `PayoutServiceTest` and `PlaytestServiceTest`: every hook takes the lock
  and writes the entry; a refused change writes nothing; a tester is refused before the lock is touched; a final
  status releases the lock; reading never touches it.
- `RecordLockIntegrationTest` (4, H2 + sample data): Nadia is locked out while Quinn triages but can read, and
  can go ahead after Quinn releases; the triage is in the log; the sample data already has report, playtest and
  payout entries.
- `RecordLockConcurrencyTest` (1): two QA leads lock the same report at the same moment in two threads, each in
  its own committed transaction. Exactly one gets it.
- Checked that the tests can fail: made `isActiveAt` always false, and 8 tests failed. Changed back.

## 2. Demo script (about 2 minutes, curl or Swagger UI)

Sample users: 5 Quinn (QA lead), 9 Nadia (second QA lead), 6 Fiona (finance), 3 Tina (tester), 7 Adam (admin).

1. **Starts unlocked.** `GET /api/reports/5/lock` → `{"locked":false}`.
2. **Quinn triages.** `POST /api/reports/5/status` with `{"status":"IN_TRIAGE"}` as Quinn (`X-User-Id: 5`).
   `GET /api/reports/5/lock` now shows Quinn and the time it expires.
3. **Nadia is locked out.** `PUT /api/bug-reports/5/severity` with `{"severity":"MAJOR"}` as Nadia
   (`X-User-Id: 9`) → 409 "Report 5 is being triaged by Quinn Larsen until HH:mm" (15 minutes after step 2).
   `GET /api/reports/5` as Nadia still works.
4. **Release.** `DELETE /api/reports/5/lock` as Quinn → 204. Nadia's severity change now works.
5. **Audit log.** `GET /api/audit-log?recordType=REPORT&recordId=5` as Fiona (`X-User-Id: 6`): Quinn's status
   change and Nadia's `MINOR -> MAJOR`, with times. `GET /api/audit-log` shows the sample data's payouts and
   budgets too. As Tina (`X-User-Id: 3`) → 403.
6. **Tests.** Run `RecordLockServiceTest` and `RecordLockConcurrencyTest` in IntelliJ.

## 3. Questions you may be asked, with short answers
- *What stops two QA leads from both getting the lock?* The lock row is read `FOR UPDATE` inside a
  `@Transactional` method, and `report_id` is unique, so the second insert fails. The concurrency test proves it.
- *Why not `synchronized`?* It only works inside one JVM. Two app instances would both hand out the lock. The
  database is shared, so the database decides.
- *How does a lock expire? Is there a timer?* No timer. `expiresAt` is stored; after that time the lock counts
  as free and the next user takes the row over.
- *Why 15 minutes from the last action, not from the first?* A QA lead working through a long report shouldn't
  lose the lock halfway. Someone who walks away loses it 15 minutes later.
- *Can the audit log be changed?* Not through the code: `AuditEntry` has no setters and no endpoint changes or
  deletes entries.
- *What if the change fails after the entry is written?* Same transaction, so both are rolled back.
- *Why no login?* See design decisions. All access rules are in the services and tested, the header only says
  who is calling.
