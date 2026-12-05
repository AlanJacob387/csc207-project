package use_case.list_available_events;

import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import entity.Event;
import entity.Role;
import entity.Team;
import entity.User;

import use_case.attendance.AttendanceEventPolicy;
import use_case.current_user.CurrentUserInterface;

/** Lists events accessible to the signed-in coach or player. */
public final class ListAvailableEventsInteractor
        implements ListAvailableEventsInputBoundary {

    private final ListAvailableEventsDataAccessInterface dao;
    private final ListAvailableEventsOutputBoundary output;
    private final CurrentUserInterface currentUser;
    private final Clock clock;

    public ListAvailableEventsInteractor(
            ListAvailableEventsDataAccessInterface dao,
            ListAvailableEventsOutputBoundary output,
            CurrentUserInterface currentUser) {
        this(dao, output, currentUser, Clock.systemDefaultZone());
    }

    public ListAvailableEventsInteractor(
            ListAvailableEventsDataAccessInterface dao,
            ListAvailableEventsOutputBoundary output,
            CurrentUserInterface currentUser,
            Clock clock) {
        this.dao = dao;
        this.output = output;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    @Override
    public void execute(Mode mode) {
        try {
            final User user =
                    dao.get(currentUser.getCurrentUsername());

            if (user == null) {
                output.prepareFailView("Sign in to see your events.");
                return;
            }

            final List<AvailableEvent> options = new ArrayList<>();
            final Map<String, Team> teams = new HashMap<>();
            final LocalDateTime now = LocalDateTime.now(clock);

            for (Event event : dao.getAllEvents()) {
                if (mode == Mode.RSVP && (event.isCancelled()
                        || event.getDateTime() == null
                        || !event.getDateTime().isAfter(now))) {
                    continue;
                }

                if (mode == Mode.ATTENDANCE && !AttendanceEventPolicy.isEligible(event, now)) {
                    continue;
                }

                final String teamId = event.getTeamId();

                if (!teams.containsKey(teamId)) {
                    teams.put(teamId, dao.getTeam(teamId));
                }

                final Team team = teams.get(teamId);

                if (team == null) {
                    continue;
                }

                final boolean coach =
                        user.getRole() == Role.COACH
                        && user.getUsername().equals(
                                team.getCoachUsername());

                final boolean player =
                        user.getRole() == Role.PLAYER
                        && team.getPlayerUsernames().contains(
                                user.getUsername());

                if (coach || (mode != Mode.ATTENDANCE && player)) {
                    options.add(new AvailableEvent(
                            event.getEventId(),
                            event.getDateTime(),
                            event.getType(),
                            team.getName(),
                            event.isCancelled()));
                }
            }

            if (mode == Mode.ATTENDANCE) {
                options.sort(Comparator.comparing(AvailableEvent::getDateTime)
                        .reversed().thenComparing(AvailableEvent::getEventId));
            }
            output.prepareSuccessView(options);
        }
        catch (IllegalStateException | UncheckedIOException ex) {
            output.prepareFailView(
                    "Could not list events: " + ex.getMessage());
        }
    }
}
