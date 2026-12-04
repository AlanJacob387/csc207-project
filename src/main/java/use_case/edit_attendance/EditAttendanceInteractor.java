package use_case.edit_attendance;

import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDateTime;

import entity.AttendanceRecord;
import entity.Event;
import entity.Role;
import entity.Team;
import entity.User;
import use_case.attendance.AttendanceEventPolicy;
import use_case.current_user.CurrentUserInterface;

public final class EditAttendanceInteractor implements EditAttendanceInputBoundary {
    private final EditAttendanceDataAccessInterface dao;
    private final EditAttendanceOutputBoundary presenter;
    private final CurrentUserInterface session;
    private final Clock clock;

    public EditAttendanceInteractor(EditAttendanceDataAccessInterface dao,
            EditAttendanceOutputBoundary presenter, CurrentUserInterface session) {
        this(dao, presenter, session, Clock.systemDefaultZone());
    }

    public EditAttendanceInteractor(EditAttendanceDataAccessInterface dao,
            EditAttendanceOutputBoundary presenter, CurrentUserInterface session, Clock clock) {
        this.dao = dao;
        this.presenter = presenter;
        this.session = session;
        this.clock = clock;
    }

    @Override
    public void execute(EditAttendanceInputData data) {
        if (data == null || data.getEventId() == null || data.getEventId().isBlank()
                || data.getPlayerUsername() == null || data.getPlayerUsername().isBlank()
                || data.getStatus() == null) {
            presenter.prepareFailView("Select an existing event, player and status.");
            return;
        }
        try {
            final User user = dao.get(session.getCurrentUsername());
            final Event event = dao.getEvent(data.getEventId());
            final Team team = event == null ? null : dao.getTeam(event.getTeamId());
            if (user == null || user.getRole() != Role.COACH || team == null
                    || !user.getUsername().equals(team.getCoachUsername())) {
                presenter.prepareFailView("Only this team's coach may edit attendance.");
                return;
            }
            if (event.isCancelled()) {
                presenter.prepareFailView("Cannot edit attendance for a cancelled event.");
                return;
            }
            if (!AttendanceEventPolicy.hasStarted(event, LocalDateTime.now(clock))) {
                presenter.prepareFailView("Attendance is only available once the event has started.");
                return;
            }
            if (!team.getPlayerUsernames().contains(data.getPlayerUsername())) {
                presenter.prepareFailView("Player is not on this team.");
                return;
            }
            final AttendanceRecord old = dao.getAttendanceRecord(data.getEventId(), data.getPlayerUsername());
            if (old == null) {
                presenter.prepareFailView("No existing attendance record to edit.");
                return;
            }
            final AttendanceRecord updated = new AttendanceRecord(
                    data.getEventId(), data.getPlayerUsername(), data.getStatus());
            // Null means the caller did not edit notes; an empty string explicitly clears them.
            updated.setStatsNotes(data.getNotes() == null ? old.getStatsNotes() : data.getNotes().trim());
            dao.updateAttendanceRecord(updated);
            presenter.prepareSuccessView(new EditAttendanceOutputData("Attendance updated."));
        }
        catch (IllegalStateException | UncheckedIOException ex) {
            presenter.prepareFailView("Could not update attendance: " + ex.getMessage());
        }
    }
}
