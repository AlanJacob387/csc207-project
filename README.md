# TEAM (Team Events and Athlete Management)

## Summary

TEAM is a desktop application that brings everything a sports team needs into one shared space: schedules, announcements, attendance, performance stats, roster information, weather projection, and so on. TEAM replaces the need for scattered group chats, spreadsheets, and paper sign-ups with one organized place for the whole team.
 
- **Coaches** can plan and publish practices and games with dates, times, and locations, record attendance and player stats after each one, and send updates to the whole team. 
- **Players** can view their upcoming commitments, RSVP so the coach knows who is attending, and track their own attendance and progress over the season. 
- **Parents** can follow their child's schedule and submit absence notices ahead of time, so nothing is missed. 
- **Admins** manage accounts, roles, team rosters and parent/player relationships within the same application.
See [Specification.md](Specification.md) for the final nontechnical MVP and [Proposal.md](Proposal.md) for the historical development proposal.

## User stories

| # | User story | Owner |
|---|-----------|-------|
| 1 | As a coach, I want to schedule practices and games so my team knows when and where to show up. | Alan (L1) |
| 2 | As a coach, I want to record attendance and stats after each event so I can track player development. | Aidan (L2) |
| 3 | As a player, I want to see upcoming events and RSVP so my coach knows if I'm coming. | Alan + Aidan (L1/L2) |
| 4 | As a player, I want to see my stats and attendance history so I can track my progress. | Aidan (L2) |
| 5 | As a parent, I want to be notified when events are added, changed or cancelled so I stay informed. | Daniel (L5) |
| 6 | As a parent, I want to see my child's schedule and report absences so the coach knows ahead of time. | Aarav + Daniel (L4/L5) |
| 7 | As an admin, I want to create teams and assign coaches and players so rosters stay organized. | Aarav (L4) |
| 8 | As an admin, I want to manage accounts and roles so each user only sees what's relevant to them. | Andy (L3) |


The individual use cases behind each story are catalogued in `Plan.md`.

## APIs

### Weather forecasts and address lookup

Coaches can open **Weather**, enter a street address such as `55 Harbord Street, Toronto, ON`, enter a date from today through the following 15 days, and choose **Check forecast**. The lookup needs no scheduled event. In event details, **Check weather** uses the saved venue address by default. If an older event has a venue name or city, enter its street address for that lookup or save the address through **Edit** to use it for future checks.

**Check rain risk** uses the addresses of upcoming events and adds flags to Calendar and Events when the forecast precipitation probability is at least 60%. An unresolved address or a missing forecast produces an unavailable result. Requests run in background workers after these explicit actions.

The gateway reuses forecasts for 15 minutes and can show clearly labelled stale data up to 24 hours old after a request fails. The cache lasts for the current application process. Opening an event only loads its metadata until **Check weather** is pressed.

Photon resolves the street address using OpenStreetMap data. Open-Meteo receives the resolved coordinates and returns the forecast. The educational app uses public endpoints with no API key. The normal test suite uses local fixtures for provider responses and excludes network-tagged tests. [Photon API and usage terms](https://photon.komoot.io/), [OpenStreetMap attribution](https://www.openstreetmap.org/copyright), [Open-Meteo forecast documentation](https://open-meteo.com/en/docs), [Open-Meteo terms and attribution](https://open-meteo.com/en/terms).

### Supabase (Postgres + REST) — the shared database (in use)
- **Documentation:** https://supabase.com/docs/guides/api
- **How it is used:** accounts, teams, events, attendance and announcements live in a Supabase Postgres database and are read and written through its REST API (PostgREST): reads filter on keys, ordinary writes use upserts or strict inserts, and event changes plus notifications are saved in one transaction through `save_event_with_notification`. Code: `data_access/SupabaseAppDataAccessObject`; schema in `db/schema.sql`; setup in `db/README.md`. The connection comes from the in-app **Database settings** page (stored in `%USERPROFILE%\.team\database.properties`) or from `TEAM_DB_URL` / `TEAM_DB_KEY`; the names from before the rename to TEAM (`TEAMSPORTS_DB_URL` / `TEAMSPORTS_DB_KEY` and the `.team-sports` folder) still work. Only the **publishable** key is used - a secret key bypasses row level security and the app refuses one.
- **Called successfully?** **Yes.** First verified against the project on 2026-11-23: all five tables answered `200 []`, and `/rest/v1/` answered `401 Secret API key required`, which is the healthy answer for that route and proves PostgREST is reachable. Live check: `gradlew test -Pnetwork`.


### Where data lives
- **Shared:** accounts, teams, events, attendance, RSVP responses, announcements, event-change notifications, parent links and absence notices live in the Supabase database above, so every device that connects with the same project sees the same data.
- **Local fallback:** with no database configured the app uses `data/app-data.json` (git-ignored), which is also what the unit tests use. Each machine has its own copy. The sign-in page always shows which store is active.
- **Connection settings are per user and per machine**, outside the repository: `%USERPROFILE%\.team\database.properties` on Windows, `~/.team/database.properties` on macOS and Linux. A file saved in the old `.team-sports` folder is still read until a new one is saved.
- **If a store is not usable the app says so.** A database that cannot be reached leaves the app on the sign-in page with the reason instead of switching to the local file, and a `data/app-data.json` that cannot be loaded is kept beside the new file as `app-data.json.corrupt-<timestamp>` while the app starts empty.
- **Normal account passwords are stored as PBKDF2 hashes.** The deliberately weak demo accounts are an exception; use only fictitious data and keep runtime files out of commits.

### Demo data only
**Put only demo data in the shared database. Do not enter real people's names or details, or a password used anywhere else.** The application enforces roles, but the hosted project policies do not independently authenticate each app user. A holder of the project URL and publishable key can bypass application checks. This is not a production security model; see [db/README.md](db/README.md).

## Current features and ownership

The five feature lanes are integrated into `main`. The table describes the delivered application.

| Feature | Owner | Current behavior |
|---|---|---|
| Accounts | Andy (L3) | Signup, login, logout, password changes, and the administrator's **Manage Users** page: create, re-role, deactivate and reactivate accounts |
| Scheduling | Alan (L1) | Stored calendar and event list, event details, coach edits/cancellations, and `.ics` export |
| Announcements | Daniel (L5) | Coaches post to assigned teams. Players, coaches, admins, and linked parents read authorized team posts |
| Event notifications | Daniel (L5) | Created, changed and cancelled event notifications are saved atomically with the event and filtered to authorized teams |
| Parent absence notices | Daniel (L5) | Linked parents submit or update a reason for an upcoming event. Coaches read notices for their teams |
| Parent links | Aarav's L4 dependency, implemented here for the requested parent features | Admins link and unlink existing parent/player accounts. Links also authorize parent calendar, announcement, and notification reads |
| Weather | Daniel (L5) | Address and date forecasts for coaches, event forecasts, and upcoming-event rain flags |
| Attendance, RSVP, history, stats | Aidan (L2) | Merged in PR #11; coaches record/correct attendance and notes, players RSVP and review their history and statistics |
| Roster management | Aarav (L4) | Admins create teams, assign active coaches, and add or remove active players on the **Roster** page. Coaches see the teams they coach |

## Historical delivery checks — November 23, 2026

On `daniel/l5-completion`, before it was combined with the hosted store and Manage Users, `./gradlew --offline build installDist` passed all 297 offline tests and built the runnable distribution, and `./gradlew --offline test -Pnetwork` passed all 298 tests including the live weather check. The actual `Main.configure` application path was exercised through the forms, and the screenshots below were captured from Swing pages with a live event forecast. That branch was subsequently integrated and reviewed.

After combining it with the hosted store and Manage Users, `./gradlew --offline build` passes 528 tests in 65 classes. The installed application is in `build/install/team-platform`, and the ZIP distribution is `build/distributions/team-platform-0.1.0.zip`. These are local build outputs. Detailed evidence and independent branch findings are in `Documentation.md`.

## Final verification and code quality

The project uses non-author pull request reviews, JUnit regression and integration tests, shared local/hosted persistence contracts and manual verification. [PR #11](https://github.com/AlanJacob387/csc207-project/pull/11) is a representative example: review feedback led to cancellation/timing checks, shared event eligibility, improved RSVP presentation and regression tests before merge.

```bash
bash ./gradlew clean build jacocoTestReport
python3 scripts/architecture_audit.py
python3 scripts/quality_summary.py
```

Checkstyle runs on main and test sources during `build` using the committed profile in `config/checkstyle/checkstyle.xml`. Findings are visible in `build/reports/checkstyle/`; this is a report-only baseline, not a claim of zero warnings. JaCoCo reports line and branch coverage in `build/reports/jacoco/test/html/`. The test suite excludes network-tagged tests unless `-Pnetwork` is requested. The GitHub Actions workflow runs the same build and retains reports. Final measured evidence is in [docs/quality-evidence.md](docs/quality-evidence.md) after the verification snapshot is generated.

## How to run

Use JDK 21 and the checked-in Gradle wrapper (JDK 17 or newer works; `JAVA_HOME` must point at it). The project targets Java 17 bytecode. The first build downloads dependencies when they are absent from the local cache.

```bash
./gradlew build
./gradlew test              # unit tests (network tests are skipped, so this works offline)
./gradlew test -Pnetwork    # also runs the live Open-Meteo and database checks
./gradlew run
```

On Windows, use `gradlew.bat`. With cached dependencies, `./gradlew --offline build` verifies the application without dependency downloads.

Each role sees only the pages it may use, an administrator creates, re-roles, deactivates and reactivates accounts on **Manage Users**, and **Create an Account** makes a new one - a username of 3 to 40 characters and a password of 8 to 128, the same rule on every page that writes a credential.

To use the shared database, open **Database settings** on the sign-in page and paste the project URL and publishable key (see `db/README.md`) - nothing is needed in a terminal. Without it the app keeps its data in `data/app-data.json`, which is git-ignored.

A genuinely empty local store receives the presentation dataset on startup, and existing stores keep their data. A shared database is only given the four demo accounts `coach1` (coach), `player1` (player), `parent1` (parent) and `admin1` (admin), password `teampass`, stored hashed, plus a team, because it is shared with other people. They are created only while the store has no account of its own, so a demo account an administrator deleted stays deleted. To create a separate local demo, choose a destination that does not already exist and use the same path to run it.

```bash
./gradlew seedDemo -PdemoData=data/demo-data.json
./gradlew run -PappData=data/demo-data.json
```

`seedDemo` refuses an existing destination. The dataset contains `admin1`, `coach1`–`coach2`, `player1`–`player8`, and `parent1`–`parent4`, all with password `pw`. That is shorter than the password rule allows, so these accounts are stored and checked as given and sign-in does not re-hash them; keep the file local. It includes three teams, 42 events over the next 14 days, eight parent/player links, announcements, notification history, and an absence notice. Keep the demo file local. The five-minute presentation script and verification instructions are in [Documentation.md](Documentation.md#10-five-minute-demo).

### Final presentation dataset (local, isolated)

The original `seedDemo` command is unchanged. For screenshots, the demo and a network-independent fallback, use the separate presentation store:

```bash
bash ./gradlew seedPresentation -PpresentationData=data/presentation-demo.json
bash ./gradlew runPresentation -PpresentationData=data/presentation-demo.json
```

This explicitly uses local storage regardless of saved Supabase settings and refuses to overwrite an existing seed file. It contains the original 42 upcoming events plus three started Hawks practices, nine attendance records, coach notes and two saved RSVPs (with an unanswered player). The demo logins are `admin1`, `coach1`, `player1` and `parent1`, password `pw`. To reset, use a new filename. Do not commit runtime files. For the richer hosted dataset, see [db/demo-data.md](db/demo-data.md); only the database owner should run its reset script after coordinating with the team.

## Screenshots

Current TEAM interface using fictional demonstration data.

### Sign in

![Sign in](docs/images/login.png)

### Create an account

![Create an account](docs/images/signup.png)

### Database connection

![Database connection](docs/images/database.png)

### Calendar

![Calendar](docs/images/calendar.png)

### Events

![Events](docs/images/events.png)

### New Event

![New Event](docs/images/new-event.png)

### Event details and weather

![Event details and weather](docs/images/weather.png)

### Attendance

![Attendance](docs/images/attendance.png)

### Player RSVP

![Player RSVP](docs/images/rsvp-player.png)

### Coach RSVP

![Coach RSVP](docs/images/rsvp-coach.png)

### My Stats

![My Stats](docs/images/my-stats.png)

### Roster

![Roster](docs/images/roster.png)

### Manage Users

![Manage Users](docs/images/admin.png)

### Parent links

![Parent links](docs/images/parent-links.png)

### Account

![Account](docs/images/account.png)

### Announcements

![Announcements](docs/images/announcements.png)

### Notifications

![Notifications](docs/images/notifications.png)

### Parent absence notices

![Parent absence notices](docs/images/absence-notices.png)

### Weather address lookup

![Weather address lookup](docs/images/weather-lookup.png)

