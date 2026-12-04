package view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.awt.Component;
import java.awt.Container;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import entity.AttendanceRecord;
import entity.Event;
import entity.Team;
import entity.Role;
import entity.RsvpRecord;
import entity.User;
import interface_adapter.Session;
import interface_adapter.edit_attendance.EditAttendanceController;
import interface_adapter.edit_attendance.EditAttendanceViewModel;
import interface_adapter.list_available_events.EventOption;
import interface_adapter.list_available_events.ListAvailableEventsController;
import interface_adapter.list_available_events.ListAvailableEventsPresenter;
import interface_adapter.list_available_events.ListAvailableEventsViewModel;
import interface_adapter.record_attendance.RecordAttendanceController;
import interface_adapter.record_attendance.RecordAttendanceViewModel;
import interface_adapter.rsvp.RsvpController;
import interface_adapter.rsvp.RsvpPresenter;
import interface_adapter.rsvp.RsvpViewModel;
import interface_adapter.view_attendance_history.ViewAttendanceHistoryController;
import interface_adapter.view_attendance_history.ViewAttendanceHistoryViewModel;
import interface_adapter.view_stats.ViewStatsController;
import interface_adapter.view_stats.ViewStatsViewModel;
import use_case.list_available_events.ListAvailableEventsDataAccessInterface;
import use_case.list_available_events.ListAvailableEventsInteractor;
import use_case.record_attendance.RecordAttendanceInputBoundary;
import use_case.record_attendance.RecordAttendanceInputData;
import use_case.rsvp.RsvpInputData;
import use_case.rsvp.RsvpOutputData;
import use_case.view_attendance_history.AttendanceHistoryRow;

/** Headless Swing interaction tests for the L2 pages. */
class L2ViewTest {
    @Test
    void attendanceFormSubmitsThroughRecordController() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final Session session = new Session();
            session.setCurrentUser(new User("coach1", "pw", "Coach", Role.COACH));
            final RecordAttendanceViewModel recordModel = new RecordAttendanceViewModel();
            final ListAvailableEventsViewModel eventModel = new ListAvailableEventsViewModel();
            final AtomicReference<RecordAttendanceInputData> received = new AtomicReference<>();
            final RecordAttendanceInputBoundary boundary = new RecordAttendanceInputBoundary() {
                @Override
                public void execute(RecordAttendanceInputData data) { received.set(data); }
                @Override
                public void loadRoster(String eventId) {
                    final Map<String, AttendanceRecord.Status> roster = new LinkedHashMap<>();
                    roster.put("p1", AttendanceRecord.Status.ABSENT);
                    recordModel.setRoster(roster, Map.of("p1", ""));
                }
            };
            final RecordAttendanceView view = new RecordAttendanceView(
                    new RecordAttendanceController(boundary), recordModel,
                    new EditAttendanceController(data -> fail("View must not choose edit path")),
                    new EditAttendanceViewModel(), session,
                    new ListAvailableEventsController(mode -> { }), eventModel);
            assertFalse(button(view, "Save attendance").isEnabled());
            eventModel.setEvents(List.of(new EventOption("e1", "Practice")));
            final JComboBox<?> status = findCombo(view, AttendanceRecord.Status.PRESENT);
            status.setSelectedItem(AttendanceRecord.Status.PRESENT);
            components(view, JTextArea.class).get(0).setText("Two assists");
            assertTrue(button(view, "Save attendance").isEnabled());
            button(view, "Save attendance").doClick();
            assertNotNull(received.get());
            assertEquals("e1", received.get().getEventId());
            assertEquals(AttendanceRecord.Status.PRESENT, received.get().getStatuses().get("p1"));
            assertEquals("Two assists", received.get().getNotes().get("p1"));
        });
    }

    @Test
    void attendanceInitiallySelectsNewestEligibleEvent() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final Session session = new Session();
            final User coach = new User("coach1", "pw", "Coach", Role.COACH);
            session.setCurrentUser(coach);
            final Clock clock = Clock.fixed(Instant.parse("2026-12-04T12:00:00Z"), ZoneOffset.UTC);
            final LocalDateTime now = LocalDateTime.now(clock);
            final Team team = new Team("team", "Demo Team", "Basketball", "coach1");
            final Event older = new Event("older", "team", Event.EventType.PRACTICE,
                    now.minusDays(3), "Gym", null);
            final Event latest = new Event("latest", "team", Event.EventType.PRACTICE,
                    now.minusDays(1), "Gym", null);
            final Event future = new Event("future", "team", Event.EventType.PRACTICE,
                    now.plusDays(1), "Gym", null);
            final Event cancelled = new Event("cancelled", "team", Event.EventType.PRACTICE,
                    now.minusHours(1), "Gym", null);
            cancelled.cancel();
            final ListAvailableEventsDataAccessInterface store = new ListAvailableEventsDataAccessInterface() {
                @Override
                public User get(String username) { return coach; }
                @Override
                public List<Event> getAllEvents() { return List.of(future, older, cancelled, latest); }
                @Override
                public Team getTeam(String teamId) { return team; }
            };
            final ListAvailableEventsViewModel eventModel = new ListAvailableEventsViewModel();
            final ListAvailableEventsController listController = new ListAvailableEventsController(
                    new ListAvailableEventsInteractor(store, new ListAvailableEventsPresenter(eventModel),
                            session, clock));
            final RecordAttendanceViewModel recordModel = new RecordAttendanceViewModel();
            final List<String> loaded = new ArrayList<>();
            final RecordAttendanceInputBoundary record = new RecordAttendanceInputBoundary() {
                @Override
                public void execute(RecordAttendanceInputData data) { fail("Unexpected save"); }
                @Override
                public void loadRoster(String eventId) { loaded.add(eventId); }
            };
            final RecordAttendanceView view = new RecordAttendanceView(
                    new RecordAttendanceController(record), recordModel,
                    new EditAttendanceController(data -> fail("Unexpected edit")),
                    new EditAttendanceViewModel(), session, listController, eventModel);

            // Use the same controller entry point as the page's showing listener.
            listController.executeForAttendance();

            final JComboBox<?> selector = components(view, JComboBox.class).get(0);
            assertEquals(2, selector.getItemCount());
            assertEquals("latest", ((EventOption) selector.getSelectedItem()).getEventId());
            assertEquals("older", ((EventOption) selector.getItemAt(1)).getEventId());
            assertEquals(List.of("latest"), loaded);

            selector.setSelectedIndex(1);
            listController.executeForAttendance();
            assertEquals("older", ((EventOption) selector.getSelectedItem()).getEventId());
        });
    }

    @Test
    void emptyAttendanceListDoesNotLoadRosterOrEnableSave() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final Session session = new Session();
            session.setCurrentUser(new User("coach1", "pw", "Coach", Role.COACH));
            final ListAvailableEventsViewModel eventModel = new ListAvailableEventsViewModel();
            final RecordAttendanceInputBoundary record = new RecordAttendanceInputBoundary() {
                @Override
                public void execute(RecordAttendanceInputData data) { fail("Unexpected save"); }
                @Override
                public void loadRoster(String eventId) { fail("Unexpected roster load"); }
            };
            final RecordAttendanceView view = new RecordAttendanceView(
                    new RecordAttendanceController(record), new RecordAttendanceViewModel(),
                    new EditAttendanceController(data -> fail("Unexpected edit")),
                    new EditAttendanceViewModel(), session,
                    new ListAvailableEventsController(mode -> { }), eventModel);
            eventModel.setEvents(List.of());
            assertFalse(components(view, JComboBox.class).get(0).isEnabled());
            assertFalse(button(view, "Save attendance").isEnabled());
            assertTrue(hasVisibleLabel(view,
                    "No started, non-cancelled team events available for attendance."));
        });
    }

    @Test
    void playerRsvpRequiresExplicitResponse() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final RsvpFixture fixture = new RsvpFixture(Role.PLAYER);
            fixture.selectEvent();
            assertEquals(1, fixture.received.size());
            assertNull(fixture.received.get(0).getResponse());
            final JComboBox<?> response = fixture.response();
            assertEquals(-1, response.getSelectedIndex());
            fixture.submit().doClick();
            assertEquals(1, fixture.received.size());
            response.setSelectedItem(RsvpRecord.Response.NO);
            fixture.submit().doClick();
            assertEquals(2, fixture.received.size());
            assertEquals("e1", fixture.received.get(1).getEventId());
            assertEquals(RsvpRecord.Response.NO, fixture.received.get(1).getResponse());
        });
    }

    @Test
    void playerSeesSavedRsvpInResponseArea() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final RsvpFixture fixture = new RsvpFixture(Role.PLAYER);
            fixture.selectEvent();
            fixture.saved(RsvpRecord.Response.YES);
            assertTrue(hasVisibleLabel(fixture.view, "Attending (Yes)"));
            assertEquals(RsvpRecord.Response.YES, fixture.response().getSelectedItem());
            assertTrue(components(fixture.view, JTextArea.class).isEmpty());
            fixture.response().setSelectedItem(RsvpRecord.Response.NO);
            fixture.submit().doClick();
            assertEquals(2, fixture.received.size());
            assertEquals(RsvpRecord.Response.NO, fixture.received.get(1).getResponse());
            // The saved label changes only when the presenter reports a successful write.
            assertTrue(hasVisibleLabel(fixture.view, "Attending (Yes)"));
            fixture.presenter.prepareSuccessView(new RsvpOutputData("RSVP saved.",
                    List.of(new RsvpOutputData.ResponseRow("p1", RsvpRecord.Response.NO))));
            assertTrue(hasVisibleLabel(fixture.view, "Not attending (No)"));
            assertEquals(RsvpRecord.Response.NO, fixture.response().getSelectedItem());
        });
    }

    @Test
    void coachCannotSeeRsvpSubmissionControls() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final RsvpFixture fixture = new RsvpFixture(Role.COACH);
            fixture.selectEvent();
            assertFalse(visibleWithin(fixture.submit(), fixture.view));
            assertFalse(fixture.submit().isEnabled());
            assertEquals(1, fixture.received.size());
            assertNull(fixture.received.get(0).getResponse());
        });
    }

    @Test
    void changingSessionClearsRsvpSelection() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final RsvpFixture fixture = new RsvpFixture(Role.PLAYER);
            fixture.selectEvent();
            fixture.saved(RsvpRecord.Response.YES);
            fixture.session.clearCurrentUser();
            fixture.session.setCurrentUser(new User("p2", "pw", "Player Two", Role.PLAYER));
            assertEquals(-1, fixture.response().getSelectedIndex());
            assertFalse(fixture.submit().isEnabled());
            assertFalse(hasVisibleLabel(fixture.view, "Attending (Yes)"));
            assertTrue(hasVisibleLabel(fixture.view, "No event selected"));
        });
    }

    @Test
    void statsViewDisplaysNonEditableHistory() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final Session session = new Session();
            session.setCurrentUser(new User("p1", "pw", "Player", Role.PLAYER));
            final ViewAttendanceHistoryViewModel history = new ViewAttendanceHistoryViewModel();
            final ViewStatsViewModel stats = new ViewStatsViewModel();
            final MyStatsView view = new MyStatsView(
                    new ViewAttendanceHistoryController(data -> { }), history,
                    new ViewStatsController(data -> { }), stats, session);
            final LocalDateTime date = LocalDateTime.of(2026, 11, 10, 18, 0);
            history.setRows(List.of(new AttendanceHistoryRow("internal-event-id", date,
                    "PRACTICE", AttendanceRecord.Status.PRESENT, "Two assists")));
            final JTable table = components(view, JTable.class).get(0);
            assertEquals(1, table.getRowCount());
            assertEquals(4, table.getColumnCount());
            assertEquals("Date & time", table.getColumnName(0));
            assertEquals(date, table.getValueAt(0, 0));
            assertEquals("Two assists", table.getValueAt(0, 3));
            for (int column = 0; column < table.getColumnCount(); column++) {
                assertFalse(table.isCellEditable(0, column));
                assertFalse(String.valueOf(table.getValueAt(0, column)).contains("internal-event-id"));
            }
            assertEquals("Nov 10, 2026 at 6:00 PM", renderedText(table, 0, 0));
            assertEquals("Practice", renderedText(table, 0, 1));
            assertEquals("Present", renderedText(table, 0, 2));
            session.clearCurrentUser();
            assertEquals(0, table.getRowCount());
        });
    }

    @Test
    void refreshRequestsBothHistoryAndStats() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final Session session = new Session();
            session.setCurrentUser(new User("p1", "pw", "Player", Role.PLAYER));
            final AtomicInteger historyCalls = new AtomicInteger();
            final AtomicInteger statsCalls = new AtomicInteger();
            final MyStatsView view = new MyStatsView(
                    new ViewAttendanceHistoryController(data -> historyCalls.incrementAndGet()),
                    new ViewAttendanceHistoryViewModel(),
                    new ViewStatsController(data -> statsCalls.incrementAndGet()),
                    new ViewStatsViewModel(), session);
            button(view, "Refresh history and stats").doClick();
            assertEquals(1, historyCalls.get());
            assertEquals(1, statsCalls.get());
        });
    }

    @Test
    void emptyUpcomingListDisablesRsvpSubmission() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final RsvpFixture fixture = new RsvpFixture(Role.PLAYER);
            fixture.eventModel.setEvents(List.of());
            assertFalse(fixture.submit().isEnabled());
            assertFalse(fixture.response().isEnabled());
            assertTrue(hasVisibleLabel(fixture.view, "No upcoming events available for RSVP."));
            assertTrue(fixture.received.isEmpty());
        });
    }

    @Test
    void coachResponseTableShowsNonRespondersAndLegacyAnswers() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final RsvpFixture fixture = new RsvpFixture(Role.COACH);
            fixture.selectEvent();
            fixture.presenter.prepareSuccessView(new RsvpOutputData("Team RSVP responses", List.of(
                    new RsvpOutputData.ResponseRow("p1", RsvpRecord.Response.YES),
                    new RsvpOutputData.ResponseRow("p2", null),
                    new RsvpOutputData.ResponseRow("p3", RsvpRecord.Response.MAYBE))));
            final JTable table = components(fixture.view, JTable.class).get(0);
            assertEquals(3, table.getRowCount());
            assertEquals("p2", table.getValueAt(1, 0));
            assertEquals("Attending (Yes)", renderedText(table, 0, 1));
            assertEquals("Not responded", renderedText(table, 1, 1));
            assertEquals("Maybe (legacy)", renderedText(table, 2, 1));
            assertFalse(table.isCellEditable(0, 1));
            assertTrue(visibleWithin(table, fixture.view));
            fixture.session.clearCurrentUser();
            assertEquals(0, table.getRowCount());
        });
    }

    @Test
    void legacyMaybeIsDisplayedButCannotBeSubmitted() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final RsvpFixture fixture = new RsvpFixture(Role.PLAYER);
            fixture.selectEvent();
            fixture.saved(RsvpRecord.Response.MAYBE);
            assertTrue(hasVisibleLabel(fixture.view, "Maybe (legacy)"));
            assertEquals(-1, fixture.response().getSelectedIndex());
            assertEquals(2, fixture.response().getItemCount());
            fixture.submit().doClick();
            assertEquals(1, fixture.received.size());
        });
    }

    @Test
    void failedRsvpSavePreservesPreviouslyLoadedAnswer() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final RsvpFixture fixture = new RsvpFixture(Role.PLAYER);
            fixture.selectEvent();
            fixture.saved(RsvpRecord.Response.YES);
            fixture.response().setSelectedItem(RsvpRecord.Response.NO);
            fixture.submit().doClick();
            fixture.presenter.prepareFailView("Could not save RSVP.");
            assertTrue(hasVisibleLabel(fixture.view, "Attending (Yes)"));
            assertTrue(hasVisibleLabel(fixture.view, "Could not save RSVP."));
            assertEquals(RsvpRecord.Response.NO, fixture.response().getSelectedItem());
        });
    }

    @Test
    void switchingEventDoesNotReusePreviousSavedResponse() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final RsvpFixture fixture = new RsvpFixture(Role.PLAYER);
            fixture.selectEvent();
            fixture.saved(RsvpRecord.Response.YES);
            fixture.eventModel.setEvents(List.of(new EventOption("e2", "Another practice")));
            assertEquals("e2", fixture.received.get(fixture.received.size() - 1).getEventId());
            assertEquals(-1, fixture.response().getSelectedIndex());
            assertFalse(hasVisibleLabel(fixture.view, "Attending (Yes)"));
            fixture.saved(null);
            assertTrue(hasVisibleLabel(fixture.view, "Not responded"));
            assertEquals(-1, fixture.response().getSelectedIndex());
        });
    }

    @Test
    void historyDatesSortChronologicallyRatherThanAsDisplayStrings() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final Session session = new Session();
            session.setCurrentUser(new User("p1", "pw", "Player", Role.PLAYER));
            final ViewAttendanceHistoryViewModel history = new ViewAttendanceHistoryViewModel();
            final MyStatsView view = new MyStatsView(new ViewAttendanceHistoryController(data -> { }),
                    history, new ViewStatsController(data -> { }), new ViewStatsViewModel(), session);
            final LocalDateTime first = LocalDateTime.of(2026, 11, 30, 18, 0);
            final LocalDateTime second = LocalDateTime.of(2026, 12, 1, 18, 0);
            history.setRows(List.of(new AttendanceHistoryRow("second", second, "PRACTICE",
                            AttendanceRecord.Status.PRESENT, ""),
                    new AttendanceHistoryRow("first", first, "PRACTICE",
                            AttendanceRecord.Status.PRESENT, "")));
            final JTable table = components(view, JTable.class).get(0);
            table.getRowSorter().toggleSortOrder(0);
            assertEquals(first, table.getValueAt(0, 0));
            assertEquals(second, table.getValueAt(1, 0));
        });
    }

    private static final class RsvpFixture {
        final Session session = new Session();
        final RsvpViewModel model = new RsvpViewModel();
        final RsvpPresenter presenter = new RsvpPresenter(model);
        final ListAvailableEventsViewModel eventModel = new ListAvailableEventsViewModel();
        final List<RsvpInputData> received = new ArrayList<>();
        final RsvpView view;

        RsvpFixture(Role role) {
            session.setCurrentUser(new User(role == Role.PLAYER ? "p1" : "coach1", "pw", "User", role));
            view = new RsvpView(new RsvpController(received::add), model, session,
                    new ListAvailableEventsController(mode -> { }), eventModel);
        }
        void selectEvent() { eventModel.setEvents(List.of(new EventOption("e1", "Practice"))); }
        void saved(RsvpRecord.Response value) {
            presenter.prepareSuccessView(new RsvpOutputData("Your RSVP response",
                    List.of(new RsvpOutputData.ResponseRow("p1", value))));
        }
        JComboBox<?> response() { return findCombo(view, RsvpRecord.Response.YES); }
        JButton submit() { return button(view, "Save my RSVP"); }
    }

    private static String renderedText(JTable table, int row, int column) {
        return ((JLabel) table.prepareRenderer(table.getCellRenderer(row, column), row, column)).getText();
    }

    private static boolean hasVisibleLabel(Container root, String text) {
        return components(root, JLabel.class).stream().anyMatch(label -> text.equals(label.getText())
                && visibleWithin(label, root));
    }

    private static JButton button(Container parent, String text) {
        return components(parent, JButton.class).stream().filter(button -> text.equals(button.getText()))
                .findFirst().orElseThrow();
    }

    private static JComboBox<?> findCombo(Container parent, Object option) {
        for (JComboBox<?> combo : components(parent, JComboBox.class)) {
            for (int i = 0; i < combo.getItemCount(); i++) {
                if (option.equals(combo.getItemAt(i))) { return combo; }
            }
        }
        throw new AssertionError("Could not find combo containing " + option);
    }

    private static boolean visibleWithin(Component component, Container root) {
        Component current = component;
        while (current != null && current != root) {
            if (!current.isVisible()) { return false; }
            current = current.getParent();
        }
        return current == root;
    }

    private static <T extends Component> List<T> components(Container parent, Class<T> type) {
        final List<T> found = new ArrayList<>();
        for (Component component : parent.getComponents()) {
            if (type.isInstance(component)) { found.add(type.cast(component)); }
            if (component instanceof Container child) { found.addAll(components(child, type)); }
        }
        return found;
    }
}
