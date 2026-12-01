package view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.fail;

import java.awt.Component;
import java.awt.Container;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import entity.AttendanceRecord;
import entity.Role;
import entity.RsvpRecord;
import entity.User;
import interface_adapter.Session;
import interface_adapter.edit_attendance.EditAttendanceController;
import interface_adapter.edit_attendance.EditAttendanceViewModel;
import interface_adapter.list_available_events.EventOption;
import interface_adapter.list_available_events.ListAvailableEventsController;
import interface_adapter.list_available_events.ListAvailableEventsViewModel;
import interface_adapter.record_attendance.RecordAttendanceController;
import interface_adapter.record_attendance.RecordAttendanceViewModel;
import interface_adapter.rsvp.RsvpController;
import interface_adapter.rsvp.RsvpViewModel;
import interface_adapter.view_attendance_history.ViewAttendanceHistoryController;
import interface_adapter.view_attendance_history.ViewAttendanceHistoryViewModel;
import interface_adapter.view_stats.ViewStatsController;
import interface_adapter.view_stats.ViewStatsViewModel;
import use_case.record_attendance.RecordAttendanceInputBoundary;
import use_case.record_attendance.RecordAttendanceInputData;
import use_case.rsvp.RsvpInputData;
import use_case.view_attendance_history.AttendanceHistoryRow;

/** Headless Swing interaction tests for the L2 pages. */
class L2ViewTest {

    @Test
    void attendanceFormSubmitsThroughRecordController()
            throws Exception {

        SwingUtilities.invokeAndWait(() -> {
            final Session session = new Session();

            session.setCurrentUser(new User(
                    "coach1", "pw", "Coach", Role.COACH));

            final RecordAttendanceViewModel recordModel =
                    new RecordAttendanceViewModel();

            final ListAvailableEventsViewModel eventModel =
                    new ListAvailableEventsViewModel();

            final AtomicReference<RecordAttendanceInputData>
                    received = new AtomicReference<>();

            final RecordAttendanceInputBoundary boundary =
                    new RecordAttendanceInputBoundary() {

                        @Override
                        public void execute(
                                RecordAttendanceInputData data) {
                            received.set(data);
                        }

                        @Override
                        public void loadRoster(String eventId) {
                            final Map<String, AttendanceRecord.Status>
                                    roster = new LinkedHashMap<>();

                            roster.put("p1", AttendanceRecord.Status.ABSENT);

                            recordModel.setRoster(
                                    roster, Map.of("p1", ""));
                        }
                    };

            final RecordAttendanceView view =
                    new RecordAttendanceView(
                            new RecordAttendanceController(boundary),
                            recordModel,
                            new EditAttendanceController(data ->
                                    fail("View must not choose edit path")),
                            new EditAttendanceViewModel(),
                            session,
                            new ListAvailableEventsController(mode -> { }),
                            eventModel);

            eventModel.setEvents(List.of(
                    new EventOption("e1", "Practice")));

            final JComboBox<?> status =
                    findCombo(view, AttendanceRecord.Status.PRESENT);

            status.setSelectedItem(AttendanceRecord.Status.PRESENT);

            components(view, JTextArea.class)
                    .get(0).setText("Two assists");

            button(view, "Save attendance").doClick();

            assertNotNull(received.get());
            assertEquals("e1", received.get().getEventId());

            assertEquals(AttendanceRecord.Status.PRESENT,
                    received.get().getStatuses().get("p1"));

            assertEquals("Two assists",
                    received.get().getNotes().get("p1"));
        });
    }

    @Test
    void playerRsvpRequiresExplicitResponse()
            throws Exception {

        SwingUtilities.invokeAndWait(() -> {
            final Session session = new Session();

            session.setCurrentUser(new User(
                    "p1", "pw", "Player", Role.PLAYER));

            final RsvpViewModel model = new RsvpViewModel();

            final ListAvailableEventsViewModel eventModel =
                    new ListAvailableEventsViewModel();

            final List<RsvpInputData> received = new ArrayList<>();

            final RsvpView view = new RsvpView(
                    new RsvpController(received::add),
                    model,
                    session,
                    new ListAvailableEventsController(mode -> { }),
                    eventModel);

            eventModel.setEvents(List.of(
                    new EventOption("e1", "Practice")));

            assertEquals(1, received.size());
            assertNull(received.get(0).getResponse());

            final JComboBox<?> response =
                    findCombo(view, RsvpRecord.Response.YES);

            assertEquals(-1, response.getSelectedIndex());

            button(view, "Save my RSVP").doClick();

            // No new submission without an answer.
            assertEquals(1, received.size());

            response.setSelectedItem(RsvpRecord.Response.NO);
            button(view, "Save my RSVP").doClick();

            assertEquals(2, received.size());
            assertEquals("e1", received.get(1).getEventId());
            assertEquals(RsvpRecord.Response.NO,
                    received.get(1).getResponse());
        });
    }

    @Test
    void playerSeesSavedRsvpInResponseArea()
            throws Exception {

        SwingUtilities.invokeAndWait(() -> {
            final Session session = new Session();

            session.setCurrentUser(new User(
                    "p1", "pw", "Player", Role.PLAYER));

            final RsvpViewModel model = new RsvpViewModel();

            final RsvpView view = new RsvpView(
                    new RsvpController(data -> { }),
                    model,
                    session,
                    new ListAvailableEventsController(mode -> { }),
                    new ListAvailableEventsViewModel());

            model.setState("Your RSVP response",
                    List.of("p1: YES"));

            final JTextArea area =
                    components(view, JTextArea.class).get(0);

            assertEquals("p1: YES", area.getText());
            assertFalse(area.isEditable());
        });
    }

    @Test
    void coachCannotSeeRsvpSubmissionControls()
            throws Exception {

        SwingUtilities.invokeAndWait(() -> {
            final Session session = new Session();

            session.setCurrentUser(new User(
                    "coach1", "pw", "Coach", Role.COACH));

            final RsvpView view = new RsvpView(
                    new RsvpController(data -> { }),
                    new RsvpViewModel(),
                    session,
                    new ListAvailableEventsController(mode -> { }),
                    new ListAvailableEventsViewModel());

            final JButton submit = button(view, "Save my RSVP");

            // The player controls are inside a hidden parent panel.
            assertFalse(visibleWithin(submit, view));
        });
    }

    @Test
    void changingSessionClearsRsvpSelection()
            throws Exception {

        SwingUtilities.invokeAndWait(() -> {
            final Session session = new Session();

            session.setCurrentUser(new User(
                    "p1", "pw", "Player One", Role.PLAYER));

            final RsvpViewModel model = new RsvpViewModel();

            final RsvpView view = new RsvpView(
                    new RsvpController(data -> { }),
                    model,
                    session,
                    new ListAvailableEventsController(mode -> { }),
                    new ListAvailableEventsViewModel());

            final JComboBox<?> response =
                    findCombo(view, RsvpRecord.Response.YES);

            response.setSelectedItem(RsvpRecord.Response.YES);

            model.setState("Saved", List.of("p1: YES"));

            session.clearCurrentUser();

            session.setCurrentUser(new User(
                    "p2", "pw", "Player Two", Role.PLAYER));

            assertEquals(-1, response.getSelectedIndex());
            assertEquals("",
                    components(view, JTextArea.class).get(0).getText());
        });
    }

    @Test
    void statsViewDisplaysNonEditableHistory()
            throws Exception {

        SwingUtilities.invokeAndWait(() -> {
            final Session session = new Session();

            session.setCurrentUser(new User(
                    "p1", "pw", "Player", Role.PLAYER));

            final ViewAttendanceHistoryViewModel history =
                    new ViewAttendanceHistoryViewModel();

            final ViewStatsViewModel stats =
                    new ViewStatsViewModel();

            final MyStatsView view = new MyStatsView(
                    new ViewAttendanceHistoryController(data -> { }),
                    history,
                    new ViewStatsController(data -> { }),
                    stats,
                    session);

            history.setRows(List.of(
                    new AttendanceHistoryRow(
                            "e1",
                            LocalDateTime.of(2026, 11, 10, 18, 0),
                            "PRACTICE",
                            AttendanceRecord.Status.PRESENT,
                            "Two assists")));

            final JTable table =
                    components(view, JTable.class).get(0);

            assertEquals(1, table.getRowCount());
            assertEquals("e1", table.getValueAt(0, 0));
            assertEquals("Two assists", table.getValueAt(0, 4));
            assertFalse(table.isCellEditable(0, 4));

            session.clearCurrentUser();

            assertEquals(0, table.getRowCount());
        });
    }

    @Test
    void refreshRequestsBothHistoryAndStats()
            throws Exception {

        SwingUtilities.invokeAndWait(() -> {
            final Session session = new Session();

            session.setCurrentUser(new User(
                    "p1", "pw", "Player", Role.PLAYER));

            final AtomicInteger historyCalls = new AtomicInteger();
            final AtomicInteger statsCalls = new AtomicInteger();

            final MyStatsView view = new MyStatsView(
                    new ViewAttendanceHistoryController(
                            data -> historyCalls.incrementAndGet()),
                    new ViewAttendanceHistoryViewModel(),
                    new ViewStatsController(
                            data -> statsCalls.incrementAndGet()),
                    new ViewStatsViewModel(),
                    session);

            button(view, "Refresh history and stats").doClick();

            assertEquals(1, historyCalls.get());
            assertEquals(1, statsCalls.get());
        });
    }

    private static JButton button(Container parent, String text) {
        return components(parent, JButton.class).stream()
                .filter(button -> text.equals(button.getText()))
                .findFirst()
                .orElseThrow();
    }

    private static JComboBox<?> findCombo(
            Container parent, Object option) {

        for (JComboBox<?> combo :
                components(parent, JComboBox.class)) {

            for (int i = 0; i < combo.getItemCount(); i++) {
                if (option.equals(combo.getItemAt(i))) {
                    return combo;
                }
            }
        }

        throw new AssertionError(
                "Could not find combo containing " + option);
    }

    private static boolean visibleWithin(
            Component component, Container root) {

        Component current = component;

        while (current != null && current != root) {
            if (!current.isVisible()) {
                return false;
            }
            current = current.getParent();
        }

        return current == root;
    }

    private static <T extends Component> List<T> components(
            Container parent, Class<T> type) {

        final List<T> found = new ArrayList<>();

        for (Component component : parent.getComponents()) {
            if (type.isInstance(component)) {
                found.add(type.cast(component));
            }

            if (component instanceof Container child) {
                found.addAll(components(child, type));
            }
        }

        return found;
    }
}
