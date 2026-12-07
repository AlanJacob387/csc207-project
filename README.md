# TEAM (Team Events and Athlete Management)

## Team Information

### Team Members

- Alan
- Aidan
- Andy
- Aarav
- Daniel

---

## Project Description

### Domain

**Sports team management / productivity.**

TEAM is a desktop application that brings everything a sports team needs into one shared space: schedules, announcements, attendance, performance stats, roster information, weather projection, and so on. TEAM replaces the need for scattered group chats, spreadsheets, and paper sign-ups with one organized place for the whole team.

- **Coaches** can plan and publish practices and games with dates, times, and locations, record attendance and player stats after each one, and send updates to the whole team.
- **Players** can view their upcoming commitments, RSVP so the coach knows who is attending, and track their own attendance and progress over the season.
- **Parents** can follow their child's schedule and submit absence notices ahead of time, so nothing is missed.
- **Admins** manage accounts, roles, team rosters and parent/player relationships within the same application.

---

## User Stories

| # | User story | Owner |
|---|-----------|-------|
| 1 | As a coach, I want to schedule practices and games so my team knows when and where to show up. | Alan |
| 2 | As a coach, I want to record attendance and stats after each event so I can track player development. | Aidan |
| 3 | As a player, I want to see upcoming events and RSVP so my coach knows if I'm coming. | Alan |
| 4 | As a player, I want to see my stats and attendance history so I can track my progress. | Aidan |
| 5 | As a parent, I want to be notified when events are added, changed or cancelled so I stay informed. | Daniel |
| 6 | As a parent, I want to see my child's schedule and report absences so the coach knows ahead of time. | Daniel |
| 7 | As an admin, I want to create teams and assign coaches and players so rosters stay organized. | Aarav |
| 8 | As an admin, I want to manage accounts and roles so each user only sees what's relevant to them. | Andy |

---

## Use Cases

Every use case is its own Clean Architecture slice (input boundary, interactor, controller, presenter, view model and view). The **Scope** column marks the minimum viable product (MVP) use cases; the rest are extended features built on top of the MVP. Every use case except UC-C6 is implemented. The sprint plan is in [Plan.md](Plan.md).

| UC | Use case | User story | Scope |
|----|----------|------------|--------|
| UC-A1 | `login` | As a user, I want to log in with my username and password so that I can reach the pages for my role. | **MVP** |
| UC-A2 | `signup` | As a new user, I want to create an account and choose my role so that I can start using the app. | **MVP** |
| UC-A3 | `logout` | As a user, I want to log out so that nobody else can use my session. | **MVP** |
| UC-A4 | `change_password` | As a user, I want to change my password so that I can keep my account secure. | Extended |
| UC-A5 | `create_user` | As an admin, I want to create an account with a chosen role so that people who cannot sign up for that role can still use the app. | Extended |
| UC-A6 | `change_user_role` | As an admin, I want to change an account's role so that each user only sees what is relevant to them. | Extended |
| UC-A7 | `deactivate_user` | As an admin, I want to deactivate or reactivate an account so that people who have left lose access without losing their history. | Extended |
| UC-B1 | `create_event` | As a coach, I want to schedule a practice or game with a date, time and location so that my team knows when and where to show up. | **MVP** |
| UC-B2 | `view_schedule` | As a coach, player or parent, I want to see events in a month and week calendar so that I know what is coming up. | **MVP** |
| UC-B3 | `view_event_details` | As a user, I want to open an event from the calendar so that I can see its details. | **MVP** |
| UC-B4 | `edit_event` | As a coach, I want to edit an event so that the team has the correct time and place. | Extended |
| UC-B5 | `browse_events` | As a user, I want to browse a list of events so that I can scan the schedule quickly. | **MVP** |
| UC-B6 | `cancel_event` | As a coach, I want to cancel an event so that the team knows it is not happening. | Extended |
| UC-B7 | `export_schedule` | As a user, I want to export the calendar as an `.ics` file so that I can add it to my own calendar app. | Extended |
| UC-C1 | `record_attendance` | As a coach, I want to record whether each player was present, absent or excused, with notes, so that I can track player development. | **MVP** |
| UC-C2 | `edit_attendance` | As a coach, I want to correct a saved attendance record so that the history stays accurate. | Extended |
| UC-C3 | `rsvp` | As a player, I want to RSVP yes or no to an upcoming event so that my coach knows whether I am coming. | **MVP** |
| UC-C4 | `view_attendance_history` | As a player, I want to see my attendance history so that I can track my commitment to the team. | Extended |
| UC-C5 | `view_stats` | As a player, I want to see my attendance totals and my coach's notes so that I can track my progress. | Extended |
| UC-C6 | `record_stats` | As a coach, I want to record structured sport statistics so that I can compare players' numbers. | N/A: free-text notes chosen for the MVP |
| UC-D1 | `create_team` | As an admin, I want to create a team so that players can be organized under it. | **MVP** |
| UC-D2 | `assign_coach` | As an admin, I want to assign an active coach to a team so that the coach can manage its schedule. | **MVP** |
| UC-D3 | `add_player`, `remove_player` | As an admin, I want to add or remove players on a team's roster so that rosters stay organized. | **MVP** |
| UC-D4 | `view_roster` | As an admin or coach, I want to view team rosters so that I know who is on each team. | **MVP** |
| UC-D5 | `link_parent_to_player` | As an admin, I want to link a parent account to a player account so that the parent can see their child's information. | Extended |
| UC-D6 | `view_child_schedule` | As a parent, I want to see my child's schedule so that I know when and where they need to be. | Extended |
| UC-E1 | `post_announcement` | As a coach, I want to post an announcement to my team so that everyone gets the same update. | **MVP** |
| UC-E2 | `view_announcements` | As a player, parent, coach or admin, I want to read my team's announcements so that I stay informed. | Extended |
| UC-E3 | `view_notifications` | As a player, coach or parent, I want to see when events are added, changed or cancelled so that I stay informed. | **MVP** |
| UC-E4 | `submit_absence_notice` | As a parent, I want to submit an absence notice for my child so that the coach knows ahead of time. | Extended |
| UC-E5 | `view_absence_notices` | As a coach, I want to read absence notices for my teams so that I can plan around missing players. | Extended |
| UC-F1 | `view_event_weather` | As a coach, I want to check the forecast for an event so that I can decide whether to go ahead. | Extended |
| UC-F2 | `flag_rain_risk` | As a coach, I want upcoming events with a high chance of rain flagged so that I can plan for bad weather. | Extended |
| UC-F3 | `view_address_weather` | As a coach, I want to check the forecast for an address and date so that I can choose a venue and time before scheduling. | Extended |

---

## Minimal Viable Product (MVP)

The MVP is the smallest set of use cases that shows the product working end to end: people can sign in, an admin sets up teams and rosters, a coach schedules events and takes attendance, players RSVP, and the team gets announcements and event notifications. Each team member leads at least one MVP use case: the interactor, its controller and presenter, the view that triggers it, and the screen update afterwards. The MVP and the extended features are all merged into `main`.

| Team Member | MVP Use Cases (led) | Extended use cases (beyond the MVP) |
|-------------|---------------------|-------------------------------------|
| Alan | UC-B1 `create_event`, UC-B2 `view_schedule`, UC-B3 `view_event_details`, UC-B5 `browse_events` | UC-B4 edit events, UC-B6 cancel events, UC-B7 `.ics` export |
| Aidan | UC-C1 `record_attendance`, UC-C3 `rsvp` | UC-C2 correct attendance, UC-C4 attendance history, UC-C5 player stats |
| Andy | UC-A1 `login`, UC-A2 `signup`, UC-A3 `logout` | UC-A4 change password, UC-A5 to UC-A7 Manage Users (create, re-role, deactivate and reactivate accounts) |
| Aarav | UC-D1 `create_team`, UC-D2 `assign_coach`, UC-D3 `add_player`/`remove_player`, UC-D4 `view_roster` | UC-D5 parent links, UC-D6 parent view of a child's schedule |
| Daniel | UC-E1 `post_announcement`, UC-E3 `view_notifications` | UC-E2 view announcements, UC-E4 and UC-E5 absence notices, UC-F1 to UC-F3 weather forecasts and rain flags |
---

## Entities

All entities are in `src/main/java/entity`.

| Entity | Instance variables | Main methods |
|--------|--------------------|--------------|
| `User` | `username`, `password`, `displayName`, `role`, `active` | `matches(typedPassword)`, `withNewPassword`, `withRole`, `withActive` |
| `Role` (enum) | `COACH`, `PLAYER`, `PARENT`, `ADMIN` | `isSelfAssignable()`, `selfAssignableNames()` |
| `Team` | `teamId`, `name`, `sport`, `coachUsername`, `playerUsernames` | `addPlayer`, `removePlayer`, setters for name, sport and coach |
| `Event` | `eventId`, `teamId`, `type` (`PRACTICE`/`GAME`), `dateTime`, `location`, `opponent`, `cancelled` | `cancel()`, setters for type, time, location and opponent |
| `AttendanceRecord` | `eventId`, `playerUsername`, `status` (`PRESENT`/`ABSENT`/`EXCUSED`), `statsNotes` | `setStatus`, `setStatsNotes` |
| `RsvpRecord` | `eventId`, `playerUsername`, `response` (`YES`/`NO`, legacy `MAYBE`) | getters (immutable) |
| `Announcement` | `announcementId`, `teamId`, `authorUsername`, `message`, `createdAt` | getters (immutable) |
| `EventNotification` | `notificationId`, `eventId`, `teamId`, `changeType` (`CREATED`/`CHANGED`/`CANCELLED`), `message`, `createdAt` | getters (immutable) |
| `ParentPlayerLink` | `parentUsername`, `playerUsername` | getters (immutable) |
| `AbsenceNotice` | `noticeId`, `parentUsername`, `playerUsername`, `eventId`, `reason`, `submittedAt` | getters (immutable) |

---

## API Usage

**API Name:** Open-Meteo (forecast) with Photon (address lookup)

**Documentation:** [Open-Meteo forecast API](https://open-meteo.com/en/docs), [Photon](https://photon.komoot.io/)

**How it is used in the program:** Photon turns a street address into coordinates and Open-Meteo returns the forecast for them. This powers event weather, the address and date lookup on the Weather page, and the rain-risk flags (precipitation probability of at least 60%) on the Calendar and Events pages. No API key is needed.

**Successfully called:** Yes. The live check runs with `./gradlew test -Pnetwork`.

**API Name:** Supabase (Postgres + REST)

**Documentation:** [Supabase REST API](https://supabase.com/docs/guides/api)

**How it is used in the program:** The shared hosted database. All app data is read and written through its REST API by `SupabaseAppDataAccessObject`. The schema is in `db/schema.sql` and setup is in [db/README.md](db/README.md). Only the publishable key is used.

**Successfully called:** Yes, verified on 2026-11-23.

---

## Design Diagrams

### UML Class Diagram

Entity classes in `src/main/java/entity`. Notation follows the course: `+` public, `-` private, underlined means static, and arrows mean "uses". Getters (`getX(): Type` for every field) are omitted from each box.

```mermaid
classDiagram
    class User {
        -username: String
        -password: String
        -displayName: String
        -role: Role
        -active: boolean
        +User(username: String, password: String, displayName: String, role: Role, active: boolean)
        +isActive(): boolean
        +matches(typedPassword: String): boolean
        +withNewPassword(newPassword: String): User
        +withRole(newRole: Role): User
        +withActive(newActive: boolean): User
    }
    class Role {
        <<enumeration>>
        COACH
        PLAYER
        PARENT
        ADMIN
        +isSelfAssignable(): boolean
        +selfAssignableNames(): List~String~$
    }
    class Team {
        -teamId: String
        -name: String
        -sport: String
        -coachUsername: String
        -playerUsernames: List~String~
        +Team(teamId: String, name: String, sport: String, coachUsername: String)
        +setName(name: String): void
        +setSport(sport: String): void
        +setCoachUsername(coachUsername: String): void
        +addPlayer(username: String): void
        +removePlayer(username: String): void
    }
    class Event {
        -eventId: String
        -teamId: String
        -type: EventType
        -dateTime: LocalDateTime
        -location: String
        -opponent: String
        -cancelled: boolean
        +Event(eventId: String, teamId: String, type: EventType, dateTime: LocalDateTime, location: String, opponent: String)
        +setType(type: EventType): void
        +setDateTime(dateTime: LocalDateTime): void
        +setLocation(location: String): void
        +setOpponent(opponent: String): void
        +isCancelled(): boolean
        +cancel(): void
    }
    class EventType {
        <<enumeration>>
        PRACTICE
        GAME
    }
    class AttendanceRecord {
        -eventId: String
        -playerUsername: String
        -status: Status
        -statsNotes: String
        +AttendanceRecord(eventId: String, playerUsername: String, status: Status)
        +setStatus(status: Status): void
        +setStatsNotes(statsNotes: String): void
    }
    class Status {
        <<enumeration>>
        PRESENT
        ABSENT
        EXCUSED
    }
    class RsvpRecord {
        -eventId: String
        -playerUsername: String
        -response: Response
        +RsvpRecord(eventId: String, playerUsername: String, response: Response)
    }
    class Response {
        <<enumeration>>
        YES
        NO
        MAYBE
    }
    class Announcement {
        -announcementId: String
        -teamId: String
        -authorUsername: String
        -message: String
        -createdAt: LocalDateTime
        +Announcement(announcementId: String, teamId: String, authorUsername: String, message: String, createdAt: LocalDateTime)
    }
    class EventNotification {
        -notificationId: String
        -eventId: String
        -teamId: String
        -changeType: String
        -message: String
        -createdAt: LocalDateTime
        +CREATED: String$
        +CHANGED: String$
        +CANCELLED: String$
        +EventNotification(notificationId: String, eventId: String, teamId: String, changeType: String, message: String, createdAt: LocalDateTime)
    }
    class ParentPlayerLink {
        -parentUsername: String
        -playerUsername: String
        +ParentPlayerLink(parentUsername: String, playerUsername: String)
    }
    class AbsenceNotice {
        -noticeId: String
        -parentUsername: String
        -playerUsername: String
        -eventId: String
        -reason: String
        -submittedAt: LocalDateTime
        +AbsenceNotice(noticeId: String, parentUsername: String, playerUsername: String, eventId: String, reason: String, submittedAt: LocalDateTime)
    }

    User --> Role
    Event --> EventType
    AttendanceRecord --> Status
    RsvpRecord --> Response
    Team --> User : coach and players
    Team --> Event : teamId
    AttendanceRecord --> Event : eventId
    AttendanceRecord --> User : player
    RsvpRecord --> Event : eventId
    RsvpRecord --> User : player
    Announcement --> Team : teamId
    Announcement --> User : author
    EventNotification --> Event : eventId
    EventNotification --> Team : teamId
    ParentPlayerLink --> User : parent and player
    AbsenceNotice --> Event : eventId
    AbsenceNotice --> User : parent and player
```

Clean Architecture layer diagrams with every dependency are in [Documentation.md](Documentation.md#layer-and-package-diagram-l1).

### Sequence Diagrams

Record attendance (UC-C1). Sequence diagrams for the other use cases are in [Documentation.md](Documentation.md#3-use-cases).

```mermaid
sequenceDiagram
    actor Coach
    participant View as RecordAttendanceView
    participant Controller as RecordAttendanceController
    participant UseCase as RecordAttendanceInteractor
    participant DAO as RecordAttendanceDataAccessInterface
    participant Presenter as RecordAttendancePresenter
    participant VM as RecordAttendanceViewModel

    Coach->>View: Choose event, statuses and notes
    View->>Controller: execute(eventId, statuses, notes)
    Controller->>UseCase: execute(inputData)
    UseCase->>DAO: get(actor), getEvent(), getTeam()
    DAO-->>UseCase: User, Event, Team

    alt Unauthorized, cancelled or not-yet-started event, or invalid roster
        UseCase->>Presenter: prepareFailView(message)
    else Valid submission
        UseCase->>DAO: getAttendanceFor(eventId)
        DAO-->>UseCase: Existing attendance records
        alt No changes
            UseCase->>Presenter: prepareSuccessView(0)
        else One existing record changed
            UseCase->>DAO: updateAttendanceRecord(record)
            DAO-->>UseCase: Success or exception
            UseCase->>Presenter: Result
        else Initial or multiple changes
            UseCase->>DAO: saveAttendanceRoster(eventId, records)
            DAO-->>UseCase: Success or exception
            UseCase->>Presenter: Result
        end
    end

    Presenter->>VM: setResult(...)
    VM-->>View: Property change
    View-->>Coach: Display result
```

---

## How to Run

Use JDK 21 and the checked-in Gradle wrapper (JDK 17 or newer works; `JAVA_HOME` must point at it). The project targets Java 17 bytecode. The first build downloads dependencies when they are absent from the local cache.

```bash
./gradlew build
./gradlew test              # unit tests (network tests are skipped, so this works offline)
./gradlew test -Pnetwork    # also runs the live Open-Meteo and database checks
./gradlew run
```

On Windows, use `gradlew.bat`. With cached dependencies, `./gradlew --offline build` verifies the application without dependency downloads.

To use the shared database, open **Database settings** on the sign-in page and paste the project URL and publishable key (see [db/README.md](db/README.md)). Without it the app keeps its data in `data/app-data.json`, which is git-ignored.

---

## Notes

Further documentation: [Plan.md](Plan.md) (ownership and sprints) and [Documentation.md](Documentation.md) (architecture, storage and the five-minute demo).

### Demo data

**Put only demo data in the shared database. Do not enter real people's names or details, or a password used anywhere else.** The application enforces roles, but the hosted project policies do not independently authenticate each app user. A holder of the project URL and publishable key can bypass application checks. This is not a production security model; see [db/README.md](db/README.md). Keep runtime files out of commits.

**Local demo.** A genuinely empty local store receives the demo dataset on startup, and existing stores keep their data. To create a separate local demo, choose a destination that does not already exist and use the same path to run it:

```bash
./gradlew seedDemo -PdemoData=data/demo-data.json
./gradlew run -PappData=data/demo-data.json
```

`seedDemo` refuses an existing destination. The dataset contains `admin1`, `coach1`–`coach2`, `player1`–`player8` and `parent1`–`parent4`, all with password `pw`, plus three teams, 42 events over the next 14 days, eight parent/player links, announcements, notification history and an absence notice. `pw` is shorter than the password rule allows, so these accounts are stored and checked as given. The five-minute presentation script is in [Documentation.md](Documentation.md#10-five-minute-demo).

**Presentation dataset (local, isolated).** For screenshots and a network-independent fallback:

```bash
bash ./gradlew seedPresentation -PpresentationData=data/presentation-demo.json
bash ./gradlew runPresentation -PpresentationData=data/presentation-demo.json
```

This always uses local storage, ignores saved Supabase settings and refuses to overwrite an existing seed file. It holds the original 42 upcoming events plus three started Hawks practices, nine attendance records, coach notes and two saved RSVPs (with an unanswered player). The logins are `admin1`, `coach1`, `player1` and `parent1`, password `pw`. To reset, use a new filename.

**Hosted demo.** Run `db/demo-data.sql` (guide: [db/demo-data.md](db/demo-data.md)) in the Supabase SQL Editor to load the hosted demo dataset. All of its accounts (`admin1`, `coach1`, `player1`, `parent1` and the rest) use the password `pw`. The script resets the demo accounts, teams and events, so only the database owner should run it, after coordinating with the team. Until it has run, a first start against an empty shared database only inserts `coach1`, `player1`, `parent1`, `admin1` and a team, which still use the longer built-in password `teampass`.

### Final verification and code quality

The project uses non-author pull request reviews, JUnit regression and integration tests, shared local/hosted persistence contracts and manual verification. [PR #11](https://github.com/AlanJacob387/csc207-project/pull/11) is a representative example: review feedback led to cancellation/timing checks, shared event eligibility, improved RSVP presentation and regression tests before merge.

```bash
bash ./gradlew clean build jacocoTestReport
python3 scripts/architecture_audit.py
python3 scripts/quality_summary.py
```

Checkstyle runs on main and test sources during `build` using the committed profile in `config/checkstyle/checkstyle.xml`. Findings are visible in `build/reports/checkstyle/`; this is a report-only baseline, not a claim of zero warnings. JaCoCo reports line and branch coverage in `build/reports/jacoco/test/html/`. The test suite excludes network-tagged tests unless `-Pnetwork` is requested. The GitHub Actions workflow runs the same build and retains reports. Final measured evidence is in [docs/quality-evidence.md](docs/quality-evidence.md) after the verification snapshot is generated.

### Screenshots

Current TEAM interface using fictional demonstration data.

#### Sign in

![Sign in](docs/images/login.png)

#### Create an account

![Create an account](docs/images/signup.png)

#### Database connection

![Database connection](docs/images/database.png)

#### Calendar

![Calendar](docs/images/calendar.png)

#### Events

![Events](docs/images/events.png)

#### New Event

![New Event](docs/images/new-event.png)

#### Event details and weather

![Event details and weather](docs/images/weather.png)

#### Attendance

![Attendance](docs/images/attendance.png)

#### Player RSVP

![Player RSVP](docs/images/rsvp-player.png)

#### Coach RSVP

![Coach RSVP](docs/images/rsvp-coach.png)

#### My Stats

![My Stats](docs/images/my-stats.png)

#### Roster

![Roster](docs/images/roster.png)

#### Manage Users

![Manage Users](docs/images/admin.png)

#### Parent links

![Parent links](docs/images/parent-links.png)

#### Account

![Account](docs/images/account.png)

#### Announcements

![Announcements](docs/images/announcements.png)

#### Notifications

![Notifications](docs/images/notifications.png)

#### Parent absence notices

![Parent absence notices](docs/images/absence-notices.png)

#### Weather address lookup

![Weather address lookup](docs/images/weather-lookup.png)
