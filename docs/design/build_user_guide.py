"""Build docs/UserGuide.pdf and docs/group9_RunningInstructions.pdf.

Needs: pip install pymupdf
  python docs/design/build_user_guide.py docs
"""
import io
import sys
import pymupdf

OUT_DIR = sys.argv[1]
A4 = pymupdf.paper_rect("a4")
M = 50  # margin in points
JAR = "group9_PlaytestManager.jar"
TEAM = "Christoph Rintz, Kiril Petrovski, Will Kaspersen, Declan van Dam, Elshan Ragimov"

CSS = """
* { font-family: sans-serif; }
body { font-size: 10pt; line-height: 1.35; }
h1 { font-size: 20pt; margin: 0 0 2pt 0; }
h2 { font-size: 13pt; margin: 14pt 0 5pt 0; }
h3 { font-size: 11pt; margin: 10pt 0 4pt 0; }
p.sub { color: #555555; margin-top: 0; }
table { border-collapse: collapse; width: 100%; }
th, td { border: 0.5pt solid #9aa5b5; padding: 3pt 5pt; text-align: left; vertical-align: top; font-size: 9pt; }
th { background-color: #EEF4FB; }
code { font-family: monospace; font-size: 8.5pt; }
pre { font-family: monospace; font-size: 8pt; background-color: #F4F6F8; padding: 5pt; }
li { margin-bottom: 2pt; }
p.note { color: #555555; font-size: 9pt; }
"""

USERS_TABLE = """
<table>
<tr><th>X-User-Id</th><th>Name</th><th>Username</th><th>Role</th><th>Starts with</th></tr>
<tr><td>1</td><td>Alex Rivera</td><td>alex.dev</td><td>Developer</td><td>Owns Lantern Keeper, 2000 tokens</td></tr>
<tr><td>2</td><td>Sam Okafor</td><td>sam.dev</td><td>Developer</td><td>Owns Orbit Rush, 1500 tokens</td></tr>
<tr><td>3</td><td>Tina Park</td><td>tina.tester</td><td>Tester (Windows)</td><td>200 tokens, booked session 1</td></tr>
<tr><td>4</td><td>Leo Novak</td><td>leo.tester</td><td>Tester (Android)</td><td>80 tokens, attended session 3</td></tr>
<tr><td>5</td><td>Quinn Larsen</td><td>quinn.qa</td><td>QA lead</td><td>Triaged the sample reports</td></tr>
<tr><td>6</td><td>Fiona Hale</td><td>fiona.finance</td><td>Finance</td><td>Payout 3 (20 tokens) waits for her</td></tr>
<tr><td>7</td><td>Adam Brooks</td><td>adam.admin</td><td>Admin</td><td></td></tr>
<tr><td>8</td><td>Mia Chen</td><td>mia.tester</td><td>Tester (Windows)</td><td>0 tokens, no bookings</td></tr>
<tr><td>9</td><td>Nadia Sorensen</td><td>nadia.qa</td><td>QA lead (second)</td><td>Used to show the record lock</td></tr>
</table>
<p class="note">All people and emails (<code>username@example.com</code>) are invented. The data is loaded fresh on
every start, so every demo starts from the same state.</p>
"""

LOGIN = """
<h2>2. How to log in</h2>
<p>There is <b>no password login</b>. Spring Security login is an optional bonus in the brief, and we spent that time
on the business rules instead. A caller says who they are with the <code>X-User-Id</code> header, and every service
method checks what that user's role allows before it changes anything. So "logging in as" a role means sending the id
of a user with that role.</p>
<ul>
<li><b>Swagger UI</b> (easiest): open <code>http://localhost:8080/swagger-ui.html</code>, open an endpoint, click
<i>Try it out</i>, and type the user id in the <code>X-User-Id</code> field.</li>
<li><b>curl</b> or Postman: add the header. For example,
<code>curl localhost:8080/api/users/me -H "X-User-Id: 5"</code> returns Quinn Larsen, QA lead.</li>
</ul>
<p>Lists that anyone may see (games, builds, playtests, sessions, feature prices, reward rules, known issues) work
without the header. Everything that changes data, and everything personal (wallet, own bookings, reports, audit log),
needs it.</p>
<table>
<tr><th>Status</th><th>Means</th></tr>
<tr><td>400</td><td>The <code>X-User-Id</code> header is missing, or the request body is not valid (the message says which field)</td></tr>
<tr><td>403</td><td>The user's role may not do this, for example a tester creating a game</td></tr>
<tr><td>404</td><td>The user id, or the game, report, session and so on, does not exist</td></tr>
<tr><td>409</td><td>A business rule says no: a full session, a wrong status step, a record locked by another QA lead, not enough tokens</td></tr>
</table>
<p class="note">Why a header and not a login: the header is the only way the system learns who is calling. Adding
Spring Security later would only change where that id comes from (a login session instead of a header); the role checks in
the services would stay the same. The area E notes in <code>docs/report/</code> explain this choice.</p>
"""

USER_GUIDE = f"""
<h1>Playtest Manager: user guide</h1>
<p class="sub">How each role logs in and what they can do &middot; Java Final Project<br>{TEAM}</p>

<h2>1. What the system does</h2>
<p>Game developers get their games playtested. A developer pays tokens for a playtest, and every feature they want
tested has its own price. Testers book a session, play the game and report bugs and feedback. A QA lead triages the
reports, and finance pays testers tokens for every confirmed bug. All money is simulated: 1 token is worth 0.10 EUR.
The system is a REST API. How to start it is in <code>group9_RunningInstructions.pdf</code>
(short version: <code>java -jar {JAR}</code>, then open <code>http://localhost:8080/swagger-ui.html</code>).</p>
{LOGIN}
<h2>3. Sample users</h2>
{USERS_TABLE}

<h2>4. What each role can do</h2>

<h3>Developer (Alex = 1, Sam = 2)</h3>
<table>
<tr><th>Task</th><th>Endpoint</th></tr>
<tr><td>Create a game, change your own game</td><td><code>POST /api/games</code>, <code>PUT /api/games/{{id}}</code></td></tr>
<tr><td>Add a build (version, platform)</td><td><code>POST /api/games/{{id}}/builds</code></td></tr>
<tr><td>Create a playtest for a build (starts as DRAFT)</td><td><code>POST /api/builds/{{id}}/playtests</code></td></tr>
<tr><td>Add features to test, see prices</td><td><code>POST /api/playtests/{{id}}/features</code>, <code>GET /api/feature-types</code></td></tr>
<tr><td>Choose the reward rule while DRAFT (SEVERITY_BOUNTY or FLAT)</td><td><code>PUT /api/playtests/{{id}}/reward-rule</code></td></tr>
<tr><td>Open the playtest (pays the features from your wallet), close it (unpaid tokens come back)</td><td><code>POST /api/playtests/{{id}}/open</code>, <code>/close</code></td></tr>
<tr><td>Add sessions (start, minutes, capacity, platform)</td><td><code>POST /api/playtests/{{id}}/sessions</code></td></tr>
<tr><td>Record attendance after the start, see attendance per tester</td><td><code>POST /api/bookings/{{id}}/attended</code>, <code>/no-show</code>, <code>GET /api/playtests/{{id}}/attendance</code></td></tr>
<tr><td>Read all reports, mark a VERIFIED bug of your own game FIXED</td><td><code>GET /api/playtests/{{id}}/reports</code>, <code>POST /api/reports/{{id}}/status</code></td></tr>
<tr><td>Buy tokens, see wallet and transactions</td><td><code>POST /api/wallet/purchases</code>, <code>GET /api/wallet</code>, <code>/wallet/transactions</code></td></tr>
</table>
<p><b>Cannot:</b> change another developer's game or playtest, triage reports, approve payouts.<br>
<b>Try:</b> as Alex, open the boss fight draft (playtest 2). It costs 800 tokens, and his wallet drops from 2000 to 1200.</p>

<h3>Tester (Tina = 3, Leo = 4, Mia = 8)</h3>
<table>
<tr><th>Task</th><th>Endpoint</th></tr>
<tr><td>See sessions, book a place, see your bookings, cancel before the start</td><td><code>GET /api/playtests/{{id}}/sessions</code>, <code>POST /api/sessions/{{id}}/bookings</code>, <code>GET /api/bookings</code>, <code>POST /api/bookings/{{id}}/cancel</code></td></tr>
<tr><td>Submit a bug report (feature, title, severity, steps, expected, actual)</td><td><code>POST /api/playtests/{{id}}/bug-reports</code></td></tr>
<tr><td>Submit feedback (fun and difficulty 1 to 5, comments)</td><td><code>POST /api/playtests/{{id}}/feedback-reports</code></td></tr>
<tr><td>See your own reports and the confirmed bugs of others</td><td><code>GET /api/playtests/{{id}}/reports</code>, <code>GET /api/builds/{{id}}/known-issues</code></td></tr>
<tr><td>See your tokens, cash them out for euros</td><td><code>GET /api/wallet</code>, <code>POST /api/wallet/cash-outs</code></td></tr>
</table>
<p><b>Cannot:</b> see other testers' unconfirmed reports, change a report's status, book an overlapping or full session,
or book a session for another platform.<br>
<b>Try:</b> Tina books session 2, which touches her 10:00 session and is allowed. Then Leo (Android) and Mia (session
now full) are both refused with 409.</p>

<h3>QA lead (Quinn = 5, Nadia = 9)</h3>
<table>
<tr><th>Task</th><th>Endpoint</th></tr>
<tr><td>Read every report</td><td><code>GET /api/playtests/{{id}}/reports</code>, <code>GET /api/reports/{{id}}</code></td></tr>
<tr><td>Move a report through the workflow (the answer lists the allowed next steps)</td><td><code>POST /api/reports/{{id}}/status</code></td></tr>
<tr><td>Mark a duplicate (the earliest report stays the original)</td><td><code>POST /api/bug-reports/{{id}}/duplicate</code></td></tr>
<tr><td>Correct the severity until the bug is verified</td><td><code>PUT /api/bug-reports/{{id}}/severity</code></td></tr>
<tr><td>Lock, release or check a report's lock</td><td><code>POST</code>, <code>DELETE</code>, <code>GET /api/reports/{{id}}/lock</code></td></tr>
<tr><td>Read the audit log</td><td><code>GET /api/audit-log</code></td></tr>
</table>
<pre>NEW -> IN_TRIAGE -> VERIFIED -> FIXED -> CLOSED
                 -> DUPLICATE | REJECTED        (final)
                 -> NEEDS_INFO -> IN_TRIAGE</pre>
<p>Any triage step takes a <b>record lock</b> on the report for 15 minutes. While Quinn holds it, Nadia's changes are
refused with 409, but she can still read the report.<br>
<b>Cannot:</b> create or approve payouts, change games or playtests.<br>
<b>Try:</b> as Quinn, move report 5 to IN_TRIAGE, then as Nadia change its severity. The answer is 409, "being triaged by Quinn Larsen".</p>

<h3>Finance (Fiona = 6)</h3>
<table>
<tr><th>Task</th><th>Endpoint</th></tr>
<tr><td>Create a payout for a VERIFIED (or FIXED, CLOSED) bug</td><td><code>POST /api/bug-reports/{{id}}/payout</code></td></tr>
<tr><td>Approve it, then pay it (PENDING -> APPROVED -> PAID)</td><td><code>POST /api/payouts/{{id}}/approve</code>, <code>/pay</code></td></tr>
<tr><td>See a playtest's payouts, and the tokens funded, paid, pending and left per feature</td><td><code>GET /api/playtests/{{id}}/payouts</code>, <code>/token-overview</code></td></tr>
<tr><td>Attendance per tester, audit log</td><td><code>GET /api/playtests/{{id}}/attendance</code>, <code>GET /api/audit-log</code></td></tr>
</table>
<p>A bug is paid at most once, from the pot of the feature it was found in, and never more than the pot has left.
Duplicates and rejected reports get nothing.<br>
<b>Cannot:</b> triage or edit reports, buy tokens.<br>
<b>Try:</b> approve and pay payout 3 (Leo's typo, 20 tokens). A payout for bug 3 is then refused with 409, because it is a duplicate.</p>

<h3>Admin (Adam = 7)</h3>
<table>
<tr><th>Task</th><th>Endpoint</th></tr>
<tr><td>See all user accounts</td><td><code>GET /api/users</code></td></tr>
<tr><td>Release any report's lock (for example a QA lead who went home)</td><td><code>DELETE /api/reports/{{id}}/lock</code></td></tr>
<tr><td>Read the audit log, also per record</td><td><code>GET /api/audit-log?recordType=REPORT&amp;recordId=5</code> (REPORT, PLAYTEST, PAYOUT)</td></tr>
</table>
<p><b>Cannot:</b> act as another user, triage, or approve payouts.<br>
Every role can see its own account with <code>GET /api/users/me</code>.</p>

<h2>5. Sample data to try</h2>
<ul>
<li><b>Lantern Keeper</b> (Alex, Windows): playtest 1 is OPEN with three features (1000 tokens). Session 1 is tomorrow
from 10:00 to 11:00 and Tina has booked it; session 2 runs from 11:00 to 12:00 and has one place. Playtest 2 is a
DRAFT boss fight that has not been paid for yet.</li>
<li><b>Orbit Rush</b> (Sam, Android): playtest 3 is OPEN. Bug reports 1, 2 and 4 are VERIFIED, 3 is a duplicate of 2,
5 is still NEW, and 6 is Leo's feedback. Bugs 1 and 2 are paid (Tina 200, Leo 80), and payout 3 (20) waits for
finance. Session 3 was yesterday (Leo attended); session 4 is in two days.</li>
</ul>
<p>Swagger UI lists every endpoint with its fields and example values.</p>
"""

RUNNING = f"""
<h1>Playtest Manager: running instructions</h1>
<p class="sub">Java Final Project &middot; {TEAM}</p>

<h2>1. What you need</h2>
<ul>
<li><b>Java 21</b> (for example Eclipse Temurin 21). Check with <code>java -version</code>.</li>
<li>Nothing else: there is no database to install, and you don't need Maven to run the JAR.</li>
</ul>

<h2>2. Start the application</h2>
<pre>java -jar {JAR}</pre>
<p>Run this in the folder that holds the JAR. Wait for the log line <code>Sample data loaded: 9 users, ...</code>
(about 5 seconds). Requests sent before it may answer "User 1 not found".</p>
<p>If port 8080 is taken, run <code>java -jar {JAR} --server.port=9090</code> and use 9090 in the addresses below.</p>

<h2>3. Where to open it</h2>
<table>
<tr><th>What</th><th>Address</th></tr>
<tr><td>Swagger UI (start here: every endpoint, each with Try it out)</td><td><code>http://localhost:8080/swagger-ui.html</code></td></tr>
<tr><td>REST API</td><td><code>http://localhost:8080/api/...</code> (port 8080; the root address itself has no page)</td></tr>
<tr><td>H2 database console</td><td><code>http://localhost:8080/h2-console</code>, JDBC URL <code>jdbc:h2:mem:playtestdb</code>, user <code>sa</code>, no password</td></tr>
</table>

<h2>4. Database setup</h2>
<p>None. The JAR uses the built-in H2 in-memory database. Tables are created and the sample data is loaded at every
start, and everything is reset when the application stops.</p>

<h2>5. A login for every role</h2>
<p>There is no password login. Send the user id in the <code>X-User-Id</code> header (in Swagger UI: <i>Try it out</i>,
then fill in the <code>X-User-Id</code> field). The user guide (<code>docs/UserGuide.pdf</code>) explains what each role
can do.</p>
{USERS_TABLE}

<h2>6. Sample data to try (curl)</h2>
<pre>curl localhost:8080/api/games
curl localhost:8080/api/users/me -H "X-User-Id: 1"
# Developer Alex opens the boss fight draft: 800 tokens leave his wallet
curl -X POST localhost:8080/api/playtests/2/open -H "X-User-Id: 1"
curl localhost:8080/api/wallet -H "X-User-Id: 1"
# Tester: a tester may not create a game (403)
curl -X POST localhost:8080/api/games -H "X-User-Id: 3" -H "Content-Type: application/json" -d '{{"title":"x"}}'
# Tester Tina books session 2; Leo plays on Android (409); Mia finds it full (409)
curl -X POST localhost:8080/api/sessions/2/bookings -H "X-User-Id: 3"
curl -X POST localhost:8080/api/sessions/2/bookings -H "X-User-Id: 4"
curl -X POST localhost:8080/api/sessions/2/bookings -H "X-User-Id: 8"
# QA lead Quinn starts triage on report 5 and takes the lock; Nadia is refused (409)
curl -X POST localhost:8080/api/reports/5/status -H "X-User-Id: 5" -H "Content-Type: application/json" -d '{{"status":"IN_TRIAGE"}}'
curl -X PUT localhost:8080/api/bug-reports/5/severity -H "X-User-Id: 9" -H "Content-Type: application/json" -d '{{"severity":"MAJOR"}}'
# Finance Fiona approves and pays payout 3
curl -X POST localhost:8080/api/payouts/3/approve -H "X-User-Id: 6"
curl -X POST localhost:8080/api/payouts/3/pay -H "X-User-Id: 6"
curl localhost:8080/api/playtests/3/token-overview
# Admin Adam: all users and the audit log of report 5
curl localhost:8080/api/users -H "X-User-Id: 7"
curl "localhost:8080/api/audit-log?recordType=REPORT&amp;recordId=5" -H "X-User-Id: 7"</pre>
<p class="note">On Windows PowerShell, use <code>curl.exe</code> instead of <code>curl</code>, or use Swagger UI.</p>

<h2>7. Build from source (optional)</h2>
<pre>./mvnw clean package        # Windows: mvnw.cmd clean package
                            # builds target/{JAR} and runs all tests
./mvnw test                 # tests only, coverage in target/site/jacoco/index.html
./mvnw spring-boot:run      # start without building the JAR</pre>
<p>Maven comes with the project through the wrapper (<code>mvnw</code>), so only Java 21 is needed.</p>
"""


def build(html, title, out):
    buf = io.BytesIO()
    writer = pymupdf.DocumentWriter(buf)
    story = pymupdf.Story(html=html, user_css=CSS)
    more = True
    while more:
        dev = writer.begin_page(A4)
        more, _ = story.place(A4 + (M, M, -M, -M))
        story.draw(dev)
        writer.end_page()
    writer.close()
    doc = pymupdf.open("pdf", buf.getvalue())
    doc.set_metadata({"title": title, "author": "Playtest Manager team"})
    doc.save(out, garbage=3, deflate=True)
    print(out, "pages:", doc.page_count)


build(USER_GUIDE, "Playtest Manager - User guide", f"{OUT_DIR}/UserGuide.pdf")
build(RUNNING, "Playtest Manager - Running instructions", f"{OUT_DIR}/group9_RunningInstructions.pdf")
