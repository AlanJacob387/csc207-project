package view;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import data_access.FileAppDataAccessObject;
import entity.Role;
import entity.Team;
import entity.UserFactory;
import interface_adapter.Session;
import interface_adapter.create_event.CreateEventController;
import interface_adapter.create_event.CreateEventPresenter;
import interface_adapter.create_event.CreateEventViewModel;
import use_case.create_event.CreateEventInteractor;

/**
 * Regression tests for the New Event page.
 *
 * The page is created once and reused across sessions, so it must never carry
 * one coach's draft into the next user's session, and a successful create must
 * not leave the form ready to schedule the same event a second time.
 */
public class CreateEventViewTest {

    private static final String PASSWORD = "password1";
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String NEXT_WEEK =
            LocalDate.now().plusDays(7).atTime(18, 0).format(FORMAT);
    private static final String VENUE = "100 Queen St W, Toronto";

    private final UserFactory userFactory = new UserFactory();

    /** A store with two coaches, each coaching their own team. */
    private FileAppDataAccessObject storeWithTwoCoaches(Path folder) {
        final FileAppDataAccessObject store =
                new FileAppDataAccessObject(folder.resolve("app-data.json"));
        store.save(userFactory.create("alice", PASSWORD, "Alice", Role.COACH));
        store.save(userFactory.create("bob", PASSWORD, "Bob", Role.COACH));
        store.saveTeam(new Team("t-alice", "Alice's Team", "Soccer", "alice"));
        store.saveTeam(new Team("t-bob", "Bob's Team", "Soccer", "bob"));
        return store;
    }

    /** The page wired to the real Create Event use case over the given store. */
    private CreateEventView wiredView(FileAppDataAccessObject store, CreateEventViewModel viewModel,
                                      Session session) {
        return new CreateEventView(new CreateEventController(
                new CreateEventInteractor(store, new CreateEventPresenter(viewModel), session)),
                viewModel, session);
    }

    private void signIn(Session session, String username) {
        session.setCurrentUser(userFactory.create(username, PASSWORD, username, Role.COACH));
    }

    private void switchUser(Session session, String username) {
        session.clearCurrentUser();
        signIn(session, username);
    }

    @Test
    void aDraftTypedByOneCoachIsGoneAfterSwitchingToAnother() {
        final Session session = new Session();
        final CreateEventView view = new CreateEventView(
                new CreateEventController(inputData -> { }), new CreateEventViewModel(), session);

        signIn(session, "alice");
        view.typeDraft("t-alice", "GAME", NEXT_WEEK, VENUE, "Rivals");
        switchUser(session, "bob");

        final String[] draft = view.typedDraft();
        assertArrayEquals(new String[] {"", "PRACTICE"}, new String[] {draft[0], draft[1]});
        assertFalse(NEXT_WEEK.equals(draft[2]));
        assertArrayEquals(new String[] {"", ""}, new String[] {draft[3], draft[4]});
    }

    @Test
    void pressingCreateAfterAUserSwitchSavesNothingAndShowsARefusal(@TempDir Path folder) {
        final FileAppDataAccessObject store = storeWithTwoCoaches(folder);
        final Session session = new Session();
        final CreateEventViewModel viewModel = new CreateEventViewModel();
        final CreateEventView view = wiredView(store, viewModel, session);

        signIn(session, "alice");
        view.typeDraft("t-alice", "PRACTICE", NEXT_WEEK, VENUE, "");
        switchUser(session, "bob");

        view.onCreate();

        assertTrue(store.getAllEvents().isEmpty());
        assertFalse(viewModel.getErrorMessage().isEmpty());
        assertEquals(viewModel.getErrorMessage(), view.status());
    }

    @Test
    void aSuccessMessageDoesNotSurviveTheSessionChange() {
        final Session session = new Session();
        final CreateEventViewModel viewModel = new CreateEventViewModel();
        final CreateEventView view = new CreateEventView(
                new CreateEventController(inputData -> { }), viewModel, session);
        viewModel.setSuccessMessage("Event created.");
        assertEquals("Event created.", view.status());

        session.clearCurrentUser();

        assertEquals("", viewModel.getSuccessMessage());
        assertEquals(" ", view.status());
    }

    @Test
    void afterOneSuccessfulCreatePressingCreateAgainSavesNoSecondEvent(@TempDir Path folder) {
        final FileAppDataAccessObject store = storeWithTwoCoaches(folder);
        final Session session = new Session();
        final CreateEventViewModel viewModel = new CreateEventViewModel();
        final CreateEventView view = wiredView(store, viewModel, session);

        signIn(session, "alice");
        view.typeDraft("t-alice", "GAME", NEXT_WEEK, VENUE, "Rivals");
        view.onCreate();

        assertEquals(1, store.getAllEvents().size());
        assertEquals("Event created.", view.status());
        // The team and type stay for the next event; the details are cleared.
        final String[] draft = view.typedDraft();
        assertEquals("t-alice", draft[0]);
        assertEquals("GAME", draft[1]);
        assertEquals("", draft[3]);
        assertEquals("", draft[4]);

        view.onCreate();

        assertEquals(1, store.getAllEvents().size());
        assertEquals("Location is required.", viewModel.getErrorMessage());
    }

    @Test
    void firingTheCreateActionTwiceInARowSavesOnlyOneEvent(@TempDir Path folder) {
        final FileAppDataAccessObject store = storeWithTwoCoaches(folder);
        final Session session = new Session();
        final CreateEventView view = wiredView(store, new CreateEventViewModel(), session);

        signIn(session, "alice");
        view.typeDraft("t-alice", "PRACTICE", NEXT_WEEK, VENUE, "");
        view.onCreate();
        view.onCreate();

        assertEquals(1, store.getAllEvents().size());
    }

    @Test
    void aPressThatArrivesWhileACreateIsRunningIsIgnored() {
        final Session session = new Session();
        final CreateEventViewModel viewModel = new CreateEventViewModel();
        final int[] calls = {0};
        final CreateEventView[] holder = new CreateEventView[1];
        // A use case that is pressed again before it has finished, the way a
        // second click lands while the first save is still running.
        final CreateEventView view = new CreateEventView(new CreateEventController(inputData -> {
            calls[0]++;
            holder[0].onCreate();
            viewModel.setSuccessMessage("Event created.");
        }), viewModel, session);
        holder[0] = view;

        signIn(session, "alice");
        view.typeDraft("t-alice", "PRACTICE", NEXT_WEEK, VENUE, "");
        view.onCreate();

        assertEquals(1, calls[0]);
        assertTrue(view.canCreate());
    }

    @Test
    void aRefusedCreateKeepsTheDraftAndReenablesTheButton(@TempDir Path folder) {
        final FileAppDataAccessObject store = storeWithTwoCoaches(folder);
        final Session session = new Session();
        final CreateEventView view = wiredView(store, new CreateEventViewModel(), session);

        signIn(session, "bob");
        view.typeDraft("t-alice", "PRACTICE", NEXT_WEEK, VENUE, "");
        view.onCreate();

        assertTrue(store.getAllEvents().isEmpty());
        assertEquals("Only the team's coach can create events for this team.", view.status());
        assertArrayEquals(new String[] {"t-alice", "PRACTICE", NEXT_WEEK, VENUE, ""},
                view.typedDraft());
        assertTrue(view.canCreate());
    }

    @Test
    void anUnreadableDateIsRefusedAndTheButtonStaysUsable() {
        final Session session = new Session();
        final int[] calls = {0};
        final CreateEventView view = new CreateEventView(
                new CreateEventController(inputData -> calls[0]++), new CreateEventViewModel(), session);

        view.typeDraft("t-alice", "PRACTICE", "next tuesday", VENUE, "");
        view.onCreate();

        assertEquals(0, calls[0]);
        assertEquals("Invalid date/time format.", view.status());
        assertTrue(view.canCreate());
    }

    @Test
    void theSuggestedDateIsInTheFuture() {
        final CreateEventView view = new CreateEventView(
                new CreateEventController(inputData -> { }), new CreateEventViewModel(), new Session());

        final LocalDateTime suggested = LocalDateTime.parse(view.typedDraft()[2], FORMAT);

        assertTrue(suggested.isAfter(LocalDateTime.now()));
    }
}
