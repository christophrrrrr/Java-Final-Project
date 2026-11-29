"""Rebuild docs/Proposal.pdf (the formal proposal, following the six points in the project guide).

Needs: pip install pymupdf
  python docs/design/build_proposal.py docs/Proposal.pdf
"""
import io
import sys

import pymupdf

OUT = sys.argv[1]
A4 = pymupdf.paper_rect("a4")
M = 42  # margin in points

CSS = """
* { font-family: sans-serif; }
body { font-size: 8.6pt; line-height: 1.28; }
h1 { font-size: 16pt; margin: 0 0 1pt 0; }
h2 { font-size: 10.5pt; margin: 7pt 0 2pt 0; }
p { margin: 0 0 3pt 0; }
p.sub { color: #555555; margin: 0 0 4pt 0; }
table { border-collapse: collapse; width: 100%; }
th, td { border: 0.5pt solid #9aa5b5; padding: 1.5pt 4pt; text-align: left; vertical-align: top; font-size: 8.2pt; }
th { background-color: #EEF4FB; }
ul { margin: 0; }
li { margin-bottom: 1pt; }
"""

HTML = """
<h1>Playtest Manager</h1>
<p class="sub">Project proposal &middot; Java Final Project (CP2) &middot; Christoph Rintz, Kiril Petrovski, Will Kaspersen,
Declan van Dam, Elshan Ragimov &middot; Java 21, Spring Boot 3, Maven, H2, JUnit 5 + Mockito</p>

<h2>1. Title and problem</h2>
<p>Small game studios need outside players to test their games before release, but today this runs through spreadsheets
and chat messages: nobody knows who tests what and when, the same bug gets reported five times, and paying testers
fairly is guesswork. <b>Playtest Manager</b> is a backend system where developers run playtests, testers book sessions and
report bugs, a QA lead confirms them, and testers earn <b>tokens</b> for every confirmed bug. Developers pay for a playtest
in tokens, and each game feature they want tested has its own price. All money is simulated (1 token = 0.10 EUR).</p>

<h2>2. Users and roles</h2>
<table>
<tr><th>Role</th><th>Can</th><th>Cannot</th></tr>
<tr><td>Developer</td><td>Manage own games, builds, playtests and sessions; buy tokens; pick features to test; mark bugs fixed</td><td>Change other developers' games; triage reports</td></tr>
<tr><td>Tester</td><td>Book sessions, submit bug reports and feedback, confirm fixes, cash out tokens</td><td>See other testers' unconfirmed reports</td></tr>
<tr><td>QA Lead</td><td>Triage reports (lock, set severity, verify, mark duplicate)</td><td>Pay rewards</td></tr>
<tr><td>Finance</td><td>Set reward rules, approve and pay rewards, see the token flow</td><td>Edit reports</td></tr>
<tr><td>Admin</td><td>Manage user accounts, read the audit log</td><td>Act as another user</td></tr>
</table>

<h2>3. Main entities and how they relate</h2>
<ul>
<li><b>User</b> (one Role) owns <b>Game</b>s and has one <b>Wallet</b>. A Game has many <b>Build</b>s (versions); a Build has many <b>Playtest</b>s.</li>
<li>A Playtest has one or more <b>TestFeature</b>s (what to test, priced by its FeatureType), many <b>PlaytestSession</b>s
(each with many <b>Booking</b>s by testers) and many <b>Report</b>s.</li>
<li><b>Report</b> is abstract, with <b>BugReport</b> and <b>FeedbackReport</b> as subclasses. A BugReport belongs to one TestFeature
and can point to the bug it duplicates.</li>
<li>A <b>Payout</b> is a tester's reward for a bug, paid from that bug's TestFeature. Every token movement is a
<b>TokenTransaction</b> (from user, to user, playtest, feature). <b>RewardRule</b> (interface) decides the reward amount.</li>
<li><b>RecordLock</b> marks a report that a QA lead is triaging; <b>AuditEntry</b> records who changed what.</li>
</ul>

<h2>4. Core features</h2>
<table>
<tr><td>FR1</td><td>Developers manage games, builds and playtests (DRAFT &rarr; OPEN &rarr; CLOSED)</td>
<td>FR5</td><td>Report lock during triage (one QA lead at a time, read-only for others)</td></tr>
<tr><td>FR2</td><td>Developers schedule sessions; testers book and cancel them</td>
<td>FR6</td><td>Token wallets and transactions: buy, fund playtests, cash out, full history</td></tr>
<tr><td>FR3</td><td>Testers submit bug reports and feedback</td>
<td>FR7</td><td>Reward rules and payouts, approved by finance</td></tr>
<tr><td>FR4</td><td>QA leads triage reports with a fixed status workflow</td>
<td>FR8</td><td>Audit log and mock notifications</td></tr>
</table>

<h2>5. The hard parts</h2>
<ul>
<li><b>Token flow with per-feature costs.</b> Testing a menu costs 200 tokens, a level 500, a boss fight 800, online
multiplayer 1500. Opening a playtest takes the sum from the developer's wallet into one pot per feature. Rewards come out
of the pot of the feature the bug was found in and can never exceed what is left. On close, the rest goes back.
Every movement is one transaction record, saved together with the balance change, so balances always add up.
<i>Example:</i> Alex buys 3000 tokens (300 EUR) and opens a playtest with a level, the tutorial and the menus (1000 tokens).
Tina finds a crash in the level and is paid 200. When the playtest closes, 800 tokens return to Alex.</li>
<li><b>Booking conflicts:</b> no double-booking, no full sessions, the tester's platform must match the build.</li>
<li><b>Triage lock:</b> like the locked patient record: one QA lead per report, 15-minute timeout, others can still read it.</li>
<li><b>Duplicates and visibility:</b> only the first reporter of a bug is paid; testers only see confirmed bugs from others.</li>
</ul>

<h2>6. Team and who leads which part</h2>
<table>
<tr><th>Area</th><th>Contents</th><th>Lead</th></tr>
<tr><td>A</td><td>Games, builds, playtests, test features, sample data</td><td>Christoph Rintz</td></tr>
<tr><td>B</td><td>Sessions and bookings (conflict checks)</td><td>Kiril Petrovski</td></tr>
<tr><td>C</td><td>Reports and triage workflow (inheritance)</td><td>Will Kaspersen</td></tr>
<tr><td>D</td><td>Tokens, reward rules, payouts (Strategy pattern)</td><td>Declan van Dam</td></tr>
<tr><td>E</td><td>Users, access rules, record lock, audit log</td><td>Elshan Ragimov</td></tr>
</table>
"""

buf = io.BytesIO()
writer = pymupdf.DocumentWriter(buf)
story = pymupdf.Story(html=HTML, user_css=CSS)
more = True
while more:
    dev = writer.begin_page(A4)
    more, _ = story.place(A4 + (M, M, -M, -M))
    story.draw(dev)
    writer.end_page()
writer.close()

doc = pymupdf.open("pdf", buf.getvalue())
doc.set_metadata({"title": "Playtest Manager - Project proposal", "author": "Playtest Manager team"})
doc.save(OUT, garbage=3, deflate=True)
print("pages:", doc.page_count)
