package use_case.view_attendance_history;

import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import entity.AttendanceRecord;
import entity.Event;
import entity.Role;
import entity.User;
import use_case.attendance.AttendanceEventPolicy;
import use_case.current_user.CurrentUserInterface;

public final class ViewAttendanceHistoryInteractor implements ViewAttendanceHistoryInputBoundary {
    private final ViewAttendanceHistoryDataAccessInterface dao;
    private final ViewAttendanceHistoryOutputBoundary presenter;
    private final CurrentUserInterface currentUser;
    private final Clock clock;

    public ViewAttendanceHistoryInteractor(ViewAttendanceHistoryDataAccessInterface dao,
            ViewAttendanceHistoryOutputBoundary presenter, CurrentUserInterface currentUser) {
        this(dao, presenter, currentUser, Clock.systemDefaultZone());
    }

    public ViewAttendanceHistoryInteractor(ViewAttendanceHistoryDataAccessInterface dao,
            ViewAttendanceHistoryOutputBoundary presenter, CurrentUserInterface currentUser,
            Clock clock) {
        this.dao = dao;
        this.presenter = presenter;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    @Override
    public void execute(ViewAttendanceHistoryInputData data) {
        try {
            final User user = dao.get(currentUser.getCurrentUsername());
            if (user == null || user.getRole() != Role.PLAYER) {
                presenter.prepareFailView("Sign in as a player to see attendance history.");
                return;
            }
            final List<AttendanceHistoryRow> rows = new ArrayList<>();
            final Map<String, Event> events = new HashMap<>();
            final LocalDateTime now = LocalDateTime.now(clock);
            for (AttendanceRecord record : dao.getAttendanceForPlayer(user.getUsername())) {
                final String eventId = record.getEventId();
                if (!events.containsKey(eventId)) {
                    events.put(eventId, dao.getEvent(eventId));
                }
                final Event event = events.get(eventId);
                if (AttendanceEventPolicy.isEligible(event, now)) {
                    rows.add(new AttendanceHistoryRow(event.getEventId(), event.getDateTime(),
                            event.getType().name(), record.getStatus(), record.getStatsNotes()));
                }
            }
            rows.sort(Comparator.comparing(AttendanceHistoryRow::getDate).reversed());
            presenter.prepareSuccessView(new ViewAttendanceHistoryOutputData(rows));
        }
        catch (IllegalStateException | UncheckedIOException ex) {
            presenter.prepareFailView("Cannot load history: " + ex.getMessage());
        }
    }
}
