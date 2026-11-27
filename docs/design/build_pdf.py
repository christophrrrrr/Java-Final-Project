"""Rebuild docs/M1-Design.pdf.

Needs: pip install pymupdf, and Java for PlantUML (https://plantuml.com/download).
  java -jar plantuml.jar -tpng -Sdpi=220 -o out docs/design/*.puml
  python docs/design/build_pdf.py docs/design/out docs/M1-Design.pdf
"""
import sys
import pymupdf

IMG_DIR, OUT = sys.argv[1], sys.argv[2]
A4 = pymupdf.paper_rect("a4")
A4L = pymupdf.paper_rect("a4-l")
M = 50  # margin in points

CSS = """
* { font-family: sans-serif; }
body { font-size: 10pt; line-height: 1.35; }
h1 { font-size: 20pt; margin: 0 0 2pt 0; }
h2 { font-size: 13pt; margin: 14pt 0 5pt 0; }
p.sub { color: #555555; margin-top: 0; }
table { border-collapse: collapse; width: 100%; }
th, td { border: 0.5pt solid #9aa5b5; padding: 3pt 5pt; text-align: left; vertical-align: top; font-size: 9pt; }
th { background-color: #EEF4FB; }
code { font-family: monospace; font-size: 9pt; }
li { margin-bottom: 2pt; }
p.cap { color: #555555; font-size: 9pt; }
"""

PART1 = """
<h1>Playtest Manager</h1>
<p class="sub">M1 Design (updated 27 Nov: token flow) &middot; Java Final Project<br>Christoph Rintz, Kiril Petrovski, Will Kaspersen, Declan van Dam, Elshan Ragimov</p>

<h2>1. Requirements summary</h2>
<p>Game developers run playtests of their games. Testers book a time slot, play the game, and report bugs and
feedback. A QA lead checks the reports, and testers earn tokens for every confirmed bug. Developers pay for a playtest
with tokens, and each feature they want tested has its own price. All money is simulated.</p>
<table>
<tr><th>#</th><th>Requirement</th><th>Main rule</th></tr>
<tr><td>FR1</td><td>Developers manage games, builds (versions) and playtests</td><td>Only the owner can change their game; build versions are unique per game; a playtest goes DRAFT &rarr; OPEN &rarr; CLOSED</td></tr>
<tr><td>FR2</td><td>Developers schedule sessions; testers book and cancel them</td><td>No overlapping bookings, no full sessions, platform must match</td></tr>
<tr><td>FR3</td><td>Testers submit bug reports and feedback (different fields)</td><td>Testers only see their own reports and the confirmed "known issues"</td></tr>
<tr><td>FR4</td><td>QA leads triage reports</td><td>Fixed status workflow; the first reporter of a duplicate wins</td></tr>
<tr><td>FR5</td><td>Record lock while a report is triaged</td><td>One QA lead at a time, 15-minute timeout, others can still read</td></tr>
<tr><td>FR6</td><td>Token wallets and transactions: buy tokens, pay for a playtest's features, cash out</td><td>Each feature type has its own cost; every token movement is one transaction record; a wallet never goes below 0</td></tr>
<tr><td>FR7</td><td>Configurable reward rules and payouts</td><td>Only verified bugs pay; finance approves; paid from the pot of the feature the bug was in, never more than is left; leftovers go back to the developer on close</td></tr>
<tr><td>FR8</td><td>Audit log and mock notifications</td><td>Who changed a severity, budget, rule or approval, and when</td></tr>
</table>
<p><b>Non-functional:</b> Java 21, Spring Boot 3, Maven, H2 in-memory database (no setup). Tokens are whole
numbers (long), euro amounts are BigDecimal, statuses are enums. At least 25 unit tests (JUnit 5 + Mockito) and 70% line coverage on the service layer.
Errors go through one global handler and never show stack traces.</p>

<h2>2. Roles</h2>
<table>
<tr><th>Role</th><th>Can do</th><th>Cannot do</th></tr>
<tr><td>Developer</td><td>Manage own games, builds, playtests and sessions; buy tokens; mark bugs fixed</td><td>Touch other developers' games; triage</td></tr>
<tr><td>Tester</td><td>Book sessions, submit reports, confirm fixes, cash out tokens</td><td>See other testers' unconfirmed reports</td></tr>
<tr><td>QA Lead</td><td>Triage reports, set severity, mark duplicates</td><td>Approve payouts</td></tr>
<tr><td>Finance</td><td>Set reward rules, approve and pay rewards</td><td>Edit reports</td></tr>
<tr><td>Admin</td><td>Manage users, view audit log</td><td>Act as another user</td></tr>
</table>
"""

PART2 = """
<h2>5. Token flow</h2>
<p><img src="token-flow.png" width="495"></p>
<p class="cap">A developer buys tokens and opens a playtest, which moves the cost of all its features into the
playtest's pot. Finance pays rewards out of the pot of the feature the bug was found in. When the playtest closes,
what is left goes back to the developer. Testers can swap their tokens for (simulated) euros.</p>

<h2>6. Enums</h2>
<p><img src="enums.png" width="330"></p>

<h2>7. Design decisions</h2>
<ul>
<li><b>Inheritance:</b> Report is abstract, with BugReport and FeedbackReport as subclasses with their own fields.
A new report type can be added without changing the others.</li>
<li><b>Strategy pattern:</b> RewardRule is an interface with FlatPerSessionRule and SeverityBountyRule. Each playtest picks one.</li>
<li><b>Record lock:</b> a RecordLock row per report, created inside a @Transactional service method. The unique
report id stops two QA leads from both getting the lock. It expires after 15 minutes. Other users can still read
the report, because reading can't break the triage.</li>
<li><b>Access rules</b> are checked in the service layer, not only in the API, so they can be unit tested.</li>
<li><b>Token ledger:</b> tokens only move through TokenLedgerService. Each move changes the wallets and the feature
pot and saves one TokenTransaction in the same database transaction, so a balance always equals what came in minus
what went out. A test checks this against the database.</li>
<li><b>Feature pricing:</b> FeatureType is an enum with a token cost per type. The cost is copied onto the feature
when it is added, so a price change later does not change old playtests.</li>
<li><b>Concurrent changes:</b> Wallet has a @Version field (optimistic locking), so two payments at the same moment
cannot overwrite each other.</li>
<li><b>Errors:</b> every business error extends PlaytestException and is turned into a JSON error with the right
HTTP status in one place.</li>
</ul>

<h2>8. Work split</h2>
<table>
<tr><th>Area</th><th>Contents</th><th>Owner</th></tr>
<tr><td>A</td><td>Games, builds, playtests, sample data</td><td>Christoph Rintz</td></tr>
<tr><td>B</td><td>Sessions and bookings (conflict checks)</td><td>Kiril Petrovski</td></tr>
<tr><td>C</td><td>Reports and triage workflow (inheritance)</td><td>Will Kaspersen</td></tr>
<tr><td>D</td><td>Tokens, reward rules, payouts (Strategy)</td><td>Declan van Dam</td></tr>
<tr><td>E</td><td>Users, access rules, record lock, audit log</td><td>Elshan Ragimov</td></tr>
</table>
"""


def diagram_page(doc, rect, title, image, caption=None):
    page = doc.new_page(width=rect.width, height=rect.height)
    page.insert_text((M, M + 12), title, fontname="hebo", fontsize=13)
    bottom = rect.height - M - (20 if caption else 0)
    page.insert_image(pymupdf.Rect(M, M + 25, rect.width - M, bottom), filename=f"{IMG_DIR}/{image}", keep_proportion=True)
    if caption:
        page.insert_textbox(pymupdf.Rect(M, bottom + 5, rect.width - M, rect.height - M + 10), caption,
                            fontname="helv", fontsize=9, color=(0.33, 0.33, 0.33))


def story_pdf(html):
    """Lay out HTML on A4 pages and return the resulting PDF document."""
    import io
    buf = io.BytesIO()
    writer = pymupdf.DocumentWriter(buf)
    story = pymupdf.Story(html=html, user_css=CSS, archive=pymupdf.Archive(IMG_DIR))
    more = True
    while more:
        dev = writer.begin_page(A4)
        more, _ = story.place(A4 + (M, M, -M, -M))
        story.draw(dev)
        writer.end_page()
    writer.close()
    return pymupdf.open("pdf", buf.getvalue())


out = pymupdf.open()
out.insert_pdf(story_pdf(PART1))
diagram_page(out, A4, "3. Use-case diagram", "use-cases.png",
             "Triaging a report always locks it first (include). Marking a duplicate is a special case of triage (extend).")
diagram_page(out, A4L, "4. Class diagram", "class-diagram.png")
out.insert_pdf(story_pdf(PART2))
diagram_page(out, A4, "9. ER diagram", "er-diagram.png",
             "Reports use single-table inheritance: one report table with a report_type column. "
             "The reward rule is stored on the playtest as a type plus its amounts. "
             "In token_transaction, an empty from/to user means outside money or a playtest pot.")
out.set_metadata({"title": "Playtest Manager - M1 Design", "author": "Playtest Manager team"})
out.save(OUT, garbage=3, deflate=True)
print("pages:", out.page_count)
