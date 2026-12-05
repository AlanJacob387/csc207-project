package interface_adapter.list_available_events;

import java.util.List;

import interface_adapter.EventDisplayFormat;
import use_case.list_available_events.AvailableEvent;
import use_case.list_available_events.ListAvailableEventsOutputBoundary;

public final class ListAvailableEventsPresenter
        implements ListAvailableEventsOutputBoundary {
    private final ListAvailableEventsViewModel viewModel;

    public ListAvailableEventsPresenter(ListAvailableEventsViewModel viewModel) {
        this.viewModel = viewModel;
    }

    @Override
    public void prepareSuccessView(List<AvailableEvent> events) {
        final List<EventOption> options = events.stream()
                .map(event -> new EventOption(event.getEventId(),
                        EventDisplayFormat.eventType(event.getType() == null
                                ? null : event.getType().name())
                        + " | " + event.getTeamName()
                        + " | " + EventDisplayFormat.dateTime(event.getDateTime())
                        + (event.isCancelled() ? " [cancelled]" : "")))
                .toList();
        viewModel.setEvents(options);
    }

    @Override
    public void prepareFailView(String message) {
        viewModel.setError(message);
    }
}
