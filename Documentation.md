# Documentation

How the project is built. Diagrams marked **owed** are the deliverables named in `Plan.md` (task 1.7). The existing L1 diagrams and wiring notes describe the PR #10 baseline. Section 8 records the L5 additions on `daniel/l5-completion` as of November 23, 2026.

## 1. What the app is

Team Sports is a desktop application (Java 17 + Swing) that keeps a sports team schedule, attendance, stats and team information in one place. Four roles share one interface, and each role sees only the pages it may use.

## 2. Architecture

Clean Architecture, one package per layer:

| Layer | Package | Holds | Depends on |
|---|---|---|---|
| Entity | `entity` | `User`, `Role`, `Team`, `Event`, `AttendanceRecord`, `Announcement`, `UserFactory`, `PasswordHasher` | nothing |
| Use case | `use_case/<name>` | input/output boundaries and data, the interactor, and the slice data-access interface | entity |
| Interface adapter | `interface_adapter/<name>` | controller, presenter, view model | use_case, entity |
| Interface adapter (shared) | `interface_adapter` | `ViewManagerModel` (which page is showing), `Session` (who is signed in) | the `CurrentUserInterface` port |
| Data access | `data_access` | `AppDataStore` (the interface the wiring holds), `SupabaseAppDataAccessObject` (hosted Postgres), `FileAppDataAccessObject` (offline fallback), `DatabaseConfig` (where the connection comes from), `EntityJsonMapper`, `InMemoryUserDataAccessObject`, `OpenMeteoWeatherGateway` | entity, use-case interfaces |
| View | `view` | `LoginView`, `SignupView`, `DatabaseSettingsView`, `ChangePasswordView`, `AppShell`, `CalendarView`, `CreateEventView`, `AnnouncementsView`, `ViewManager`, `BackgroundImage` | interface_adapter |
| App | `app` | `AppBuilder` (builds the engine), `Main` (states what the app has) | everything |
| Database | `db` | `schema.sql` (tables, constraints, row level security), `README.md` (setup), `probe.ps1` (connection check) | nothing |

- **Layer and package diagram** - L1 (task 1.7), below
- **Entity model diagram and CRC cards** - owed by L4
- **Class diagram for attendance/stats** - L2, included below

### Layer and package diagram (L1)

With every real dependency drawn in, one diagram was too crowded to read, so it is split in two:

1. **Layers and the dependency rule.** Package level. Shows every dependency that crosses a layer boundary.
2. **Dependencies inside the outer layers.** Class level. Shows which views and adapters reach sideways to the shared `Session` and `ViewManagerModel`, the two presenters that reach into the login slice's view model, and where the announcements page couples to use case output data.

#### 1. Layers and the dependency rule

Solid arrows mean "uses" (imports) and dotted arrows mean "implements". Both are dependencies. Every arrow points inward. Arrows that skip a layer, or that reach use case output data from outside the presenter, are labelled. The two that couple the announcements page to `ViewAnnouncementsOutputData` are marked FLAGGED.

```mermaid
graph TD
    subgraph INFRA["Infrastructure (frameworks and drivers)"]
        APP["app/<br/>AppBuilder, Main"]
        VIEW["view/<br/>Swing pages and dialogs"]
        DA["data_access/<br/>FileAppDataAccessObject, InMemoryUserDataAccessObject,<br/>FileScheduleWriter, EntityJsonMapper, OpenMeteoWeatherGateway"]
    end

    subgraph IA["Interface adapter"]
        CTRL["interface_adapter/{name}/<br/>Controller"]
        PRES["interface_adapter/{name}/<br/>Presenter, ViewModel"]
        SHARED["interface_adapter/<br/>Session, ViewManagerModel"]
    end

    subgraph UC["Use case"]
        INB["use_case/{name}/<br/>InputBoundary, InputData"]
        INT["use_case/{name}/<br/>Interactor"]
        OUTB["use_case/{name}/<br/>OutputBoundary, OutputData"]
        DAI["use_case/{name}/<br/>DataAccessInterface<br/>(export also: ScheduleFileWriter, ScheduleWriteException)"]
        CU["use_case/current_user/<br/>CurrentUserInterface"]
        ICS["use_case/export_schedule/<br/>IcsCalendarFormatter"]
    end

    subgraph ENT["Entity"]
        E["entity/<br/>User, Role, Team, Event,<br/>AttendanceRecord, Announcement, UserFactory"]
    end

    APP --> VIEW
    APP --> CTRL
    APP --> PRES
    APP --> SHARED
    APP --> DA
    APP --> INT
    APP -- "Role, Team, User, UserFactory (demo seed)" --> E

    VIEW --> CTRL
    VIEW --> PRES
    VIEW -- "ViewManager, ChangePasswordView, AnnouncementsView" --> SHARED
    VIEW -- "Role: AppShell, SignupView, AnnouncementsView" --> E
    VIEW -- "FLAGGED: AnnouncementsView reads ViewAnnouncementsOutputData, skips adapters" --> OUTB

    CTRL --> INB
    PRES -- "presenters read OutputData" --> OUTB
    PRES -- "FLAGGED: ViewAnnouncementsViewModel holds ViewAnnouncementsOutputData types" --> OUTB
    SHARED -- "Session uses Role, User" --> E

    INT --> OUTB
    INT --> DAI
    INT --> CU
    INT --> E
    DAI -- "Event (all seven L1 interfaces), User (login, signup, change_password), Announcement, Team, User (both announcement interfaces)" --> E
    INT -- "ExportScheduleInteractor calls format()" --> ICS
    ICS -- Event --> E
    CU -- User --> E

    DA --> E
    DA -- "FileScheduleWriter throws ScheduleWriteException" --> DAI

    INT -. implements InputBoundary .-> INB
    DA -. implements .-> DAI
    PRES -. implements .-> OUTB
    SHARED -. Session implements .-> CU
```

#### 2. Dependencies inside the outer layers

These arrows stay inside the outer two layers or point inward from them, so they do not break the dependency rule. They are drawn separately so diagram 1 stays readable.

```mermaid
graph LR
    subgraph VIEWS["view/"]
        VM_V["ViewManager"]
        CPV["ChangePasswordView"]
        AV["AnnouncementsView"]
    end

    subgraph ADAPTERS["interface_adapter/{name}/"]
        VAVM["ViewAnnouncementsViewModel"]
        LVM["LoginViewModel (login slice)"]
        LP["LoginPresenter"]
        SP["SignupPresenter"]
        LOP["LogoutPresenter"]
        PAC["PostAnnouncementController"]
        VAC["ViewAnnouncementsController"]
    end

    subgraph SHAREDPKG["interface_adapter/"]
        VMM["ViewManagerModel"]
        S["Session (concrete class)"]
    end

    subgraph UCPKG["use_case/view_announcements/"]
        VAOD["ViewAnnouncementsOutputData<br/>AnnouncementData, TeamData"]
    end

    VM_V -- listens for page changes --> VMM
    LP -- setState APP --> VMM
    SP -- setState LOGIN --> VMM
    LOP -- setState LOGIN --> VMM
    SP -- "cross-slice: writes welcome message" --> LVM
    LOP -- "cross-slice: clears it, or writes an error" --> LVM
    CPV --> S
    AV --> S
    PAC -- reads username --> S
    VAC -- reads username --> S
    AV --> VAVM
    VAVM -- "FLAGGED: stores and returns output data types" --> VAOD
    AV -- "FLAGGED: imports AnnouncementData, TeamData" --> VAOD
```

What the two diagrams show:

- **`use_case` has no outward arrows.** An interactor only knows its own boundaries, its own data-access interface, the `CurrentUserInterface` port and the entities. The data-access interfaces and the port also depend on entities (`Event` for every L1 interface, `User` for the port), which still points inward.
- **Data access is inverted.** Each interactor calls its slice's `...DataAccessInterface`, which lives in `use_case/<name>/`. `FileAppDataAccessObject` implements all of them, so the dependency runs from `data_access` into `use_case`, not the other way round. `FileScheduleWriter` does the same for the export slice's `ScheduleFileWriter`.
- **The boundaries are implemented across layers.** Every interactor implements its slice's `InputBoundary`, which the controller calls (it also reads the `InputData`). Interactors call `OutputBoundary` interfaces that presenters implement, and `CurrentUserInterface`, which `Session` implements. `OutputData` classes are not implemented by anything: interactors create them and presenters read them.
- **Views reach past the slice adapters in three ways.** `ViewManager` listens to `ViewManagerModel`. `ChangePasswordView` and `AnnouncementsView` take the concrete `Session`. `AppShell`, `SignupView` and `AnnouncementsView` import `entity.Role`. All of these point inward, so the rule holds, but they skip a layer.
- **The announcements page is coupled to use case output data (flagged).** The coupling starts in `ViewAnnouncementsViewModel` (L5), which stores and returns `ViewAnnouncementsOutputData.AnnouncementData` and `TeamData` instead of its own types. Because of that, `AnnouncementsView` imports those `use_case` classes too. They are the only view model and the only view that import anything from `use_case`. The other view models expose plain values or their own nested classes, such as `ViewScheduleViewModel.Entry`. Neither arrow breaks the inward rule, but the page now changes whenever the use case's output format does.
- **`data_access` also uses a use case class.** Besides implementing `ScheduleFileWriter`, `FileScheduleWriter` throws `ScheduleWriteException`, which is defined in `use_case/export_schedule`.
- **Some adapters use the shared state directly.** The login, signup and logout presenters set `ViewManagerModel` to change pages. `SignupPresenter` and `LogoutPresenter` also import `interface_adapter.login.LoginViewModel`, because both send the user back to the login page with a message or a cleared form. These are the only adapter-to-adapter dependencies between slices in the project; every other adapter imports only its own slice's classes plus the shared `Session` or `ViewManagerModel`. The two announcement controllers take the concrete `Session` and read the username themselves, instead of the interactor reading it through `CurrentUserInterface`.
- **`app` knows everything.** `AppBuilder` creates the concrete classes, passes them in through constructors, and uses `Role`, `Team`, `User` and `UserFactory` to seed the demo data.

### Package map

Every source package under `src/main/java`. Tests under `src/test/java` mirror the same package names.

| Package | Layer | Lane | What is in it |
|---|---|---|---|
| `entity` | Entity | L4 | `User`, `Role`, `Team`, `Event`, `AttendanceRecord`, `Announcement`, `UserFactory`. No imports from the rest of the project. |
| `use_case/current_user` | Use case | L3 | `CurrentUserInterface`, the "who is signed in" port that every interactor reads instead of asking the view. |
| `interface_adapter` | Interface adapter | L3 | `Session` (implements `CurrentUserInterface`) and `ViewManagerModel` (name of the page that should be showing). |
| `view` | Infrastructure | shared | Swing UI. L1: `CalendarView`, `CreateEventView`, `EventDetailsView` (modal dialog), `EventsListView`. L3: `LoginView`, `SignupView`, `ChangePasswordView`, `ViewManager`, `BackgroundImage`. L4: `AppShell`. L5: `AnnouncementsView`. |
| `data_access` | Infrastructure | shared | `FileAppDataAccessObject` (the JSON store, implements every slice's data-access interface), `EntityJsonMapper` (on-disk format), `InMemoryUserDataAccessObject` (test fake for the account slices), `FileScheduleWriter` (L1, writes the exported `.ics`), `OpenMeteoWeatherGateway` (L5, weather API). |
| `app` | Infrastructure | L1 | `AppBuilder` (creates and connects everything) and `Main` (lists the views and use cases, then shows the window). |

Each slice is a pair of packages with the same name:

| Slice | Lane | `use_case/<name>` | `interface_adapter/<name>` |
|---|---|---|---|
| `login` | L3 | Interactor, boundaries, input/output data, `LoginUserDataAccessInterface` | Controller, Presenter (navigates to the app), ViewModel |
| `signup` | L3 | Interactor, boundaries, input/output data, `SignupUserDataAccessInterface` | Controller, Presenter (navigates back to login), ViewModel |
| `logout` | L3 | Interactor, boundaries, output data. No input data and no data-access interface; it only clears `CurrentUserInterface` | Controller, Presenter (navigates to login). No view model |
| `change_password` | L3 | Interactor, boundaries, input/output data, `ChangePasswordUserDataAccessInterface` | Controller, Presenter, ViewModel |
| `create_event` | L1 | Interactor, boundaries, input/output data, `CreateEventDataAccessInterface` | Controller, Presenter, ViewModel |
| `view_schedule` | L1 | Interactor, boundaries, input/output data, `ViewScheduleDataAccessInterface` (read only) | Controller, Presenter, ViewModel |
| `view_event_details` | L1 | Interactor, boundaries, input/output data, `ViewEventDetailsDataAccessInterface` (read only) | Controller, Presenter, ViewModel |
| `edit_event` | L1 | Interactor, boundaries, input/output data, `EditEventDataAccessInterface` | Controller, Presenter, ViewModel |
| `cancel_event` | L1 | Interactor, boundaries, input/output data, `CancelEventDataAccessInterface` | Controller, Presenter, ViewModel |
| `browse_events` | L1 | Interactor, boundaries, input/output data, `BrowseEventsDataAccessInterface` (read only) | Controller, Presenter, ViewModel |
| `export_schedule` | L1 | Interactor, boundaries, input/output data, `ExportScheduleDataAccessInterface` (read), `ScheduleFileWriter` gateway (write), `ScheduleWriteException`, `IcsCalendarFormatter` | Controller, Presenter, ViewModel |
| `post_announcement` | L5 | Interactor, boundaries, input/output data, `PostAnnouncementDataAccessInterface` | Controller, Presenter, ViewModel |
| `view_announcements` | L5 | Interactor, boundaries, input/output data, `ViewAnnouncementsDataAccessInterface` | Controller, Presenter, ViewModel |

### AppBuilder wiring notes (L1)

`AppBuilder` creates the shared objects once, as fields: a single `FileAppDataAccessObject`, the `ViewManagerModel`, the `Session`, a `UserFactory` and the `ViewManager`. The current constructor seeds presentation data only when the store is genuinely empty. The PR #10 baseline used the earlier demo setup. `Main` then calls a chain of `add...` methods and finishes with `build()`.

**Where views are built.** Only three methods exist purely to build views: `addLoginView()`, `addSignupView()` and `addChangePasswordView()`. The other pages are built inside larger methods:

- `addAppShell()` builds the `AppShell`, `CalendarView` and `EventsListView`.
- `addRosterUseCases()` builds `RosterView`, because that view takes its five controllers in its constructor.
- `addViewEventDetailsUseCase()` builds the `EventDetailsView` panel. The panel is built once. Each call to `open()` creates a new modal `JDialog` around it and disposes that dialog when it closes.
- `addCreateEventUseCase()` builds `CreateEventView`, because that view takes its controller in its constructor.
- `addAnnouncementUseCases()` wires two use cases (`post_announcement` and `view_announcements`) and builds the `AnnouncementsView` that both of them share.

**How the L1 slices are assembled.** `addEditEventUseCase()` is a typical example. It creates the `EditEventViewModel`, a presenter that writes to that view model, an `EditEventInteractor` built from the shared `dataAccess`, the presenter and the `session`, and a controller around the interactor. Then it hands the controller and view model to a view that already exists (`eventDetailsView.setEditEventController(...)`). All seven L1 methods build view model, presenter, interactor and controller in that order. Each interactor receives the shared `FileAppDataAccessObject`, but its constructor only accepts that slice's interface, so it can only call what that interface declares. `session` is passed as a `CurrentUserInterface` in the same way. `addExportScheduleUseCase()` also passes a `new FileScheduleWriter()` as the second gateway.

**The other lanes' methods differ:**

- **`addLoginUseCase()`, `addSignupUseCase()`, `addLogoutUseCase()`** create no view model of their own. Their presenters take `viewManagerModel` plus view models built earlier (`loginViewModel`, `signupViewModel`).
- **Logout interactor:** gets no data-access object, only `session` and the presenter.
- **Signup interactor:** gets `dataAccess`, the presenter and the `userFactory`, but no session.
- **`addChangePasswordUseCase()`:** passes `dataAccess`, the presenter, `session` and `userFactory`.
- **`addAnnouncementUseCases()`:** passes the concrete `Session` to the two controllers rather than the port to the interactors. The controllers read the username and put it in the input data. Neither announcement interactor receives a session.

**Why the L1 slices each get their own method.** Each L1 method holds everything needed to build one slice, so the slice can be read, changed or removed in one place, and `Main` reads as a list of what the app has. Adding a feature means adding a method and a line in `Main` rather than editing a long shared block, which keeps merge conflicts between lanes small. The announcements method shows the alternative: two slices and a view built together.

**Navigation without depending on views.** `ViewManagerModel` only holds the name of the page that should be showing. A presenter that needs to change pages calls `setState(...)` and `firePropertyChanged()`. `ViewManager`, which is a view, listens and flips its `CardLayout`. The presenter depends only on the model in `interface_adapter` and never on a Swing class. In the current code only the login, signup and logout presenters do this; `AppBuilder`'s private `navigate()` helper uses the same mechanism for the "go to sign up" and "back to log in" links and for showing the login page in `build()`. None of the L1 presenters navigate. Their results show on the page or dialog that asked, so they only update a view model, and the view reacts to its property change.

**Ordering constraints.** These are real constraints in the code, not just conventions:

- **Views and the shell come first.** Use case methods read fields that earlier methods set, and when it fails depends on how the field is used.
  - **Crash at startup.** These fields are dereferenced as soon as the method runs, so a wrong order throws a `NullPointerException` while the app is being built:
    - `loginView` (`addLoginUseCase()`)
    - `signupView` (`addSignupUseCase()`)
    - `appShell` (`addLogoutUseCase()`, `addCreateEventUseCase()`, `addChangePasswordView()`, `addAnnouncementUseCases()`)
    - `changePasswordView` (`addChangePasswordUseCase()`)
    - `calendarView` (`addViewScheduleUseCase()`, `addViewEventDetailsUseCase()`, `addExportScheduleUseCase()`)
    - `eventsListView` (`addBrowseEventsUseCase()`)
    - `eventDetailsView` (`addEditEventUseCase()`, `addCancelEventUseCase()`)
  - **Crash later.** `addSignupUseCase()` and `addLogoutUseCase()` only pass `loginViewModel` into a presenter constructor, so a null there is stored without complaint. It fails later: at the first successful sign-up, when `SignupPresenter` writes the welcome message to it, and at the first logout attempt, when `LogoutPresenter` clears it or writes an error to it.
- **Sidebar order.** `AppShell` keeps its pages in a `LinkedHashMap`, so the sidebar shows pages in the order `addPage` was called, and `applyRole()` hides the ones the role may not see. `addAppShell()` adds Calendar and Events. Pages added by later methods are appended in `Main`'s call order, including Roster through the L4 builder method and then Attendance, RSVP and My Stats through the L2 builder methods.
- **Edit, cancel and browse follow `addViewEventDetailsUseCase()`.** That method creates the one `EventDetailsView` panel and connects it to the calendar. `addEditEventUseCase()` and `addCancelEventUseCase()` call `eventDetailsView.set...Controller(...)` straight away, so they would fail with a `NullPointerException` if the panel did not exist yet. `addBrowseEventsUseCase()` only reads `eventDetailsView` inside its row-click callback, so it would not crash at startup, but the first click would fail if the panel were never created. It is kept after for the same reason, and so `Main` shows the dependency. What the three slices share is the panel and its controllers; the `JDialog` around it is new on every `open()`. The panel's close callback is always `calendarView::refresh`, so closing it reloads the calendar even when it was opened from the Events page. The Events page reloads itself separately once `open()` returns.
- **Announcements order.** The Announcements page is added by `addAnnouncementUseCases()` in `Main`. Its position in the sidebar follows the builder call order.

## 3. Use cases

Every interaction a user can trigger is its own slice. The full catalogue (33 use cases with lane, sprint, priority and status) lives in `Plan.md`.

Built so far:

| Use case | Slice | View | Tests |
|---|---|---|---|
| `login` (UC-A1) | `use_case/login` + `interface_adapter/login` | `LoginView` | `LoginInteractorTest` (15), `LoginViewTest` (2) |
| `signup` (UC-A2) | `use_case/signup` + `interface_adapter/signup` | `SignupView` | `SignupInteractorTest` (12), `SignupViewTest` (3) |
| `logout` (UC-A3) | `use_case/logout` + `interface_adapter/logout` | Log out button in `AppShell` | `LogoutInteractorTest` (2) |
| `change_password` (UC-A4) | `use_case/change_password` + `interface_adapter/change_password` | `ChangePasswordView` (Account page) | `ChangePasswordInteractorTest` (9), `ChangePasswordViewTest` (3) |
| `create_event` (UC-B1) | `use_case/create_event` + `interface_adapter/create_event` | `CreateEventView` | `CreateEventInteractorTest`, supplied with PR #10 |
| `manage_users` (UC-A5, UC-A6, UC-A7) | `use_case/manage_users` + `interface_adapter/manage_users` | `ManageUsersView` (Manage Users page, administrators only) | `CreateUserInteractorTest` (14), `ChangeUserRoleInteractorTest` (12), `DeactivateUserInteractorTest` (12), `ReactivateUserInteractorTest` (7), `ListAccountsInteractorTest` (5), `AdminPolicyTest` (11), `ManageUsersViewTest` (14), `ManageUsersFlowTest` (10) |
| `post_announcement` (UC-E1) | `use_case/post_announcement` + `interface_adapter/post_announcement` | Announcements page | `PostAnnouncementInteractorTest` (17) |
| `view_announcements` (UC-E2) | `use_case/view_announcements` + `interface_adapter/view_announcements` | Announcements page | `ViewAnnouncementsInteractorTest` (17) |
| `database_settings` | `use_case/database_settings` + `interface_adapter/database_settings` | `DatabaseSettingsView` (the connection page) | `DatabaseSettingsInteractorTest` (13), `DatabaseSettingsViewTest` (8) |

- **Sequence diagrams** - owed by each lane for its own use cases (task 3.8, coordinated by L5)

The account slices are the template the others copy: the view calls a controller, the controller builds input data, the interactor works through a narrow data-access interface and reports to a presenter, and the presenter updates a view model or asks the `ViewManagerModel` to change pages.

### Sequence diagrams: scheduling and events (L1)

One diagram per L1 use case, traced from the code. Shared conventions:

- Every interactor first asks `CurrentUserInterface` (the `Session`) who is signed in. If nobody is, it calls `prepareFailView` and stops. That check is shown once in full (in `edit_event`) and left out of the shorter diagrams.
- `FileAppDataAccessObject` is the only production implementation of every data-access interface. A `break` block means the interactor calls the presenter's fail view and returns.
- **Read-failure branches are left out.** Every L1 interactor wraps its store reads in `catch (IllegalStateException | UncheckedIOException ex)` and reports "Could not read ...". `export_schedule` caught only `IllegalStateException` until it was brought into line. These branches cannot be reached with `FileAppDataAccessObject`. It reads the file once, in its constructor, and after that every read method works on in-memory maps and never throws. Only the test fakes reach them.
- **Write failures and rollback.** `saveEvent` and `updateEvent` in `FileAppDataAccessObject` put the new event in the map, call `persist()`, and on any `RuntimeException` put the previous event back (or remove the new one) and rethrow. `persist()` reports a failed disk write as `UncheckedIOException`. The interactors catch `IllegalStateException | UncheckedIOException` around the write. Any other `RuntimeException` is still rolled back by the DAO, but it is not caught by the interactor, so it escapes `execute()` and no fail view appears.
- Every view model fires a property change when it is updated, and the view redraws from it.

#### edit_event (UC-B4)

Opened from the event details dialog. Only date/time, location and opponent can change; type and team cannot.

```mermaid
sequenceDiagram
    actor Coach
    box Infrastructure (view)
        participant V as EventDetailsView
    end
    box Interface adapter
        participant C as EditEventController
        participant P as EditEventPresenter
        participant VM as EditEventViewModel
    end
    box Use case
        participant ID as EditEventInputData
        participant I as EditEventInteractor
        participant CU as CurrentUserInterface
        participant DAI as EditEventDataAccessInterface
        participant OD as EditEventOutputData
    end
    box Infrastructure (data_access)
        participant DAO as FileAppDataAccessObject
    end
    box Entity
        participant E as Event
    end

    Coach->>V: Save
    V->>V: parse date/time text
    break text is not a valid date/time
        V-->>Coach: "Invalid date/time format." (no use case call)
    end
    V->>C: execute(eventId, dateTime, location, opponent)
    C->>ID: new EditEventInputData(...)
    C->>I: execute(inputData)

    I->>CU: getCurrentUsername()
    CU-->>I: username
    break nobody signed in
        I->>P: prepareFailView("Sign in to edit events.")
    end

    I->>DAI: getEvent(eventId)
    DAI->>DAO: getEvent(eventId)
    DAO-->>I: original Event, or null
    break event is null
        I->>P: prepareFailView("That event no longer exists.")
    end
    I->>DAI: getCoachUsername(original.teamId)
    DAI->>DAO: getCoachUsername(teamId)
    DAO-->>I: coach username

    Note over I: Authorization
    break username is not the team's coach
        I->>P: prepareFailView("Only the team's coach can edit this event.")
    end
    break original is cancelled (not reachable from the UI, Edit is hidden for cancelled events)
        I->>P: prepareFailView("Cancelled events can't be edited.")
    end
    break location blank, date/time missing, or a changed date/time is in the past
        I->>P: prepareFailView(reason)
    end
    Note over I: An unchanged date/time may be in the past, so a coach can fix the location of an event that already happened.

    I->>I: copyOf(original)
    I->>E: setDateTime(newDateTime), setLocation(trimmed) on the copy
    I->>I: opponentFor(type, opponent), evaluated as the argument to setOpponent, null for practices or blank
    I->>E: setOpponent(opponentFor(...)) on the copy
    I->>DAI: updateEvent(updated)
    DAI->>DAO: updateEvent(updated)
    DAO->>DAO: previous = events.put(eventId, updated)
    DAO->>DAO: persist() writes temp file, then moves it over app-data.json

    alt write succeeds
        DAO-->>I: return
        I->>OD: new EditEventOutputData(eventId, "Event updated.")
        I->>P: prepareSuccessView(outputData)
        P->>VM: setSuccessMessage("Event updated.")
        VM-->>V: property change
        V->>V: leave edit mode, reload via ViewEventDetailsController
    else persist() throws IllegalStateException or UncheckedIOException (a failed disk write is UncheckedIOException)
        DAO->>DAO: catch RuntimeException, events.put(eventId, previous)
        DAO-->>I: rethrow
        I->>I: catch (IllegalStateException | UncheckedIOException ex)
        I->>P: prepareFailView("Could not save the change: ...")
        P->>VM: setErrorMessage(...)
        VM-->>V: property change
        V->>V: stay in the form and show the error
    else persist() throws any other RuntimeException
        DAO->>DAO: catch RuntimeException, events.put(eventId, previous)
        DAO-->>I: rethrow
        Note over I: not caught here, so the exception escapes execute() and no fail view is shown
    end
```

Because the interactor edits a copy and the DAO puts the previous event back when the write fails, the event in memory always matches what is on disk.

#### export_schedule (UC-B7)

Exports every dated event of the user's teams, past and future, cancelled ones included, as one `.ics` file. Events with no date are left out and counted. An iCalendar entry needs a start time, and inventing one would put the event on the wrong day, while failing the whole export would leave the user with nothing. Reading goes through the slice's data-access interface. Writing goes through a separate `ScheduleFileWriter` gateway. The `.ics` text is built by `IcsCalendarFormatter`, a package-private class in the use case layer that never touches the file system.

```mermaid
sequenceDiagram
    actor User
    box Infrastructure (view)
        participant V as CalendarView
    end
    box Interface adapter
        participant C as ExportScheduleController
        participant P as ExportSchedulePresenter
        participant VM as ExportScheduleViewModel
    end
    box Use case
        participant ID as ExportScheduleInputData
        participant I as ExportScheduleInteractor
        participant DAI as ExportScheduleDataAccessInterface
        participant F as IcsCalendarFormatter
        participant W as ScheduleFileWriter
        participant OD as ExportScheduleOutputData
    end
    box Infrastructure (data_access)
        participant DAO as FileAppDataAccessObject
        participant FW as FileScheduleWriter
    end
    box Entity
        participant E as Event
    end

    User->>V: Export
    V->>V: JFileChooser, add .ics if missing, confirm overwrite
    V->>C: execute(absolutePath)
    C->>ID: new ExportScheduleInputData(targetPath)
    C->>I: execute(inputData)
    break target path is blank
        I->>P: prepareFailView("Choose a file to export to.")
    end

    I->>DAI: getTeamIdsForMember(username)
    DAI->>DAO: getTeamIdsForMember(username)
    DAO-->>I: teamIds
    break no teams
        I->>P: prepareFailView("You're not on any team yet.")
    end
    I->>I: calendarName(teamIds)
    alt exactly one team
        I->>DAI: getTeamName(teamId)
        DAI->>DAO: getTeamName(teamId)
        DAO-->>I: team name, or null
        Note over I: null gives "Team Sports Schedule"
    else several teams
        Note over I: "Team Sports Schedule", no lookup
    end
    I->>DAI: getEventsForTeams(teamIds)
    DAI->>DAO: getEventsForTeams(teamIds)
    DAO-->>I: List of Event
    loop each Event
        I->>E: getDateTime()
        I->>I: no date: skipped++, otherwise keep it
    end
    break nothing kept
        I->>P: prepareNothingToExportView(message)
        P->>VM: setResult(INFO, message)
        Note over I,P: "There are no events to export yet." or, if every event was skipped, "None of your events have a date yet, so there is nothing to export."
        VM-->>V: property change
        V-->>User: information dialog
    end

    I->>I: sort kept events by date/time
    I->>F: format(calName, events)
    F->>E: getEventId, getDateTime, getType, getOpponent, getLocation, isCancelled
    F-->>I: .ics text (STATUS:CANCELLED and "Cancelled:" prefix for cancelled events)

    I->>W: write(targetPath, content)
    W->>FW: write(targetPath, content)
    FW->>FW: write temp file in the same folder, then move it over the target
    alt write succeeds
        FW-->>I: return
        I->>OD: new ExportScheduleOutputData(targetPath, eventCount, skippedCount)
        I->>P: prepareSuccessView(outputData)
        P->>VM: setResult(SUCCESS, message)
        Note over P: "Exported 1 event to ..." or "Exported N events to ...", then "Left out K event(s) with no date set." if K > 0, then "Import this file into Google Calendar, Outlook, or Apple Calendar."
        VM-->>V: property change
        V-->>User: information dialog
    else ScheduleWriteException
        FW-->>I: throw ScheduleWriteException
        Note over FW: invalid file name, target is a folder, access denied, folder missing, or any other I/O failure
        I->>P: prepareFailView("Export failed. " + message)
        P->>VM: setResult(ERROR, message)
        VM-->>V: property change
        V-->>User: error dialog
    end
```

Every path that reaches the presenter ends the same way: the view model fires a property change and `CalendarView` shows a dialog. SUCCESS and INFO results get an information dialog, and ERROR results (including the fail views not drawn above) get an error dialog.

#### browse_events (UC-B5)

The Events page sends its two filter choices as input data. The interactor does all the filtering, so the view never holds events it should not show.

```mermaid
sequenceDiagram
    actor User
    box Infrastructure (view)
        participant V as EventsListView
    end
    box Interface adapter
        participant C as BrowseEventsController
        participant P as BrowseEventsPresenter
        participant VM as BrowseEventsViewModel
    end
    box Use case
        participant ID as BrowseEventsInputData
        participant I as BrowseEventsInteractor
        participant DAI as BrowseEventsDataAccessInterface
        participant OD as BrowseEventsOutputData
    end
    box Infrastructure (data_access)
        participant DAO as FileAppDataAccessObject
    end
    box Entity
        participant E as Event
    end

    User->>V: pick type and team filter (or open the page)
    V->>C: execute(type, teamId)
    Note over V,C: type is null, "PRACTICE" or "GAME". teamId is null for all teams.
    C->>ID: new BrowseEventsInputData(type, teamId)
    C->>I: execute(inputData)

    opt type is not null
        I->>I: Event.EventType.valueOf(type)
        break not a known type
            I->>P: prepareFailView("Unknown event type: ...")
        end
    end

    I->>DAI: getTeamIdsForMember(username)
    DAI->>DAO: getTeamIdsForMember(username)
    DAO-->>I: teamIds
    break user is on no team
        I->>OD: new BrowseEventsOutputData(empty, empty, onAnyTeam=false, filtered)
        I->>P: prepareSuccessView(outputData)
        P->>VM: setEvents(empty, empty, "You're not on any team yet.")
    end
    break teamId filter is not one of the user's teams (forged filter)
        I->>P: prepareFailView("You're not on that team.")
        P->>VM: setError(message)
    end

    loop each of the user's teams
        I->>DAI: getTeamName(teamId)
        DAI->>DAO: getTeamName(teamId)
        DAO-->>I: name, or null (team id used instead)
    end
    I->>DAI: getEventsForTeams(team filter only, or all teamIds)
    DAI->>DAO: getEventsForTeams(teamIds)
    DAO-->>I: List of Event

    loop each Event
        I->>E: getType()
        I->>I: keep it if no type filter or the type matches
    end
    I->>I: sort by date/time, missing dates last
    I->>OD: new BrowseEventsOutputData(rows, teamOptions, true, filtered)
    I->>P: prepareSuccessView(outputData)
    P->>P: format date and time ("Date not set" and blank time when there is no date)
    P->>P: build titles with "Cancelled:" prefix
    P->>P: empty message: "No events match these filters." or "No events scheduled yet."
    P->>VM: setEvents(entries, teams, message)
    VM-->>V: property change
    V->>V: refill team filter, fill table
```

The team filter box is filled only from the user's own teams, so the forged-filter path is not reachable through the normal UI. It is checked in the interactor anyway, so that the rule does not depend on the view.

#### create_event (UC-B1)

```mermaid
sequenceDiagram
    actor Coach
    participant V as CreateEventView
    participant C as CreateEventController
    participant ID as CreateEventInputData
    participant I as CreateEventInteractor
    participant DAI as CreateEventDataAccessInterface
    participant DAO as FileAppDataAccessObject
    participant E as Event
    participant OD as CreateEventOutputData
    participant P as CreateEventPresenter
    participant VM as CreateEventViewModel

    Coach->>V: Create
    V->>V: onCreate() parses the date/time text
    break text is blank or not a valid date/time
        V-->>Coach: "Invalid date/time format." (no use case call)
    end
    V->>C: execute(teamId, eventType, dateTime, location, opponent)
    C->>ID: new CreateEventInputData(...)
    C->>I: execute(inputData)
    I->>DAI: teamExists(teamId)
    DAI->>DAO: teamExists(teamId)
    break team does not exist (reachable, Team ID is a free-text field)
        I->>P: prepareFailView("Team does not exist: ...")
    end
    I->>DAI: getCoachUsername(teamId)
    DAI->>DAO: getCoachUsername(teamId)
    DAO-->>I: coach username
    alt signed-in user is not the coach
        I->>P: prepareFailView("Only the team's coach can create events for this team.")
        P->>VM: setErrorMessage(...), which also clears any old success message
    else coach, date in the future, location set, type valid
        I->>I: opponentFor(type, opponent), null for practices or blank
        I->>E: new Event(random UUID, teamId, type, dateTime, location, opponentFor(...))
        I->>DAI: saveEvent(event)
        DAI->>DAO: saveEvent(event)
        DAO->>DAO: put in map, persist(), on RuntimeException restore and rethrow
        I->>OD: new CreateEventOutputData(eventId, "Event created.")
        I->>P: prepareSuccessView(outputData)
        P->>VM: setSuccessMessage("Event created."), which also clears any old error
    end
    VM-->>V: property change
    V->>V: show the error if there is one, otherwise the success message
```

Other fail views:
- a past date/time: "Event date/time must be in the future."
- blank location: "Location is required."
- save failure: "Could not save the event: ..."

Not reachable from the UI (the interactor still checks them, and the tests reach them):
- a missing date/time. It gives the same "must be in the future" message, but `onCreate()` already rejects blank text before the controller is called.
- missing type ("Choose an event type.") and unknown type ("Unknown event type: ..."). `typeBox` is a fixed combo box holding only PRACTICE and GAME.
- "Could not read the team: ..." when `teamExists` or `getCoachUsername` throws. Only a test fake can do that.

#### view_schedule (UC-B2)

```mermaid
sequenceDiagram
    participant V as CalendarView
    participant C as ViewScheduleController
    participant ID as ViewScheduleInputData
    participant I as ViewScheduleInteractor
    participant DAI as ViewScheduleDataAccessInterface
    participant DAO as FileAppDataAccessObject
    participant E as Event
    participant OD as ViewScheduleOutputData
    participant P as ViewSchedulePresenter
    participant VM as ViewScheduleViewModel

    Note over V: loadVisibleRange() asks for the dates on screen (6 weeks in month view, 7 days in week view) whenever that range is not already loaded. refresh() clears it when the page is shown or the details dialog closes.
    V->>C: execute(from, to)
    C->>ID: new ViewScheduleInputData(from, to)
    C->>I: execute(inputData)
    alt from is after to
        I->>P: prepareFailView("The start of the range is after the end.")
        P->>VM: setError(message)
    else valid range
        I->>DAI: getTeamIdsForMember(username)
        DAI->>DAO: getTeamIdsForMember(username)
        DAO-->>I: teamIds
        I->>DAI: getEventsForTeams(teamIds, from, to)
        DAI->>DAO: getEventsForTeams(teamIds, from, to)
        DAO->>E: getDateTime(), skip events with no date, keep those in the range
        DAO-->>I: List of Event
        I->>I: leave out events with no date, sort by date/time, build EventRows
        I->>OD: new ViewScheduleOutputData(rows, onAnyTeam=true)
        I->>P: prepareSuccessView(outputData)
        P->>P: title "Practice", "Game" (no opponent) or "Game vs X", with "Cancelled:" prefix
        P->>VM: setSchedule(entries, "")
    end
    VM-->>V: property change, redraw month or week grid
    opt view model holds an error
        V->>V: clear the loaded range, so the next redraw asks again
    end
```

Other paths: a missing `from` or `to` gives "No date range was given." A user on no team gets a success view with no events, and the presenter shows "You're not on any team yet." The interactor also drops any event with no date, since the calendar has no cell for it. The JSON store already leaves those out of a date-range query, so this only matters for other implementations such as test fakes.

#### view_event_details (UC-B3)

```mermaid
sequenceDiagram
    actor User
    participant CV as CalendarView or EventsListView
    participant V as EventDetailsView
    participant C as ViewEventDetailsController
    participant ID as ViewEventDetailsInputData
    participant I as ViewEventDetailsInteractor
    participant DAI as ViewEventDetailsDataAccessInterface
    participant DAO as FileAppDataAccessObject
    participant E as Event
    participant OD as ViewEventDetailsOutputData
    participant P as ViewEventDetailsPresenter
    participant VM as ViewEventDetailsViewModel

    User->>CV: click an event
    CV->>V: open(eventId, parent)
    V->>C: execute(eventId)
    C->>ID: new ViewEventDetailsInputData(eventId)
    C->>I: execute(inputData)
    I->>DAI: getEvent(eventId)
    DAI->>DAO: getEvent(eventId)
    DAO-->>I: Event, or null
    alt event is null
        I->>P: prepareFailView("That event no longer exists.")
        P->>VM: setErrorMessage(message)
    else event found
        I->>E: getTeamId()
        I->>DAI: getTeamIdsForMember(username)
        DAI->>DAO: getTeamIdsForMember(username)
        DAO-->>I: ids of teams the user coaches or plays on
        alt event's team is not in that list
            I->>P: prepareFailView("You're not on this event's team.")
            P->>VM: setErrorMessage(message)
        else user is on the event's team
            I->>DAI: getTeamName(teamId), getCoachUsername(teamId)
            DAI->>DAO: getTeamName, getCoachUsername
            DAO-->>I: team name, coach
            I->>E: read fields
            I->>OD: new ViewEventDetailsOutputData(..., canManage = user is the coach)
            I->>P: prepareSuccessView(outputData)
            P->>P: format date and time ("Date not set" and blank time when there is no date), build title
            P->>VM: setDetails(...)
        end
    end
    VM-->>V: property change
    V->>V: show details
    Note over V: Edit and Cancel event are shown only when the event loaded, canManage is true, the event is not cancelled, the dialog is not in edit mode, and that controller has been set
    Note over V,CV: open() is modal. On close, onClose always runs calendarView.refresh(), even when the dialog was opened from the Events page. The Events page also refreshes itself after open() returns.
```

Other fail view: a blank event id ("No event was selected."). The membership check runs in the interactor, so a user who is not the coach or a player on the event's team gets the fail view whatever event id reaches the controller, the same team scoping `view_schedule` and `browse_events` use. An event whose team no longer exists has no members, so nobody can open it. `canManage` only decides which buttons appear. `edit_event` and `cancel_event` check the coach again themselves.

#### cancel_event (UC-B6)

```mermaid
sequenceDiagram
    actor Coach
    participant V as EventDetailsView
    participant C as CancelEventController
    participant ID as CancelEventInputData
    participant I as CancelEventInteractor
    participant DAI as CancelEventDataAccessInterface
    participant DAO as FileAppDataAccessObject
    participant E as Event
    participant OD as CancelEventOutputData
    participant P as CancelEventPresenter
    participant VM as CancelEventViewModel

    Coach->>V: Cancel event, then Yes in the confirm dialog
    V->>C: execute(eventId)
    C->>ID: new CancelEventInputData(eventId)
    C->>I: execute(inputData)
    I->>DAI: getEvent(eventId)
    DAI->>DAO: getEvent(eventId)
    DAO-->>I: original Event, or null
    break event is null
        I->>P: prepareFailView("That event no longer exists.")
    end
    I->>DAI: getCoachUsername(original.teamId)
    DAI->>DAO: getCoachUsername(teamId)
    DAO-->>I: coach username
    break user is not the coach
        I->>P: prepareFailView("Only the team's coach can cancel this event.")
    end
    break original is already cancelled (not reachable from the UI)
        I->>P: prepareFailView("This event is already cancelled.")
        P->>VM: setErrorMessage(message)
        VM-->>V: property change
        V->>V: show the error, no reload
    end
    I->>I: copyOf(original)
    I->>E: cancel() on the copy
    I->>DAI: updateEvent(cancelled)
    DAI->>DAO: updateEvent(cancelled)
    DAO->>DAO: put in map, persist()
    alt write succeeds
        DAO-->>I: return
        I->>OD: new CancelEventOutputData(eventId, "Event cancelled.")
        I->>P: prepareSuccessView(outputData)
        P->>VM: setSuccessMessage("Event cancelled.")
        VM-->>V: property change
        V->>V: reload via ViewEventDetailsController, show status
    else persist() throws IllegalStateException or UncheckedIOException
        DAO->>DAO: catch RuntimeException, put previous back, rethrow
        I->>I: catch (IllegalStateException | UncheckedIOException ex)
        I->>P: prepareFailView("Could not save the cancellation: ...")
        P->>VM: setErrorMessage(...)
        VM-->>V: property change
        V->>V: show the error and return without reloading
    else persist() throws any other RuntimeException
        DAO->>DAO: catch RuntimeException, put previous back, rethrow
        Note over I: not caught here, so the exception escapes execute() and no fail view is shown
    end
```

The already-cancelled branch cannot be reached from the UI, because the Cancel event button is hidden for cancelled events. The event is not deleted. It stays in the store flagged as cancelled, and the calendar, Events page and export all show it with a "Cancelled:" prefix. On any fail view the dialog shows the error and does not reload the event.

## 4. Storage

App data lives in a hosted **Supabase Postgres** database, read and written over
its REST API (PostgREST). `SupabaseAppDataAccessObject` uses one table per entity:
a read filters on the key (`?username=eq.coach1`), and a save posts to
`?on_conflict=<key>` with `Prefer: resolution=merge-duplicates`, so one save
touches one row. Creating an account is the exception: it inserts strictly, so a
username that already exists answers 409 and the stored account is left alone.
Changing an account's role or status is a targeted write too: a `PATCH` of that one
column on that one row (`updateRole`, `updateActive`), so a password its owner
changed after the administrator's page was read is not put back by the old copy.
A `PATCH` that matches no row is a success to PostgREST, so the store asks for the
key back and reports an account that has vanished.
Because the tables are shared, two clients can no longer
overwrite each other's unrelated records - something the single-document file
store could not avoid.

The local fallback is one JSON file, `data/app-data.json` (git-ignored, created on
first write). It holds the same records - users, teams, events, attendance,
announcements, event notifications, parent links and absence notices - and
`EntityJsonMapper` is the single place the on-disk shape lives, which is what lets
the hosted store reuse it row for row.

`db/schema.sql` holds the schema: nine tables (the five original ones plus
`parent_links`, `absence_notices`, `event_notifications` and `rsvps`) whose camelCase quoted columns match
the JSON keys used by the application, check constraints on role,
status and RSVP response, foreign keys between the tables, row level security,
and select/insert/update policies for the `anon` role.

**Connecting.** `DatabaseConfig` looks for the project URL and publishable key in
this order: `TEAMSPORTS_DB_URL` / `TEAMSPORTS_DB_KEY`, then the
`teamsports.db.url` / `teamsports.db.key` system properties, then
`%USERPROFILE%\.team-sports\database.properties`, which the in-app **Database
settings** page writes. That page is a use case like any other
(`use_case/database_settings`): the interactor owns the rules - both values
present, an `https://` URL, and never the secret key, which would bypass row
level security - and owns the wording of every result, while
`DatabaseSettingsGateway` only reports facts (how many accounts the settings can
see, whether the save worked, where the file is). If the saved settings are ones
today's rules refuse - a legacy `service_role` key written by an older version, or
a plain-HTTP URL - the page still opens, empty, and says why they are not in use, so
it can be used to replace them; the app itself starts on the local file and prints the
reason. With nothing configured the app
uses the local JSON file
`data/app-data.json` (git-ignored), so a clean clone runs with no account and the
tests stay offline. `AppDataStore` is the interface the wiring holds, so the two
stores are interchangeable and no use case changes.

**When the store is not usable.** The connection is chosen once, when the app
starts. If the configured database cannot be reached, the app still opens on the
sign-in page and shows `Could not reach the account store: …` there; it never
switches to the local file, because two people who believe they share data must
not diverge. A local file that cannot be parsed is moved to
`app-data.json.corrupt-<timestamp>`, the store starts empty and the sign-in page
names the kept file - the old records stay in that file and are not merged back.
`AppBuilderTest`, `FileAppDataAccessObjectTest` and
`FileAnnouncementPersistenceTest` cover both paths against temporary files. A
database that answers `200` with something that is not JSON, or a row whose role
or status the app does not know, is reported the same way - `The database
answered with something that is not JSON…` or `The database holds an account that
cannot be read…` - instead of throwing the parser's exception past the use case.

**A failed write changes nothing.** The local store writes the whole document to a
temporary file and replaces the original only when that succeeds, and it records
the change in memory only after the write returns. A disk error therefore leaves
the store exactly as it was, so an action reported as failed cannot reappear on
the next save of something unrelated. `FileAppDataAccessObjectTest` drives a save,
an insert and the event, team and attendance writes into a path that cannot be
created, and asserts that every section is still empty.

The signed-in user is deliberately not stored: it lives in `Session`, behind the
`use_case/current_user/CurrentUserInterface` port, so the interactors own the
session transitions rather than the views.

**Security note.** Passwords are stored as PBKDF2-HMAC-SHA256 hashes
(`entity/PasswordHasher`: 600 000 iterations, per-user salt, `pbkdf2$…` format).
The iteration count travels inside each hash, so raising it later does not lock
anyone out: a credential written at 120 000 still verifies, and a test proves it.
A credential written before hashing existed is still accepted, so an older store
keeps working; that fallback is the only place a plaintext value is compared, and
the next successful sign-in rewrites the credential as a hash
(`LoginInteractor.upgradeLegacyCredential`) as long as the password satisfies the
current rule - one it would now refuse is left alone and keeps working - so a
plaintext password cannot stay in a readable table simply because its owner never
reopened the account.
The publishable key is meant to ship inside a client and reaches only what row
level security allows. A **secret** key bypasses row level security, so the app
refuses one in either format the dashboard offers - the new `sb_secret_…` prefix
and the legacy `service_role` JWT - and it refuses a URL that would send the key
over plain HTTP to anything but this machine. Anyone who extracts the publishable
key still inherits the app's own permissions (what those are is spelled out in
§6), which is why passwords are hashed rather than stored plainly.
`PasswordHasherTest` pins the iteration count, the salt length and the derived key
length, so a weaker hash cannot pass unnoticed.

**One account rule.** `entity/AccountRules` is the single definition of an
acceptable account: a username of 3 to 40 letters, digits, dots, underscores or
hyphens, a display name of at most 60 characters, and a password of 8 to 128
characters. It reports an `AccountRules.Refusal`, not a sentence: the entity holds
no wording, and `use_case/accounts/AccountRefusalText` turns a reason into the one
sentence the three pages show. `UserFactory.create` and `User.withNewPassword`
refuse anything the rule rejects - carrying the reason in
`InvalidAccountException` - so neither sign up nor the administrator page nor a
password change can store an account the rule would refuse, and because the
factory is the only enforcement point, the interactors do not repeat the check.
Sign up offers `COACH`, `PLAYER` and `PARENT`; `Role.isSelfAssignable()` is the
rule, the sign-up view model carries the choices, and the use case refuses `ADMIN`
even if something calls it directly, so an administrative account comes only from
the demo seed or from another administrator. The rule decides what may be
*written*: login checks a typed password against the stored one and never refuses
an account for a rule it predates, and the first sign-in re-hashes a plaintext
credential only when the rule would accept it, so an old short password is left
alone and keeps working. `AccountRefusalText` words every refusal through a switch
expression with no `default`, so a reason added to the enum stops the build until
it has a sentence. `AccountRulesTest` and `AccountRefusalTextTest` pin the
reasons, the sentences and every boundary.

**Account ports.** Each account use case asks for the capability it uses:
`use_case.accounts.CreateAccountDataAccessInterface` (insert only),
`GetAccountDataAccessInterface` (read one, which is all `AdminPolicy` needs) and,
for the administrator's Create User page, `manage_users.CreateUserDataAccessInterface`
(confirm the caller, check the name, insert, return the refreshed list). A store
that a new account would duplicate throws `use_case.accounts.DuplicateUsernameException`
rather than building a sentence, so the wording of a failure stays in the use case.

## 5. How to build, test and run

Needs JDK 17 or newer; `JAVA_HOME` must point at it, or Gradle refuses to start
("requires JVM 17 or later").

```bash
./gradlew build            # compile
./gradlew test             # unit tests (network-tagged tests skipped, so this works offline)
./gradlew test -Pnetwork   # also runs the live checks against Open-Meteo and the database
./gradlew run              # start the app
./gradlew seedDemo -PdemoData=data/demo-data.json
./gradlew run -PappData=data/demo-data.json
```

On the local file, a genuinely empty store receives the presentation dataset
described in section 10 (`admin1`, `coach1`-`coach2`, `player1`-`player8`,
`parent1`-`parent4`, password `pw`), and an existing store keeps its data.
`seedDemo` refuses an existing destination. A hosted database is shared, so it
only gets `coach1`, `player1`, `parent1`, `admin1` (password `teampass`, hashed as
written) and a team, inserted where missing, and only while the store holds no
account of its own. The local dataset's passwords are stored as given: `pw` is
shorter than the password rule allows, so sign-in does not re-hash it.

To use the shared database, start the app, open **Database settings** on the
sign-in page, paste the project URL and publishable key, test and save
(`db/README.md` has the project setup). Without that, the app runs on
`data/app-data.json`. The sign-in page shows which store is active.

## 6. Known limitations

- **One shared credential, no per-user isolation.** Every client uses the same
  publishable key and therefore the `anon` role, so row level security is
  table-wide rather than per account. Real per-user isolation needs Supabase Auth
  with policies keyed on `auth.uid()`, which also replaces our own login backend.
- **Last write wins.** Two people editing the same row at the same time overwrite
  each other; there is no versioning or optimistic locking. Different rows are
  independent.
- **A free project pauses after 7 days without activity.** The app then opens on
  the sign-in page and shows `Could not reach the account store: …` there; it does
  not switch to a local file, because two people who believe they share data must
  not diverge. Resume the project from the dashboard and signing in works again.
  Every remote call runs before the page can answer, so a paused project is felt as
  a wait of up to 15 seconds and then a message, not as a greyed-out button.
- **A damaged local file is set aside, not repaired.** `data/app-data.json` that
  cannot be parsed is moved to `app-data.json.corrupt-<timestamp>`, the store starts
  empty and the sign-in page names the kept file. Nothing is merged back: the old
  records are in that file. A file that cannot be *read* at all (permissions) still
  stops startup, because there is no store to open.
- **An administrator's rights are re-checked against the stored account, not the
  session.** `AdminPolicy` re-reads the signed-in account on every Manage Users
  action, so a demoted or deactivated administrator loses those actions immediately,
  even in an open session. Two gaps remain: the sidebar is rebuilt only when the
  session changes, and a *promoted* account needs a fresh sign-in before its new
  role does anything. Outside Manage Users nothing re-checks the account, so a
  deactivated user keeps working until they log out.
- **The last active administrator is a backstop, and it is checked twice.** An
  administrator cannot act on their own account, so the "one active administrator
  left" check before a write is only reachable when two administrators act at the
  same moment; the read and the write are separate requests. Because that check can
  be raced, the interactors also look at the list they read back after the write: if
  it holds no active administrator, they undo their own write and report the
  refusal. Two administrators removing each other in the same moment therefore end
  with both active again, not with nobody. What remains is a crash between the write
  and the undo; closing that needs a constraint in Postgres, which a client of the
  `anon` role cannot add.
- **No delete policy** on any table: accounts are deactivated rather than deleted,
  and demo data is reset from the Supabase SQL editor.
- **The administrator page's role check runs in the app, not in Postgres.** Every
  client connects as the same `anon` role, so the database cannot tell an
  administrator from a player. `AdminPolicy` refuses a non-administrator inside
  each use case and the sidebar only hides the page, so the guard holds in
  business logic. Row level security, however, grants `select, insert, update`
  with `using (true)` on every table, so a client holding the key can also
  *write*: rewrite any account's credential, give any account `ADMIN`, or change a
  role without ever signing in. Hashing protects the passwords the app stores; it
  cannot protect a row someone else replaces. Closing this needs policies that
  check something the client cannot forge (`auth.uid()` with real Supabase
  accounts), which is the migration described above.
- **The demo accounts ship on the shared database.** The first start against a
  project inserts `coach1`, `player1`, `parent1` and `admin1`, all with password
  `teampass`, because the README needs a way to sign in. That is a default
  administrative credential on a store anyone with the publishable key can read and
  write. The seed only runs while the store holds no account of its own (nothing
  outside those four names), so once a real account exists a demo account that was
  deleted stays deleted; before that, every start of any client re-creates what is
  missing. Deactivate or change `admin1` before showing the app outside the course,
  and delete the demo rows in the SQL editor after the first real account exists.
- **Remote calls run on the Swing event thread**, like every other page. With a
  slow project or a paused one the window waits for the request (5 s to connect,
  10 s to read) instead of showing a progress state. Manage Users is the worst
  case: one action is up to five calls in sequence (read the caller, read the
  account, read the list to check the last administrator, write, then re-read the
  list), so a paused project can hold the window for well over a minute. A background worker for the store is the fix we
  would make next.
- **Creating an account is an insert, but the check and the write are still two
  requests.** `createUser` refuses a username that is already stored - a `409`
  from the database, a key check in the file store, reported as
  `DuplicateUsernameException` - so two people creating the same name at the same
  moment cannot end up with one holding the other's password: the second one is
  told "already exists" and can pick another name.
- **The password rule is length only.** 8 to 128 characters, with no requirement
  for a digit or a symbol and no check against a list of common passwords, so
  `teampass` passes and so would `password`. There is also no lockout and no rate
  limit: a wrong password can be tried as often as someone cares to. Both are
  recorded as gaps rather than oversights - a strength check needs a word list and
  a lockout needs a clock and a store this app does not have yet. Sign up offers
  `COACH`, `PLAYER` and `PARENT` only; an administrative account comes from the
  demo seed or from another administrator.
- **A username is restricted to letters, digits, dot, underscore and hyphen, and
  the hosted store sends it unquoted.** `AccountRules` keeps commas, parentheses,
  colons and asterisks out, and `PostgrestClient.where` percent-encodes every filter
  value as one query parameter and otherwise sends it as it is, the way the
  Supabase client libraries send an `eq` filter. PostgREST's reserved characters
  matter inside the list forms (`in`, `or`, `and`), which this client never builds,
  so `pat.smith` is compared as `pat.smith`. The unit tests pin what is sent; they
  cannot show what a live project does with a dotted name, so the first live run
  should create one and sign in with it.
- One role per user (decision D5).
- **The demo seed is the one business rule outside a use case.**
  `AppBuilder.seedDemoDataIfEmpty` decides that a store with no account of its own
  gets the four demo accounts and a team. It stays there because it must run before any page exists and only
  for a demo; a `seed_demo_data` use case is the tidy version.
- **The administrator view model carries the use case's row type.**
  `ManageUsersViewModel` stores `ManageUsersOutputData.AccountData` and the page
  imports it, so the view sees a use-case type rather than a view-model one. The
  type holds only display fields, so nothing hidden leaks; a stricter split would
  have the presenter copy it into a view-model row.
- **A store failure reaches the use cases as a JDK exception.**
  `IllegalStateException` and `UncheckedIOException` are what an interactor
  catches; `DuplicateUsernameException` shows the shape a typed store failure
  should have everywhere. Converting the rest touches every slice.
- **Reading accounts still receives a port that can write.**
  `ManageUsersDataAccessInterface` includes `updateRole` and `updateActive`, which
  `ListAccountsInteractor` never calls. Splitting it would duplicate the
  administrator interface for one method, so it is recorded here instead.
- Attendance, RSVP and stats are integrated with both persistence implementations in PR #11 and await review. Roster management from merged PR #14 is integrated with this branch.
- **Simultaneous roster edits on the hosted store.** Assign coach, add player and
  remove player read a team and save the whole row back, so if two admins change
  the same team at the same moment, the later save drops the earlier change.
  Creating a team does not have this gap: it is a strict insert, so a team ID
  another admin has just created is refused instead of replaced.
- **A hosted event save is two requests.** Saving or changing an event writes the
  event and then its notification, and PostgREST has no transaction across the two.
  If the second fails the event stays saved, the caller is told the feed missed it,
  and no notification is created for that change later. The local file writes both
  in one atomic replace.
- **Absence notices are checked, then written, on the hosted store.** The
  one-notice-per-parent-child-event rule is enforced by the client and backed by a
  unique constraint, so two parents racing receive an error from the database
  instead of a second notice.
- **`parent_links` is the one table with a delete policy**, because ending a family
  link removes the row. Anyone holding the publishable key can therefore delete a
  link, in the same way they can already rewrite one.
- **Unreadable or inconsistent local data is set aside the same way for every
  section.** A malformed or duplicated record in the parent-link, absence-notice or
  notification sections moves the whole file to `app-data.json.corrupt-<timestamp>`
  and starts empty, like a file that cannot be parsed, instead of stopping startup.
- City forecasts can differ from conditions at an exact venue. Events outside the 16-day window and missing provider values show unavailable weather.
- Parent relationships are currently admin-controlled. The original invite/accept design remains a separate L4 product choice.

## 7. API notes

Open-Meteo (no key required) is our weather channel. It was called successfully from Java on
2026-10-29 and is documented in the README API section in the course required
format (link, how it is used, whether it was called). Alternatives we considered
are listed in `Plan.md` decision D7.

Supabase (Postgres + REST / PostgREST) - the shared store for accounts, teams,
events, attendance, RSVP responses, announcements, event notifications, parent links and absence
notices. Its routes were first verified against the real project on 2026-11-23
when it had five tables: all five answered `200 []`, and `/rest/v1/` answered
`401 Secret API key required`, which is the healthy answer there and proves
PostgREST is reachable. The three tables added when the L5 features were combined
with it (`parent_links`, `absence_notices`, `event_notifications`) have **not**
been run against the live project; apply `db/schema.sql` again and sign in as
a parent to check them. Decision D6 in `Plan.md`, schema in `db/schema.sql`,
setup and troubleshooting in `db/README.md`.

## 8. Communication, parent access, and weather (L5)

All seven L5 use cases are implemented on `daniel/l5-completion`. This includes the previously merged announcement slices. Teammate approval remains a separate step. The minimal admin-controlled parent-link workflow is a dependency needed for the requested parent features, with shared ownership review still required from L4. The scheduling source and diagrams above arrived through the PR #10 merge.

### Architecture and ownership

| Package or class | Responsibility | Owner or dependency |
|---|---|---|
| `post_announcement`, `view_announcements` | Validate coach posting and read authorized team posts | Daniel, L5 |
| `view_notifications` | Filter durable event changes by current team membership or linked children | Daniel, L5 |
| `submit_absence_notice`, `view_absence_notices` | Validate advance absence reports and show the parent or coach an authorized history | Daniel, L5 |
| `link_parent_to_player` | Let an administrator approve or revoke a parent/player relationship | L4 dependency bridge for the requested L5 parent flows |
| `view_event_weather`, `flag_rain_risk` | Authorize forecasts, represent unavailable data, and compute the 60% rain threshold | Daniel, L5 |
| `EventWeatherGateway` | Use-case-owned contract for obtaining a daily forecast | Implemented by `OpenMeteoWeatherGateway` |
| `FileAppDataAccessObject`, `SupabaseAppDataAccessObject`, `EntityJsonMapper` | Persist the shared schema. The file keeps an event change and its notification in one write; the hosted store writes them as two requests | Shared data layer |
| `AnnouncementsView`, `NotificationsView`, `AbsenceNoticesView`, `ParentLinksView`, `EventWeatherPanel`, `RainRiskPanel` | Forms, selectors, feedback, refresh, and session clearing | L5 UI with L1 page integration |

The new parent and notification interactors read identity through `CurrentUserInterface`. Announcement and weather controllers obtain the current identity from `Session`, and their interactors check current stored roles and membership. Page visibility helps navigation, while business logic enforces access. Failed loads clear previous private results. Session changes clear forms and cancel or invalidate outstanding weather requests.

The L5 view models currently expose immutable use-case output DTOs to the views. This follows the announcement implementation's existing coupling described in the L1 baseline. The additional parent and weather views share that characteristic, so the earlier statement that announcements are the only such view applies to the baseline snapshot.

```mermaid
flowchart LR
    UI["L5 Swing pages and weather panels"] --> AD["Controllers, presenters, view models"]
    AD --> UC["L5 input and output boundaries"]
    UC --> SESSION["CurrentUserInterface"]
    UC --> PORTS["Narrow data-access interfaces"]
    UC --> WEATHER["EventWeatherGateway"]
    UC --> ENT["Immutable communication entities"]
    DAO["FileAppDataAccessObject"] -. implements .-> PORTS
    API["OpenMeteoWeatherGateway"] -. implements .-> WEATHER
    DAO --> JSON["EntityJsonMapper and local JSON"]
    API --> HTTP["Public forecast and geocoding endpoints"]
```

### Entities, schema, and CRC cards

The four communication entities are immutable. They reference existing users, teams, and events by stable identifiers. Role and membership checks belong to the use cases. An absence notice records advance intent, while the coach's attendance record remains a separate observation.

```mermaid
classDiagram
    class Announcement {
        String announcementId
        String teamId
        String authorUsername
        String message
        LocalDateTime createdAt
    }
    class EventNotification {
        String notificationId
        String eventId
        String teamId
        String changeType
        String message
        LocalDateTime createdAt
    }
    class ParentPlayerLink {
        String parentUsername
        String playerUsername
    }
    class AbsenceNotice {
        String noticeId
        String parentUsername
        String playerUsername
        String eventId
        String reason
        LocalDateTime submittedAt
    }
    Announcement --> Team : teamId
    Announcement --> User : authorUsername
    EventNotification --> Event : eventId
    EventNotification --> Team : teamId
    ParentPlayerLink --> User : parent and player usernames
    AbsenceNotice --> Event : eventId
    AbsenceNotice --> User : parent and player usernames
```

| Class | Responsibilities | Collaborators |
|---|---|---|
| `Announcement` | Keep one coach's team message, authorship, and posting time immutable | Posting/reading interactors, `Team`, `User`, JSON mapper |
| `EventNotification` | Preserve one created, changed, or cancelled event message and its original timestamp | Event persistence transaction, notification interactor, `Event`, `Team` |
| `ParentPlayerLink` | Identify one approved parent/player pair | Admin link interactor, parent authorization, `User` |
| `AbsenceNotice` | Keep a parent's reason for one child and event, including submission time | Submit/view absence interactors, `Event`, parent/player users |
| `PostAnnouncementInteractor` | Require a current coach assigned to the team and report success after saving | Posting data-access port and output boundary |
| `ViewNotificationsInteractor` | Recheck role, roster, and parent links before presenting event history | Current-user port, notification data-access port, presenter |
| `SubmitAbsenceNoticeInteractor` | Require a linked player on the event's roster and an upcoming active event | Current-user port, submission data-access port, `Clock` |
| `ViewAbsenceNoticesInteractor` | Provide linked-child/event options to parents and own-team notices to coaches | Reading data-access port, current-user port, presenter |
| `LinkParentToPlayerInteractor` | Restrict approval and removal to a stored administrator | User/link data-access port, current-user port |
| `ViewEventWeatherInteractor` | Authorize event weather before and after an external lookup | Event data-access port, weather gateway, output boundary |
| `FlagRainRiskInteractor` | Read upcoming authorized events and preserve unavailable or stale states | Rain-risk data-access port, weather gateway, presenter |

The top-level JSON collections added by L5 are shown below. Examples illustrate the field names rather than a complete seed file.

```json
{
  "announcements": [
    {"announcementId": "post-1", "teamId": "demo-team", "authorUsername": "coach1", "message": "Bring water.", "createdAt": "2026-11-23T12:00"}
  ],
  "eventNotifications": [
    {"notificationId": "change-1", "eventId": "demo-demo-team-1", "teamId": "demo-team", "changeType": "CREATED", "message": "Practice scheduled.", "createdAt": "2026-11-23T12:00"}
  ],
  "parentLinks": [
    {"parentUsername": "parent1", "playerUsername": "player1"}
  ],
  "absenceNotices": [
    {"noticeId": "notice-1", "parentUsername": "parent1", "playerUsername": "player1", "eventId": "demo-demo-team-1", "reason": "Medical appointment.", "submittedAt": "2026-11-23T12:00"}
  ]
}
```

Older stores load with empty missing collections. A present collection with an invalid type is rejected. Saves preserve unknown sections and record fields. The file is written to a temporary sibling and then replaced, using atomic replacement when supported. Event changes and their notifications share that write. A failed write restores the prior entries, and an unchanged event update produces no notification. Loading the notification feed performs no delivery or reconstruction, so refreshing cannot duplicate the persisted history.

An absence notice has a deterministic ID derived from parent, player, and event. Submitting again updates that same report with explicit feedback. An ID collision with a different identity is rejected. Parent links support multiple players per parent, and removing a link revokes the parent's access on the next authorization check. Previously submitted notices remain available to the event team's coach.

### Sequence diagrams

#### Post and view announcements (UC-E1 and UC-E2)

```mermaid
sequenceDiagram
    actor Coach
    participant V as AnnouncementsView
    participant C as Announcement controllers
    participant I as Announcement interactors
    participant S as Session
    participant D as Announcement data-access ports
    participant P as Presenters and view models
    Coach->>V: Select team and post message
    V->>C: execute(teamId, message)
    C->>S: Read current username
    C->>I: Submit input data
    I->>D: Get stored user and team
    alt User coaches the selected team and message is valid
        I->>D: Save immutable announcement
        D-->>I: Durable save completed
        I->>P: Present success
        P-->>V: Clear draft and refresh
        V->>C: Load selected team's posts
        C->>I: Execute reading use case
        I->>D: Recheck role, roster, and parent links
        I->>D: Read authorized team's posts
        I->>P: Present newest-first posts
        P-->>V: Replace visible feed
    else Invalid input, denied access, or failed write
        I->>P: Present failure
        P-->>V: Show error and retain unsaved draft
    end
```

#### Event transaction and notification reading (UC-E3)

```mermaid
sequenceDiagram
    actor Coach
    actor Reader as Player or linked parent
    participant E as Event controller and interactor
    participant D as FileAppDataAccessObject
    participant F as Local JSON file
    participant V as NotificationsView
    participant I as ViewNotificationsInteractor
    participant S as CurrentUserInterface
    participant P as Notification presenter
    Coach->>E: Create, edit, or cancel event
    E->>D: Save authorized event change
    D->>D: Stage event and one change notification
    D->>F: Write complete temporary file and replace
    alt Replacement succeeds
        D-->>E: Save completed
    else Replacement fails
        D->>D: Restore previous event and notification state
        D-->>E: Report persistence failure
    end
    Reader->>V: Open page or refresh
    V->>I: Load notifications through controller
    I->>S: Get current username
    I->>D: Read stored role, teams, and parent links
    I->>D: Read persisted notification history
    I->>I: Filter authorized teams and sort newest first
    I->>P: Present authorized snapshot
    P-->>V: Replace feed and team filter
```

#### Administrator approves parent access (L4 dependency bridge)

```mermaid
sequenceDiagram
    actor Admin
    participant V as ParentLinksView
    participant I as LinkParentToPlayerInteractor
    participant S as CurrentUserInterface
    participant D as Link data-access port
    participant P as Link presenter and view model
    Admin->>V: Choose parent and player accounts
    V->>I: Link through controller
    I->>S: Read current username
    I->>D: Verify stored administrator role
    I->>D: Verify existing PARENT and PLAYER accounts
    alt Accounts and actor are valid
        I->>D: Save relationship
        I->>D: Reload accounts and approved links
        I->>P: Present updated list
        P-->>V: Show relationship and feedback
    else Authorization, account, or persistence failure
        I->>P: Present error
        P-->>V: Clear stale list and show explanation
    end
    Admin->>V: Select an approved link and unlink
    V->>I: Unlink through controller
    I->>D: Recheck administrator and delete exact pair
    Note over I,D: Parent authorization reads the current links on the next request
```

#### Submit an advance absence (UC-E4)

```mermaid
sequenceDiagram
    actor Parent
    participant V as AbsenceNoticesView
    participant I as SubmitAbsenceNoticeInteractor
    participant S as CurrentUserInterface
    participant D as Submission data-access port
    participant P as Submit presenter and view model
    Parent->>V: Select linked child, event, and reason
    V->>I: Execute through controller
    I->>S: Get current username
    I->>D: Read current PARENT role and approved child link
    I->>D: Read event and team roster
    I->>I: Require upcoming active event and child membership
    alt Authorized and valid
        I->>D: Save or update deterministic parent-child-event notice
        D-->>I: Durable save completed
        I->>P: Present saved or updated notice
        P-->>V: Clear draft and reload history
    else Denied, invalid, or failed save
        I->>P: Present failure
        P-->>V: Show error and retain reason
    end
```

#### View parent or coach absence history (UC-E5)

```mermaid
sequenceDiagram
    actor Reader as Parent or coach
    participant V as AbsenceNoticesView
    participant I as ViewAbsenceNoticesInteractor
    participant S as CurrentUserInterface
    participant D as Reading data-access port
    participant P as Read presenter and view model
    Reader->>V: Open page, change child, or refresh
    V->>I: Execute through controller
    I->>S: Get current username
    I->>D: Read stored user role
    alt Parent
        I->>D: Read approved children and their rostered teams
        I->>D: Read upcoming active event choices
        I->>D: Read this parent's notices for the selected child
    else Coach
        I->>D: Read teams coached by current user
        I->>D: Read notices for those teams' events
    end
    I->>P: Present authorized history and form choices
    P-->>V: Replace feed and selectors
    Note over V,P: Session changes clear history, reason, and feedback
```

#### Event weather and upcoming rain flags (UC-F1 and UC-F2)

```mermaid
sequenceDiagram
    actor Reader
    participant V as EventWeatherPanel or RainRiskPanel
    participant C as Weather controller
    participant W as Background worker
    participant I as Weather or rain-risk interactor
    participant D as Authorized event data port
    participant G as OpenMeteoWeatherGateway
    participant API as Open-Meteo public endpoints
    participant P as Presenter and view model
    Reader->>V: Check weather or Check rain risk
    V->>C: Request forecast or authorized event overview
    C->>W: Start work away from Swing event thread
    W->>I: Execute use case
    I->>D: Verify current role, event, roster, and parent links
    I->>G: Request city or coordinates and event date
    alt Forecast is at most 15 minutes old
        G-->>I: Return cached forecast
    else Lookup requires a refresh
        G->>API: Resolve city if needed and request 16-day forecast
        alt Usable response
            API-->>G: Daily temperature and precipitation probability
            G->>G: Validate values and cache available days
            G-->>I: Return forecast with fetch time
        else Request fails
            G-->>I: Return labelled stale forecast up to 24 hours old, or unavailable
        end
    end
    I->>D: Recheck event and access after lookup
    I-->>W: Authorized forecast or measured rain flags
    W->>C: Completed result
    C->>C: Discard obsolete session or request result
    C->>P: Publish on Swing event thread
    P-->>V: Show forecast or unavailable state
    V->>V: Apply measured flags to calendar and events list
```

A probability of at least 60% produces a rain-risk flag. Missing numbers, out-of-range dates, and unresolved locations remain unavailable. The gateway's cache lasts for the current process, treats data as fresh for 15 minutes, and permits a labelled fallback up to 24 hours old after a failed lookup. Calendar and event-list flags are cleared or refreshed when event context or session changes. Both explicit check buttons use background work, and opening event details loads metadata without initiating a weather request.

## 9. Delivery and independent verification — November 23, 2026

### Integrated application checks

| Check | Result |
|---|---|
| `./gradlew --offline build installDist` | 297 tests, 0 failures. The installed application and distribution archives were built |
| `./gradlew --offline test -Pnetwork` | 298 tests, 0 failures, including the live Open-Meteo test |
| Live coordinate forecast for November 23 | Toronto high 10.0 °C, rain probability 20% |
| Actual event-weather panel for November 24 | Resolved Toronto, Ontario, Canada, high 2.7 °C, rain probability 1%, fetched at `2026-11-23T20:42:14Z` |
| Actual entry point and forms | `Main.configure` exercised the configured application, including linked-parent access, notice submission, event changes, and authorization boundaries |
| Screenshot inspection | Actual Swing pages captured and visually inspected at `docs/images/notifications.png`, `docs/images/absence-notices.png`, and `docs/images/weather.png` |

The live batch used four public requests in total, consisting of two coordinate forecasts and a city geocoding/forecast pair through the actual event panel. The estimated provider charge was CAD $0 under the published noncommercial terms. The checks created no account, subscription, or recurring activity. Weather attribution appears in the interface as Open-Meteo, CC BY 4.0.

The offline suite includes regressions for two issues found during final integration. Successful create/edit/cancel flows cancel and clear obsolete rain-risk flags. Event mutations require the actor's current stored COACH role, so a former coach who is now a linked parent cannot retain event-management access. The suite also covers the configured application form flows, rollback, parent-link authorization, repeated absence updates, session clearing, and unavailable forecasts.

The installed package is `build/install/team-sports-platform`, with launcher `bin/team-sports-platform` (or `bin/team-sports-platform.bat` on Windows). Distribution archives are in `build/distributions`, including `team-sports-platform-0.1.0.zip`. The delivery branch remains `daniel/l5-completion` with owning-lane and non-author review pending.

### Other-lane verification

The following runs checked other lanes at their recorded branch heads. Both suites passed, and the additional reproductions found behavior outside their test coverage. The findings need the owning lanes' follow-up and teammate review.

| Lane and branch head | Suite result | Reproduced issue | Owner action |
|---|---|---|---|
| L2, `977b912` | 120 tests, 0 failures | `FileAppDataAccessObject.java:205–208` in that branch removes former roster players' event records during `saveAttendanceRoster`. A one-record history became empty after correcting the current roster and reopening the store | Aidan should preserve existing event attendance for players outside the current edited roster and add a regression covering removal from a team |
| L4, `d171e05` | 126 tests, 0 failures | `ViewRosterInteractor.java:53` throws for a team with no coach. `ManageRosterInteractor.java:52,59` and `AssignCoachInteractor.java:45` change the live `Team` before a failed persistence operation, so the running view changes while reopening restores the older roster | Aarav should handle an unassigned coach and stage team changes or restore them after a failed write, with tests comparing memory and reopened data |

**L2 follow-up:** The historical attendance loss identified above has been resolved in PR #11 during the Issue #17 integration. Both stores now preserve attendance records for players outside the current roster, and this behaviour is covered by shared regression tests.

The line references above identify those branch snapshots. Their source is separate from this branch's L5 implementation. The integrated application results above cover the current delivery branch. To repeat the offline check with cached dependencies, run `./gradlew --offline build installDist`. A live check is opt-in through `./gradlew --offline test -Pnetwork`.

## 10. Five-minute demo

Create a fresh demo file before the presentation. Use an unused destination, because the seeder refuses to replace a file. Reuse the resulting path when starting or restarting the app.

```bash
./gradlew seedDemo -PdemoData=data/demo-data.json
./gradlew run -PappData=data/demo-data.json
```

All accounts use password `pw`. The dataset has 15 accounts, three announcements, one example absence notice, eight parent/player relationships, and 42 upcoming events over the next 14 days. Event IDs follow `demo-<teamId>-<day>`, where day 1 is tomorrow relative to seeding.

| Team | Coach | Players | City and first event |
|---|---|---|---|
| Toronto Hawks (`demo-team`) | `coach1` | `player1`–`player3` | Toronto, Ontario, `demo-demo-team-1` at 18:00 tomorrow |
| Ottawa Bears (`north-team`) | `coach2` | `player4`–`player6` | Ottawa, Ontario, `demo-north-team-1` at 19:00 tomorrow |
| Hamilton Falcons (`south-team`) | `coach1` | `player7`–`player8` | Hamilton, Ontario, `demo-south-team-1` at 20:00 tomorrow |

The links pair `parent1` with `player1`/`player2`, `parent2` with `player3`/`player4`, `parent3` with `player5`/`player6`, and `parent4` with `player7`/`player8`. `admin1` manages links. The example absence is from `parent1` for `player1` at `demo-demo-team-2`.

| Time | Actions | Visible result |
|---|---|---|
| 0:00–0:35 | Sign in as `admin1`, open Parent links, select `parent1`/`player2`, unlink and link that pair again | The approved links list returns to eight relationships, demonstrating administrator control |
| 0:35–1:25 | Sign in as `coach1`. Post “Bring indoor shoes and water” to Toronto Hawks. Open tomorrow's first Toronto event and change its time from 18:00 to 18:30 | The new team announcement appears and the event update saves |
| 1:25–2:15 | Sign in as `parent1`. Open Announcements and Notifications. In Absence notices choose `player1` and that first event, submit “Medical appointment”, then resubmit “Medical appointment confirmed” | The parent sees the team's post and change history. One notice displays the updated reason |
| 2:15–2:50 | Sign in as `coach1` and open Absence notices | The feed identifies the parent, child, event, submission time, and updated reason for the coach's team |
| 2:50–3:25 | Sign in as `player1`, open Calendar, Announcements, and Notifications | Only the player's team data appears, with the updated event time and new post |
| 3:25–4:25 | Open the first Toronto event, press Check weather, then open Weather and press Check rain risk | A forecast, a labelled cached result, or an explicit unavailable state appears. Measured flags are reflected in Calendar and Events. City or coordinates can correct an ambiguous venue |
| 4:25–5:00 | Restart using the same demo path and sign in as `parent1` | The updated notice, post, event time, and persisted change history survive reopening |

For the weather step, use a network connection and an event within the 16-day window. A failed lookup may show a labelled stale forecast if the process has a usable cached result. Otherwise show the unavailable message and continue the local communication flow. The API panel credits Open-Meteo under CC BY 4.0. Avoid reseeding the presentation file between steps, since the demo is intended to show persistence.


## L2 — Attendance and player statistics (Aidan)

### Glossary

- **Attendance record:** The actual outcome of one player's participation in one event, recorded by the assigned coach. Allowed values are `PRESENT`, `ABSENT`, and `EXCUSED`.
- **RSVP:** A player's intention to attend a future event (`YES` or `NO`). Legacy `MAYBE` responses remain supported by the persistence layer. An RSVP is *not* an attendance record.
- **Roster:** The usernames of the players currently assigned to a team.
- **Attendance history:** Attendance records for the currently authenticated player, restricted to existing, non-cancelled events whose scheduled start time has been reached.
- **Attendance rate:** Present / (Present + Absent); Excused does not contribute to the denominator. The team should ratify this policy if a different interpretation is expected.
- **Performance notes:** Optional free-text `statsNotes` attached to an attendance record. Structured per-sport statistics are contingent on decision D1.

### L2 class diagram (conceptual)

```mermaid
classDiagram
  class RecordAttendanceView
  class RecordAttendanceController
  class RecordAttendanceInputBoundary
  class RecordAttendanceInteractor
  class RecordAttendanceOutputBoundary
  class RecordAttendancePresenter
  class RecordAttendanceViewModel
  class RecordAttendanceDataAccessInterface
  class AppDataStore
  class FileAppDataAccessObject
  class SupabaseAppDataAccessObject
  class AttendanceRecord
  class RsvpRecord

  RecordAttendanceView --> RecordAttendanceController
  RecordAttendanceController --> RecordAttendanceInputBoundary
  RecordAttendanceInputBoundary <|.. RecordAttendanceInteractor
  RecordAttendanceInteractor --> RecordAttendanceOutputBoundary
  RecordAttendanceOutputBoundary <|.. RecordAttendancePresenter
  RecordAttendancePresenter --> RecordAttendanceViewModel
  RecordAttendanceView --> RecordAttendanceViewModel
  RecordAttendanceInteractor --> RecordAttendanceDataAccessInterface
  RecordAttendanceDataAccessInterface <|-- AppDataStore
  AppDataStore <|.. FileAppDataAccessObject
  AppDataStore <|.. SupabaseAppDataAccessObject
  FileAppDataAccessObject --> AttendanceRecord
  FileAppDataAccessObject --> RsvpRecord
  SupabaseAppDataAccessObject --> AttendanceRecord
  SupabaseAppDataAccessObject --> RsvpRecord
```

### L2 sequence diagram — record attendance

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

### CRC cards — L2

| Class | Responsibilities | Collaborators |
|---|---|---|
| `RecordAttendanceInteractor` | Validate role, event, team and roster; save complete attendance atomically | Current-user port, attendance DAO port, output boundary |
| `RsvpInteractor` | Check player membership, event timing and coach authorization; store or retrieve responses | Current-user port, RSVP DAO port, output boundary |
| `EditAttendanceInteractor` | Validate coach ownership and existing record; preserve notes while correcting status | Current-user port, edit DAO port, output boundary |
| `ViewAttendanceHistoryInteractor` | Retrieve only the authenticated player's history and sort it | Current-user port, history DAO port, output boundary |
| `ViewStatsInteractor` | Calculate counts and attendance rate for the authenticated player | Current-user port, stats DAO port, output boundary |
| `FileAppDataAccessObject` | Persist and retrieve attendance and RSVP data with rollback on write failure | JSON mapper, entity classes |

### Outstanding decision

Decision D1 is still not explicitly resolved in the uploaded project plan. This L2 implementation uses the existing free-text `statsNotes` for performance. The conditional `record_stats` use case (UC-C6) must not be marked complete unless the team selects structured statistics and approves its schema. L2 integration with the updated L1/L3 application and persistence layers is complete in PR #11. Roster management from PR #14 is integrated; final review of PR #11 remains pending.

### Hosted database integration

The L2 use cases are supported by both `FileAppDataAccessObject` and `SupabaseAppDataAccessObject` through the shared `AppDataStore` interface.

- Roster attendance is saved atomically using one bulk upsert request in the hosted store.
- Historical attendance is preserved when players are removed from a team's current roster.
- Attendance corrections update an existing record's status and performance notes.
- RSVP responses are persisted independently of recorded attendance.
- Attendance history and player statistics apply the same eligibility rule to persisted attendance records in both stores: the event must exist, have reached its scheduled start time and not be cancelled. Excluded records remain in storage.
- The local store returns defensive copies of mutable attendance records and restores its in-memory state when persistence fails.
- Malformed RSVP data is handled by the existing file validation and quarantine mechanism.
- The legacy `saveAttendance` method is retained for compatibility and delegates to the roster-saving operation.

Shared L2 contract tests cover both persistence implementations, including failed roster saves, attendance corrections, historical record preservation, player-specific history, defensive copying and RSVP updates. Additional tests verify file reload behaviour, malformed RSVP recovery and single-request hosted roster writes.

The full Gradle build passes. Manual integration testing against a personal Supabase project confirmed attendance recording, attendance correction, performance notes, RSVP updates, player statistics and persistence across application restarts.

The database owner has applied the updated schema to the shared Supabase project, verified the tables and policies, and manually confirmed attendance, RSVP and My Stats functionality. The integration build passed all 575 tests before the subsequent review fixes.

### Review follow-up

Attendance roster loading and both attendance-writing paths reject cancelled events and events that have not reached their scheduled start time (including events with no scheduled time). The decision between a single-record correction and a whole-roster save is made in the use-case layer rather than the Swing view.

Event-list, attendance-history and statistics lookups use per-execution caches to avoid repeated hosted database requests. Event labels and RSVP response rows are formatted by presenters, and attendance-rate calculation belongs to the stats interactor.

Players can view their own saved RSVP responses, while coaches can view responses for all current roster players, including those who have not responded. The RSVP event list excludes past and cancelled events.

Regression tests cover cancelled-event rejection, attendance save routing, event-list authorization, repeated lookup prevention and RSVP response visibility.

Additional L2 tests cover interactor validation and authorization,
attendance save routing, RSVP visibility, history and statistics,
controller input conversion, presenter output handling, and Swing
interactions. The Swing tests verify attendance submission, RSVP
selection and visibility, session resets, read-only history, and
refresh behaviour.

The Attendance, RSVP and My Stats pages reuse the application's
shared `UiStyle` infrastructure for consistent typography, colours,
cards, buttons, dropdowns and spacing. `L2FormStyles` delegates to
the shared styling utilities rather than maintaining an independent
visual theme.

The updated layouts use centred content areas, external page
headings, rounded cards and scrollable containers. The attendance
roster adapts its height to the number of players, the RSVP response
area has improved readability, and the attendance history table uses
human-readable dates and times, event types and colour-coded attendance
statuses without exposing internal event IDs. The New Event page also inherits the shared styling.

These presentation changes preserve the existing use-case boundaries,
authorization rules and persistence behaviour.

### Attendance eligibility follow-up

The scheduled start time is the inclusive boundary for attendance roster loading, recording and corrections. Time-based validation uses an injectable clock, defaulting to the system's local time, consistent with the application's event date/time model. RSVP continues to be available only before the event starts.

Attendance history and statistics exclude records associated with missing, cancelled, future or undated events without deleting those records. Both use the same eligibility rule and cache event lookups within each execution. Regression tests cover the timing boundary, future-event rejection, cancellation after recording, missing-event filtering, consistent history/statistics totals and event-lookup caching.

### Final UI and roster integration follow-up

The merged L4 roster use cases and L2 attendance/RSVP use cases share the same
local and hosted stores. Both sets of builder methods are registered; no
Roster or My Stats placeholder remains. The combined database schema retains
the RSVP table and the case-insensitive unique index for team IDs. Andy confirmed that the combined schema has been reapplied to the shared project.

Attendance and RSVP selectors show readable event dates and types rather than
raw timestamps. The player RSVP page shows a compact saved-answer status and
preselects a saved Yes or No for editing; unanswered and legacy Maybe states
require an explicit Yes or No before submission. Coaches see a read-only
table of all current roster players, including non-responders. Empty event
lists disable submission and display an explanatory message. My Stats omits
internal event IDs and preserves chronological sorting of the underlying dates.

Updated Swing and presenter tests cover the new presentation behaviour,
including saved-answer changes, role isolation, session/event resets, empty
states, failed saves, readable dates and non-editable history.

### Attendance event selector follow-up

The Attendance page requests a dedicated attendance listing mode. It reuses
`AttendanceEventPolicy` to exclude future, cancelled and undated events and
shows only the signed-in coach's eligible team events, newest first. The
first eligible event is automatically selected; a still-eligible selection
is retained when refreshing the list. Empty lists disable attendance saving
and explain why no event is available. General and RSVP listings retain their
existing behaviour. The attendance-writing use cases independently enforce
the eligibility rule. Regression tests cover filtering, ordering, controller
routing, initial selection and empty lists.

### Remaining policy decision and known limitation

- Whether and how coaches should be able to correct historical attendance for players who are no longer members of the team. The existing behaviour is retained until the team agrees on a policy.
- Attendance submissions do not detect concurrent or stale form edits. A submission may overwrite attendance changes saved by another session after the form was loaded. Conflict detection is deferred.