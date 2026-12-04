package interface_adapter.view_address_weather;

import java.time.LocalDate;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import javax.swing.SwingWorker;

import interface_adapter.Session;
import use_case.view_address_weather.ViewAddressWeatherDataAccessInterface;
import use_case.view_address_weather.ViewAddressWeatherInputData;
import use_case.view_address_weather.ViewAddressWeatherInteractor;
import use_case.view_address_weather.ViewAddressWeatherOutputBoundary;
import use_case.view_address_weather.ViewAddressWeatherOutputData;
import use_case.view_event_weather.EventWeatherGateway;

/** Runs address forecasts off the Swing event thread and keeps results scoped to the current session. */
public class ViewAddressWeatherController {
    private final ViewAddressWeatherDataAccessInterface accounts;
    private final EventWeatherGateway gateway;
    private final ViewAddressWeatherViewModel model;
    private final Session session;
    private final ViewAddressWeatherPresenter presenter;
    private SwingWorker<Result, Void> worker;

    /** Connects the stored coach account, forecasts and current session. */
    public ViewAddressWeatherController(ViewAddressWeatherDataAccessInterface accounts, EventWeatherGateway gateway,
                                        ViewAddressWeatherViewModel model, Session session) {
        this.accounts = accounts;
        this.gateway = gateway;
        this.model = model;
        this.session = session;
        this.presenter = new ViewAddressWeatherPresenter(model);
        session.addPropertyChangeListener(event -> clear());
    }

    /** Starts a forecast request from the Swing event thread. */
    public void execute(String address, LocalDate date) {
        cancelCurrentRequest();
        final String username = session.getCurrentUsername();
        final SwingWorker<Result, Void> request = new SwingWorker<>() {
            @Override
            protected Result doInBackground() {
                final Result result = new Result();
                new ViewAddressWeatherInteractor(accounts, result, gateway)
                        .execute(new ViewAddressWeatherInputData(username, address, date));
                return result;
            }

            @Override
            protected void done() {
                if (worker != this || !Objects.equals(username, session.getCurrentUsername())) {
                    return;
                }
                worker = null;
                try {
                    final Result result = get();
                    if (result.data != null) {
                        presenter.prepareSuccessView(result.data);
                    }
                    else {
                        presenter.prepareFailView(result.error);
                    }
                }
                catch (CancellationException ex) {
                    // A cancellation drops the result.
                }
                catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
                catch (ExecutionException ex) {
                    presenter.prepareFailView("Weather is unavailable. Try again later.");
                }
            }
        };
        worker = request;
        model.showLoading();
        request.execute();
    }

    /** Cancels the active request and clears the displayed status and forecast. */
    public void clear() {
        cancelCurrentRequest();
        model.clear();
    }

    private void cancelCurrentRequest() {
        final SwingWorker<Result, Void> pending = worker;
        worker = null;
        if (pending != null) {
            pending.cancel(true);
        }
    }

    /** Captures the interactor output until the request returns to Swing. */
    private static final class Result implements ViewAddressWeatherOutputBoundary {
        private ViewAddressWeatherOutputData data;
        private String error;

        @Override
        public void prepareSuccessView(ViewAddressWeatherOutputData value) {
            data = value;
        }

        @Override
        public void prepareFailView(String message) {
            error = message;
        }
    }
}
