
package use_case;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import entity.Event;
import entity.Role;
import entity.User;
import use_case.create_event.CreateEventDataAccessInterface;
import use_case.create_event.CreateEventInputData;
import use_case.create_event.CreateEventInteractor;
import use_case.create_event.CreateEventOutputBoundary;
import use_case.create_event.CreateEventOutputData;
import use_case.current_user.CurrentUserInterface;

/** Assigned C1's prerequisite: existing create_event happy/failure tests. */
public final class CreateEventAssignedTests {
    private Event saved;
    private String error;

    private final CurrentUserInterface currentUser = new CurrentUserInterface() {
        private String username = "coach";
        private Role role = Role.COACH;

        @Override
        public String getCurrentUsername() {
            return username;
        }

        @Override
        public Role getCurrentRole() {
            return role;
        }

        @Override
        public void setCurrentUser(User user) {
            username = user.getUsername();
            role = user.getRole();
        }

        @Override
        public void clearCurrentUser() {
            username = "";
            role = null;
        }
    };

    private final CreateEventDataAccessInterface dataAccess =
            new CreateEventDataAccessInterface() {
        @Override
        public boolean teamExists(String teamId) {
            return "team".equals(teamId);
        }

        @Override
        public void saveEvent(Event event) {
            saved = event;
        }

        @Override
        public String getCoachUsername(String teamId) {
            return teamExists(teamId) ? "coach" : null;
        }

        @Override
        public boolean canManageEvent(String username, String teamId) {
            return username != null
                    && username.equals(getCoachUsername(teamId));
        }

        @Override
        public boolean hasActiveEvent(String teamId, Event.EventType type,
                                      LocalDateTime dateTime) {
            return false;
        }
    };

    private final CreateEventOutputBoundary output =
            new CreateEventOutputBoundary() {
        @Override
        public void prepareSuccessView(CreateEventOutputData data) {
            error = null;
        }

        @Override
        public void prepareFailView(String message) {
            error = message;
        }
    };

    @Test
    void createsValidFuturePractice() {
        new CreateEventInteractor(dataAccess, output, currentUser)
                .execute(new CreateEventInputData("team", "PRACTICE",
                        LocalDateTime.now().plusDays(10), "Gym", null));
        assertNotNull(saved);
        assertEquals("team", saved.getTeamId());
        assertNull(error);
    }

    @Test
    void rejectsMissingTeam() {
        new CreateEventInteractor(dataAccess, output, currentUser)
                .execute(new CreateEventInputData("missing", "PRACTICE",
                        LocalDateTime.now().plusDays(10), "Gym", null));
        assertNull(saved);
        assertNotNull(error);
    }

    @Test
    void rejectsPastDate() {
        new CreateEventInteractor(dataAccess, output, currentUser)
                .execute(new CreateEventInputData("team", "GAME",
                        LocalDateTime.now().minusDays(2), "Gym", "Visitors"));
        assertNull(saved);
        assertNotNull(error);
    }

    @Test
    void rejectsBlankLocation() {
        new CreateEventInteractor(dataAccess, output, currentUser)
                .execute(new CreateEventInputData("team", "GAME",
                        LocalDateTime.now().plusDays(10), " ", "Visitors"));
        assertNull(saved);
        assertNotNull(error);
    }

    @Test
    void rejectsUnknownEventType() {
        new CreateEventInteractor(dataAccess, output, currentUser)
                .execute(new CreateEventInputData("team", "INVALID",
                        LocalDateTime.now().plusDays(10), "Gym", null));
        assertNull(saved);
        assertNotNull(error);
    }
}
