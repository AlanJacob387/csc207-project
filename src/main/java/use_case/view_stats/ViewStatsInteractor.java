package use_case.view_stats;

import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import entity.AttendanceRecord;
import entity.Event;
import entity.Role;
import entity.User;
import use_case.attendance.AttendanceEventPolicy;
import use_case.current_user.CurrentUserInterface;

public final class ViewStatsInteractor implements ViewStatsInputBoundary {
    private final ViewStatsDataAccessInterface dao;
    private final ViewStatsOutputBoundary presenter;
    private final CurrentUserInterface session;
    private final Clock clock;

    public ViewStatsInteractor(ViewStatsDataAccessInterface dao, ViewStatsOutputBoundary presenter,
            CurrentUserInterface session) {
        this(dao, presenter, session, Clock.systemDefaultZone());
    }

    public ViewStatsInteractor(ViewStatsDataAccessInterface dao, ViewStatsOutputBoundary presenter,
            CurrentUserInterface session, Clock clock) {
        this.dao = dao;
        this.presenter = presenter;
        this.session = session;
        this.clock = clock;
    }

    @Override
    public void execute(ViewStatsInputData input) {
        try {
            final User user = dao.get(session.getCurrentUsername());
            if (user == null || user.getRole() != Role.PLAYER) {
                presenter.prepareFailView("Sign in as a player to see your stats.");
                return;
            }
            int present = 0, absent = 0, excused = 0;
            final LocalDateTime now = LocalDateTime.now(clock);
            final Map<String, Event> events = new HashMap<>();
            for (AttendanceRecord record : dao.getAttendanceForPlayer(user.getUsername())) {
                final String eventId = record.getEventId();
                if (!events.containsKey(eventId)) {
                    events.put(eventId, dao.getEvent(eventId));
                }
                if (!AttendanceEventPolicy.isEligible(events.get(eventId), now)) {
                    continue;
                }
                switch (record.getStatus()) {
                    case PRESENT -> present++;
                    case ABSENT -> absent++;
                    case EXCUSED -> excused++;
                    default -> throw new IllegalStateException("Unexpected attendance status");
                }
            }
            final int total = present + absent;
            final double attendanceRate = total == 0 ? 0.0 : (double) present / total;
            presenter.prepareSuccessView(new ViewStatsOutputData(present, absent, excused, attendanceRate));
        }
        catch (IllegalStateException | UncheckedIOException ex) {
            presenter.prepareFailView("Could not load stats: " + ex.getMessage());
        }
    }
}
