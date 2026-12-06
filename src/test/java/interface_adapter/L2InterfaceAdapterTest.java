package interface_adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import entity.AttendanceRecord;
import entity.Event;
import entity.RsvpRecord;

import interface_adapter.record_attendance.RecordAttendanceController;
import interface_adapter.record_attendance.RecordAttendancePresenter;
import interface_adapter.record_attendance.RecordAttendanceViewModel;
import interface_adapter.edit_attendance.EditAttendanceController;
import interface_adapter.edit_attendance.EditAttendancePresenter;
import interface_adapter.edit_attendance.EditAttendanceViewModel;
import interface_adapter.rsvp.RsvpController;
import interface_adapter.rsvp.RsvpPresenter;
import interface_adapter.rsvp.RsvpViewModel;
import interface_adapter.list_available_events.ListAvailableEventsController;
import interface_adapter.list_available_events.ListAvailableEventsPresenter;
import interface_adapter.list_available_events.ListAvailableEventsViewModel;
import interface_adapter.view_attendance_history.ViewAttendanceHistoryController;
import interface_adapter.view_attendance_history.ViewAttendanceHistoryPresenter;
import interface_adapter.view_attendance_history.ViewAttendanceHistoryViewModel;
import interface_adapter.view_stats.ViewStatsController;
import interface_adapter.view_stats.ViewStatsPresenter;
import interface_adapter.view_stats.ViewStatsViewModel;

import use_case.record_attendance.RecordAttendanceInputBoundary;
import use_case.record_attendance.RecordAttendanceInputData;
import use_case.record_attendance.RecordAttendanceOutputData;
import use_case.record_attendance.RecordAttendanceRosterData;
import use_case.edit_attendance.EditAttendanceInputData;
import use_case.edit_attendance.EditAttendanceOutputData;
import use_case.rsvp.RsvpInputData;
import use_case.rsvp.RsvpOutputData;
import use_case.list_available_events.AvailableEvent;
import use_case.list_available_events.ListAvailableEventsInputBoundary;
import use_case.view_attendance_history.AttendanceHistoryRow;
import use_case.view_attendance_history.ViewAttendanceHistoryInputData;
import use_case.view_attendance_history.ViewAttendanceHistoryOutputData;
import use_case.view_stats.ViewStatsInputData;
import use_case.view_stats.ViewStatsOutputData;

/** Verifies controller input conversion and presenter output handling. */
class L2InterfaceAdapterTest {

    @Test
    void recordControllerForwardsRosterAndNotes() {
        final AtomicReference<RecordAttendanceInputData> received =
                new AtomicReference<>();
        final AtomicReference<String> loaded =
                new AtomicReference<>();

        final RecordAttendanceInputBoundary boundary =
                new RecordAttendanceInputBoundary() {
                    @Override
                    public void execute(RecordAttendanceInputData data) {
                        received.set(data);
                    }

                    @Override
                    public void loadRoster(String eventId) {
                        loaded.set(eventId);
                    }
                };

        final RecordAttendanceController controller =
                new RecordAttendanceController(boundary);

        controller.loadRoster("e1");
        controller.execute("e1",
                Map.of("p1", AttendanceRecord.Status.PRESENT),
                Map.of("p1", "Two assists"));

        assertEquals("e1", loaded.get());
        assertEquals("e1", received.get().getEventId());
        assertEquals(AttendanceRecord.Status.PRESENT,
                received.get().getStatuses().get("p1"));
        assertEquals("Two assists",
                received.get().getNotes().get("p1"));
    }

    @Test
    void recordPresenterDisplaysSavedCount() {
        final RecordAttendanceViewModel model =
                new RecordAttendanceViewModel();

        final RecordAttendancePresenter presenter =
                new RecordAttendancePresenter(model);

        presenter.prepareSuccessView(
                new RecordAttendanceOutputData("e1", 2));

        assertTrue(model.isSuccess());
        assertEquals("Saved 2 attendance records.",
                model.getMessage());
    }

    @Test
    void recordPresenterDisplaysNoChanges() {
        final RecordAttendanceViewModel model =
                new RecordAttendanceViewModel();

        new RecordAttendancePresenter(model)
                .prepareSuccessView(
                        new RecordAttendanceOutputData("e1", 0));

        assertTrue(model.isSuccess());
        assertEquals("No changes to save.", model.getMessage());
    }

    @Test
    void recordPresenterDisplaysSingleCorrection() {
        final RecordAttendanceViewModel model =
                new RecordAttendanceViewModel();

        new RecordAttendancePresenter(model)
                .prepareSuccessView(
                        new RecordAttendanceOutputData("e1", 1));

        assertTrue(model.isSuccess());
        assertEquals("Saved 1 attendance record.",
                model.getMessage());
    }

    @Test
    void recordPresenterDisplaysRosterAndNotes() {
        final RecordAttendanceViewModel model =
                new RecordAttendanceViewModel();

        final Map<String, AttendanceRecord.Status> roster =
                new LinkedHashMap<>();

        roster.put("p1", AttendanceRecord.Status.PRESENT);
        roster.put("p2", null);

        new RecordAttendancePresenter(model)
                .prepareRosterView(
                        new RecordAttendanceRosterData(
                                roster, Map.of("p1", "Good game")));

        assertEquals(2, model.getRoster().size());
        assertEquals(AttendanceRecord.Status.PRESENT,
                model.getRoster().get("p1"));
        assertNull(model.getRoster().get("p2"));
        assertEquals("Good game", model.getNotes().get("p1"));
    }

    @Test
    void recordPresenterReportsFailure() {
        final RecordAttendanceViewModel model =
                new RecordAttendanceViewModel();

        final RecordAttendancePresenter presenter =
                new RecordAttendancePresenter(model);

        presenter.prepareSuccessView(
                new RecordAttendanceOutputData("e1", 2));

        presenter.prepareFailView("Write failed.");

        assertFalse(model.isSuccess());
        assertEquals("Write failed.", model.getMessage());
    }

    @Test
    void editControllerForwardsCorrection() {
        final AtomicReference<EditAttendanceInputData> received =
                new AtomicReference<>();

        final EditAttendanceController controller =
                new EditAttendanceController(received::set);

        controller.execute("e1", "p1",
                AttendanceRecord.Status.EXCUSED, "Injury");

        assertEquals("e1", received.get().getEventId());
        assertEquals("p1", received.get().getPlayerUsername());
        assertEquals(AttendanceRecord.Status.EXCUSED,
                received.get().getStatus());
        assertEquals("Injury", received.get().getNotes());
    }

    @Test
    void editPresenterDistinguishesSuccessAndFailure() {
        final EditAttendanceViewModel model =
                new EditAttendanceViewModel();

        final EditAttendancePresenter presenter =
                new EditAttendancePresenter(model);

        presenter.prepareSuccessView(
                new EditAttendanceOutputData("Attendance updated."));

        assertTrue(model.isSuccess());
        assertEquals("Attendance updated.", model.getMessage());

        presenter.prepareFailView("Event cancelled.");

        assertFalse(model.isSuccess());
        assertEquals("Event cancelled.", model.getMessage());
    }

    @Test
    void rsvpControllerForwardsSubmissionAndLoad() {
        final AtomicReference<RsvpInputData> received =
                new AtomicReference<>();

        final RsvpController controller =
                new RsvpController(received::set);

        controller.execute("e1", RsvpRecord.Response.YES);

        assertEquals("e1", received.get().getEventId());
        assertEquals(RsvpRecord.Response.YES,
                received.get().getResponse());

        controller.execute("e2", null);

        assertEquals("e2", received.get().getEventId());
        assertNull(received.get().getResponse());
    }

    @Test
    void rsvpPresenterFormatsAllResponseTypes() {
        final RsvpViewModel model = new RsvpViewModel();
        final RsvpPresenter presenter = new RsvpPresenter(model);

        presenter.prepareSuccessView(new RsvpOutputData(
                "Team RSVP responses",
                List.of(
                        new RsvpOutputData.ResponseRow(
                                "p1", RsvpRecord.Response.YES),
                        new RsvpOutputData.ResponseRow(
                                "p2", RsvpRecord.Response.NO),
                        new RsvpOutputData.ResponseRow(
                                "p3", RsvpRecord.Response.MAYBE),
                        new RsvpOutputData.ResponseRow("p4", null))));

        assertTrue(model.isSuccess());
        assertEquals("", model.getMessage());
        assertEquals(List.of(
                new RsvpViewModel.ResponseRow("p1", RsvpRecord.Response.YES, "Attending (Yes)"),
                new RsvpViewModel.ResponseRow("p2", RsvpRecord.Response.NO, "Not attending (No)"),
                new RsvpViewModel.ResponseRow("p3", RsvpRecord.Response.MAYBE, "Maybe (legacy)"),
                new RsvpViewModel.ResponseRow("p4", null, "Not responded")), model.getRows());
    }

    @Test
    void rsvpFailureClearsPreviousResponses() {
        final RsvpViewModel model = new RsvpViewModel();
        final RsvpPresenter presenter = new RsvpPresenter(model);

        presenter.prepareSuccessView(new RsvpOutputData(
                "Saved",
                List.of(new RsvpOutputData.ResponseRow(
                        "p1", RsvpRecord.Response.YES))));

        presenter.prepareFailView("Access denied.");

        assertEquals("Access denied.", model.getMessage());
        assertFalse(model.isSuccess());
        assertTrue(model.getRows().isEmpty());
    }

    @Test
    void eventControllerSelectsCorrectListingMode() {
        final AtomicReference<ListAvailableEventsInputBoundary.Mode> received =
                new AtomicReference<>();

        final ListAvailableEventsController controller =
                new ListAvailableEventsController(received::set);

        controller.execute();
        assertEquals(ListAvailableEventsInputBoundary.Mode.ALL, received.get());

        controller.executeForRsvp();
        assertEquals(ListAvailableEventsInputBoundary.Mode.RSVP, received.get());

        controller.executeForAttendance();
        assertEquals(ListAvailableEventsInputBoundary.Mode.ATTENDANCE, received.get());
    }

    @Test
    void eventPresenterFormatsStructuredEvent() {
        final ListAvailableEventsViewModel model =
                new ListAvailableEventsViewModel();

        final ListAvailableEventsPresenter presenter =
                new ListAvailableEventsPresenter(model);

        presenter.prepareSuccessView(List.of(new AvailableEvent(
                "e1", LocalDateTime.of(2026, 12, 10, 18, 0),
                Event.EventType.PRACTICE, "Hawks", true)));

        assertEquals(1, model.getEvents().size());
        assertEquals("e1",
                model.getEvents().get(0).getEventId());

        assertEquals(
                "Practice | Hawks | Dec 10, 2026 at 6:00 PM [cancelled]",
                model.getEvents().get(0).toString());

        presenter.prepareFailView("Could not list events.");

        assertTrue(model.getEvents().isEmpty());
        assertEquals("Could not list events.", model.getError());
    }

    @Test
    void eventDateFormattingHandlesMidnightNoonAndMissingTime() {
        assertEquals("Dec 10, 2026 at 12:00 AM",
                EventDisplayFormat.dateTime(LocalDateTime.of(2026, 12, 10, 0, 0)));
        assertEquals("Dec 10, 2026 at 12:00 PM",
                EventDisplayFormat.dateTime(LocalDateTime.of(2026, 12, 10, 12, 0)));
        assertEquals("Time not set", EventDisplayFormat.dateTime(null));
    }

    @Test
    void historyControllerRequestsHistory() {
        final AtomicReference<ViewAttendanceHistoryInputData>
                received = new AtomicReference<>();

        new ViewAttendanceHistoryController(received::set)
                .execute();

        assertNotNull(received.get());
    }

    @Test
    void historyPresenterDisplaysRowsAndClearsOnFailure() {
        final ViewAttendanceHistoryViewModel model =
                new ViewAttendanceHistoryViewModel();

        final ViewAttendanceHistoryPresenter presenter =
                new ViewAttendanceHistoryPresenter(model);

        final AttendanceHistoryRow row =
                new AttendanceHistoryRow(
                        "e1", LocalDateTime.of(2026, 11, 10, 18, 0),
                        "PRACTICE",
                        AttendanceRecord.Status.PRESENT,
                        "Two assists");

        presenter.prepareSuccessView(
                new ViewAttendanceHistoryOutputData(List.of(row)));

        assertEquals(1, model.getRows().size());
        assertEquals("Two assists",
                model.getRows().get(0).getNotes());
        assertEquals("", model.getError());

        presenter.prepareFailView("History unavailable.");

        assertTrue(model.getRows().isEmpty());
        assertEquals("History unavailable.", model.getError());
    }

    @Test
    void statsControllerRequestsStats() {
        final AtomicReference<ViewStatsInputData> received =
                new AtomicReference<>();

        new ViewStatsController(received::set).execute();

        assertNotNull(received.get());
    }

    @Test
    void statsPresenterPreservesCalculatedRate() {
        final ViewStatsViewModel model =
                new ViewStatsViewModel();

        final ViewStatsPresenter presenter =
                new ViewStatsPresenter(model);

        presenter.prepareSuccessView(
                new ViewStatsOutputData(3, 1, 2, 0.75));

        assertEquals(3, model.getData().getPresent());
        assertEquals(1, model.getData().getAbsent());
        assertEquals(2, model.getData().getExcused());
        assertEquals(0.75,
                model.getData().getAttendanceRate(), 0.0001);
    }

    @Test
    void statsFailureClearsPreviousResults() {
        final ViewStatsViewModel model =
                new ViewStatsViewModel();

        final ViewStatsPresenter presenter =
                new ViewStatsPresenter(model);

        presenter.prepareSuccessView(
                new ViewStatsOutputData(3, 1, 2, 0.75));

        presenter.prepareFailView("Stats unavailable.");

        assertEquals("Stats unavailable.", model.getError());
        assertEquals(0, model.getData().getPresent());
        assertEquals(0.0,
                model.getData().getAttendanceRate(), 0.0001);
    }
}
