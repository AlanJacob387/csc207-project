package use_case;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import entity.Event;
import entity.Role;
import entity.Team;
import entity.User;

import use_case.current_user.CurrentUserInterface;
import use_case.list_available_events.AvailableEvent;
import use_case.list_available_events.ListAvailableEventsDataAccessInterface;
import use_case.list_available_events.ListAvailableEventsInteractor;
import use_case.list_available_events.ListAvailableEventsOutputBoundary;
import use_case.list_available_events.ListAvailableEventsInputBoundary.Mode;

class ListAvailableEventsInteractorTest {

    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-11-01T12:00:00Z"),
            ZoneOffset.UTC);

    private final Team teamA =
            new Team("a", "Team A", "Basketball", "coach1");

    private final Team teamB =
            new Team("b", "Team B", "Basketball", "coach2");

    private final Event first = event("e1", "a", 10);
    private final Event second = event("e2", "a", 11);
    private final Event other = event("e3", "b", 12);

    private final FakeStore store = new FakeStore();
    private final Output output = new Output();
    private final Current current = new Current();

    ListAvailableEventsInteractorTest() {
        teamA.addPlayer("player1");
        teamB.addPlayer("player2");
    }

    private static Event event(
            String eventId, String teamId, int day) {
        return new Event(eventId, teamId,
                Event.EventType.PRACTICE,
                LocalDateTime.of(2026, 11, day, 18, 0),
                "Gym", null);
    }

    private ListAvailableEventsInteractor interactor() {
        return new ListAvailableEventsInteractor(
                store, output, current, CLOCK);
    }

    private List<String> eventIds() {
        return output.events.stream()
                .map(AvailableEvent::getEventId)
                .toList();
    }

    @Test
    void coachSeesOnlyOwnedTeamEvents() {
        current.username = "coach1";

        interactor().execute();

        assertNull(output.error);
        assertEquals(List.of("e1", "e2"), eventIds());
    }

    @Test
    void playerSeesOnlyTheirTeamEvents() {
        current.username = "player2";

        interactor().execute();

        assertNull(output.error);
        assertEquals(List.of("e3"), eventIds());
    }

    @Test
    void parentCannotSeeCoachOrPlayerEventList() {
        current.username = "parent1";

        interactor().execute();

        assertTrue(output.events.isEmpty());
    }

    @Test
    void anonymousUserIsRejected() {
        interactor().execute();

        assertNotNull(output.error);
        assertTrue(output.events.isEmpty());
    }

    @Test
    void eachTeamIsFetchedOnlyOncePerExecution() {
        current.username = "coach1";

        final ListAvailableEventsInteractor interactor =
                interactor();

        interactor.execute();

        assertEquals(1, store.lookups.get("a"));
        assertEquals(1, store.lookups.get("b"));

        interactor.execute();

        // The cache is local to each execution.
        assertEquals(2, store.lookups.get("a"));
        assertEquals(2, store.lookups.get("b"));
    }

    @Test
    void missingTeamIsAlsoCached() {
        current.username = "coach1";

        store.events = List.of(
                event("missing1", "missing", 10),
                event("missing2", "missing", 11));

        interactor().execute();

        assertTrue(output.events.isEmpty());
        assertEquals(1, store.lookups.get("missing"));
    }

    @Test
    void rsvpListExcludesPastAndCancelledEvents() {
        current.username = "player1";

        final Event past = new Event(
                "past", "a", Event.EventType.PRACTICE,
                LocalDateTime.of(2026, 10, 31, 18, 0),
                "Gym", null);

        second.cancel();

        store.events = List.of(first, second, past, other);

        interactor().execute(true);

        assertEquals(List.of("e1"), eventIds());
    }

    @Test
    void attendanceListContainsOnlyEligibleOwnedEventsNewestFirst() {
        current.username = "coach1";
        final Event older = new Event("older", "a", Event.EventType.PRACTICE,
                LocalDateTime.of(2026, 10, 29, 18, 0), "Gym", null);
        final Event recent = new Event("recent", "a", Event.EventType.PRACTICE,
                LocalDateTime.of(2026, 10, 31, 18, 0), "Gym", null);
        final Event starting = new Event("starting", "a", Event.EventType.PRACTICE,
                LocalDateTime.now(CLOCK), "Gym", null);
        final Event cancelled = new Event("cancelled", "a", Event.EventType.PRACTICE,
                LocalDateTime.of(2026, 10, 30, 18, 0), "Gym", null);
        cancelled.cancel();
        final Event undated = new Event("undated", "a", Event.EventType.PRACTICE,
                null, "Gym", null);
        final Event foreign = new Event("foreign", "b", Event.EventType.PRACTICE,
                LocalDateTime.now(CLOCK), "Gym", null);
        final Event missingTeam = new Event("missing", "missing", Event.EventType.PRACTICE,
                LocalDateTime.now(CLOCK), "Gym", null);
        store.events = List.of(first, older, cancelled, recent, undated,
                foreign, missingTeam, starting);

        interactor().execute(Mode.ATTENDANCE);

        assertNull(output.error);
        assertEquals(List.of("starting", "recent", "older"), eventIds());
        assertEquals(1, store.lookups.get("a"));
        assertEquals(1, store.lookups.get("b"));
    }

    @Test
    void attendanceModeIsCoachOnly() {
        current.username = "player1";
        store.events = List.of(new Event("past", "a", Event.EventType.PRACTICE,
                LocalDateTime.now(CLOCK).minusDays(1), "Gym", null));
        interactor().execute(Mode.ATTENDANCE);
        assertTrue(output.events.isEmpty());
    }

    @Test
    void attendanceModeReturnsEmptyWhenNoEventsHaveStarted() {
        current.username = "coach1";
        interactor().execute(Mode.ATTENDANCE);
        assertNull(output.error);
        assertTrue(output.events.isEmpty());
    }

    private final class FakeStore
            implements ListAvailableEventsDataAccessInterface {

        List<Event> events = List.of(first, second, other);

        final Map<String, Integer> lookups = new HashMap<>();

        @Override
        public User get(String username) {
            if ("coach1".equals(username)) {
                return new User(username, "pw", username, Role.COACH);
            }

            if ("coach2".equals(username)) {
                return new User(username, "pw", username, Role.COACH);
            }

            if ("player1".equals(username)
                    || "player2".equals(username)) {
                return new User(username, "pw", username, Role.PLAYER);
            }

            if ("parent1".equals(username)) {
                return new User(username, "pw", username, Role.PARENT);
            }

            return null;
        }

        @Override
        public List<Event> getAllEvents() {
            return events;
        }

        @Override
        public Team getTeam(String teamId) {
            lookups.merge(teamId, 1, Integer::sum);

            if ("a".equals(teamId)) {
                return teamA;
            }

            if ("b".equals(teamId)) {
                return teamB;
            }

            return null;
        }
    }

    private static final class Output
            implements ListAvailableEventsOutputBoundary {

        List<AvailableEvent> events = List.of();
        String error;

        @Override
        public void prepareSuccessView(List<AvailableEvent> events) {
            this.events = events;
            error = null;
        }

        @Override
        public void prepareFailView(String message) {
            error = message;
            events = List.of();
        }
    }

    private static final class Current
            implements CurrentUserInterface {

        String username = "";

        @Override
        public String getCurrentUsername() {
            return username;
        }

        @Override
        public void setCurrentUser(User user) {
            username = user.getUsername();
        }

        @Override
        public void clearCurrentUser() {
            username = "";
        }

        @Override
        public Role getCurrentRole() {
            if (username.startsWith("coach")) {
                return Role.COACH;
            }

            if (username.startsWith("player")) {
                return Role.PLAYER;
            }

            if (username.startsWith("parent")) {
                return Role.PARENT;
            }

            return null;
        }
    }
}
