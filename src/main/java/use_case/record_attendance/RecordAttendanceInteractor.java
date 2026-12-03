package use_case.record_attendance;

import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import entity.AttendanceRecord;
import entity.Event;
import entity.Team;
import entity.User;
import entity.Role;
import use_case.attendance.AttendanceEventPolicy;
import use_case.current_user.CurrentUserInterface;

/** Validates a coach's complete roster before committing it as a single write. */
public final class RecordAttendanceInteractor implements RecordAttendanceInputBoundary {
    private final RecordAttendanceDataAccessInterface dataAccess;
    private final RecordAttendanceOutputBoundary presenter;
    private final CurrentUserInterface currentUser;
    private final Clock clock;

    public RecordAttendanceInteractor(RecordAttendanceDataAccessInterface dataAccess,
            RecordAttendanceOutputBoundary presenter, CurrentUserInterface currentUser) {
        this(dataAccess, presenter, currentUser, Clock.systemDefaultZone());
    }

    public RecordAttendanceInteractor(RecordAttendanceDataAccessInterface dataAccess,
            RecordAttendanceOutputBoundary presenter, CurrentUserInterface currentUser,
            Clock clock) {
        this.dataAccess = dataAccess;
        this.presenter = presenter;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    /** Lists all players and current statuses only for the event's assigned coach. */
    @Override
    public void loadRoster(String eventId) {
        if (eventId == null || eventId.isBlank()) {
            presenter.prepareFailView("Choose an event.");
            return;
        }
        try {
            final User actor = dataAccess.get(currentUser.getCurrentUsername());
            final Event event = dataAccess.getEvent(eventId);
            final Team team = event == null ? null : dataAccess.getTeam(event.getTeamId());
            if (actor == null || actor.getRole() != Role.COACH || team == null
                    || !actor.getUsername().equals(team.getCoachUsername())) {
                presenter.prepareFailView("Only the event team's coach can load this roster.");
                return;
            }
            if (event.isCancelled()) {
                presenter.prepareFailView("Cannot load attendance for a cancelled event.");
                return;
            }
            if (!AttendanceEventPolicy.hasStarted(event, LocalDateTime.now(clock))) {
                presenter.prepareFailView("Attendance is only available once the event has started.");
                return;
            }
            final Map<String, AttendanceRecord.Status> previous = new HashMap<>();
            final Map<String, String> savedNotes = new HashMap<>();
            for (AttendanceRecord record : dataAccess.getAttendanceFor(eventId)) {
                previous.put(record.getPlayerUsername(), record.getStatus());
                savedNotes.put(record.getPlayerUsername(),
                        record.getStatsNotes() == null ? "" : record.getStatsNotes());
            }
            final Map<String, AttendanceRecord.Status> roster = new LinkedHashMap<>();
            final Map<String, String> notes = new LinkedHashMap<>();
            for (String player : team.getPlayerUsernames()) {
                roster.put(player, previous.get(player));
                notes.put(player, savedNotes.getOrDefault(player, ""));
            }
            presenter.prepareRosterView(new RecordAttendanceRosterData(roster, notes));
        }
        catch (IllegalStateException | UncheckedIOException ex) {
            presenter.prepareFailView("Could not load roster: " + ex.getMessage());
        }
    }

    @Override
    public void execute(RecordAttendanceInputData data) {
        if (data == null || data.getEventId() == null || data.getEventId().isBlank()
                || data.getStatuses() == null) {
            presenter.prepareFailView("Select an event and mark every player.");
            return;
        }
        if (currentUser.getCurrentUsername() == null || currentUser.getCurrentUsername().isBlank()) {
            presenter.prepareFailView("Sign in as a coach to record attendance.");
            return;
        }
        try {
            final User actor = dataAccess.get(currentUser.getCurrentUsername());
            if (actor == null || actor.getRole() != Role.COACH) {
                presenter.prepareFailView("Only a coach can record attendance.");
                return;
            }
            final Event event = dataAccess.getEvent(data.getEventId());
            if (event == null) {
                presenter.prepareFailView("Event not found.");
                return;
            }
            if (event.isCancelled()) {
                presenter.prepareFailView("Cannot record attendance for a cancelled event.");
                return;
            }
            final Team team = dataAccess.getTeam(event.getTeamId());
            if (team == null || !currentUser.getCurrentUsername().equals(team.getCoachUsername())) {
                presenter.prepareFailView("Only the event team's coach can record attendance.");
                return;
            }
            if (!AttendanceEventPolicy.hasStarted(event, LocalDateTime.now(clock))) {
                presenter.prepareFailView("Attendance is only available once the event has started.");
                return;
            }
            final List<String> players = team.getPlayerUsernames();
            final Map<String, AttendanceRecord.Status> statuses = data.getStatuses();
            final Map<String, String> notes = data.getNotes();
            final Set<String> expected = new HashSet<>(players);
            if (notes != null && !notes.keySet().equals(expected)) {
                presenter.prepareFailView("Submit notes for exactly the event's roster players.");
                return;
            }
            if (expected.size() != players.size() || !statuses.keySet().equals(expected)) {
                presenter.prepareFailView("Mark each roster player exactly once, and no outsiders.");
                return;
            }
            final List<AttendanceRecord> records = new ArrayList<>();
            final Map<String, AttendanceRecord> oldRecords = new HashMap<>();
            for (AttendanceRecord old : dataAccess.getAttendanceFor(event.getEventId())) {
                oldRecords.put(old.getPlayerUsername(), old);
            }
            for (String player : players) {
                final AttendanceRecord.Status status = statuses.get(player);
                if (status == null) {
                    presenter.prepareFailView("Attendance status is missing for " + player + ".");
                    return;
                }
                final AttendanceRecord record = new AttendanceRecord(event.getEventId(), player, status);
                // Old clients that submit only statuses preserve their saved notes.
                // The unified form sends notes explicitly, including empty text to clear notes.
                final AttendanceRecord old = oldRecords.get(player);
                record.setStatsNotes(notes == null
                        ? (old == null ? null : old.getStatsNotes())
                        : (notes.get(player) == null ? "" : notes.get(player).trim()));
                records.add(record);
            }
            final List<AttendanceRecord> changedRecords = new ArrayList<>();
            boolean hasUnrecordedPlayers = false;

            for (AttendanceRecord record : records) {
                final AttendanceRecord old = oldRecords.get(record.getPlayerUsername());
                if (old == null) {
                    hasUnrecordedPlayers = true;
                    changedRecords.add(record);
                }
                else {
                    final String oldNote = old.getStatsNotes() == null ? "" : old.getStatsNotes();
                    final String newNote = record.getStatsNotes() == null ? "" : record.getStatsNotes();
                    if (record.getStatus() != old.getStatus()
                            || !Objects.equals(oldNote, newNote)) {
                        changedRecords.add(record);
                    }
                }
            }

            if (changedRecords.isEmpty()) {
                presenter.prepareSuccessView(new RecordAttendanceOutputData(event.getEventId(), 0));
                return;
            }

            if (changedRecords.size() == 1 && !hasUnrecordedPlayers) {
                dataAccess.updateAttendanceRecord(changedRecords.get(0));
                presenter.prepareSuccessView(new RecordAttendanceOutputData(event.getEventId(), 1));
            }
            else {
                dataAccess.saveAttendanceRoster(event.getEventId(), records);
                presenter.prepareSuccessView(new RecordAttendanceOutputData(event.getEventId(), records.size()));
            }
        }
        catch (IllegalStateException | UncheckedIOException ex) {
            presenter.prepareFailView("Could not record attendance: " + ex.getMessage());
        }
    }
}
