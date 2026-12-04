package use_case.view_address_weather;

import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDate;

import entity.Role;
import entity.User;
import use_case.view_event_weather.EventWeatherGateway;
import use_case.view_event_weather.WeatherForecast;

/** Gets a forecast for a coach planning an activity before it is scheduled. */
public class ViewAddressWeatherInteractor implements ViewAddressWeatherInputBoundary {
    private static final int MAX_ADDRESS_LENGTH = 300;
    private static final int DAYS_AHEAD = 15;

    private final ViewAddressWeatherDataAccessInterface accounts;
    private final ViewAddressWeatherOutputBoundary presenter;
    private final EventWeatherGateway gateway;
    private final Clock clock;

    public ViewAddressWeatherInteractor(ViewAddressWeatherDataAccessInterface accounts,
                                       ViewAddressWeatherOutputBoundary presenter, EventWeatherGateway gateway) {
        this(accounts, presenter, gateway, Clock.systemDefaultZone());
    }

    public ViewAddressWeatherInteractor(ViewAddressWeatherDataAccessInterface accounts,
                                       ViewAddressWeatherOutputBoundary presenter, EventWeatherGateway gateway,
                                       Clock clock) {
        this.accounts = accounts;
        this.presenter = presenter;
        this.gateway = gateway;
        this.clock = clock;
    }

    @Override
    public void execute(ViewAddressWeatherInputData input) {
        if (input == null || input.username() == null || input.username().isBlank()) {
            presenter.prepareFailView("Sign in as a coach to look up weather by address.");
            return;
        }

        final WeatherForecast forecast;
        try {
            if (!isActiveCoach(input.username())) {
                presenter.prepareFailView("Only active coaches can look up weather by address.");
                return;
            }
            if (input.address() == null || input.address().isBlank()) {
                presenter.prepareFailView("Enter a street address, including the city and region.");
                return;
            }
            final String address = input.address().strip();
            if (address.length() > MAX_ADDRESS_LENGTH) {
                presenter.prepareFailView("Enter a street address of 300 characters or fewer.");
                return;
            }
            if (input.date() == null) {
                presenter.prepareFailView("Enter a valid date in YYYY-MM-DD format.");
                return;
            }
            final LocalDate today = LocalDate.now(clock);
            if (input.date().isBefore(today) || input.date().isAfter(today.plusDays(DAYS_AHEAD))) {
                presenter.prepareFailView("Forecasts are available from today through the next 15 days.");
                return;
            }

            forecast = gateway.getForecast(address, input.date());
            if (forecast == null || !input.date().equals(forecast.date())) {
                presenter.prepareFailView("The weather provider returned no forecast for the requested date.");
                return;
            }
            if (!isActiveCoach(input.username())) {
                presenter.prepareFailView("Your access changed while the forecast was loading.");
                return;
            }
        }
        catch (IllegalStateException | IllegalArgumentException | UncheckedIOException ex) {
            final String detail = ex.getMessage();
            presenter.prepareFailView(detail == null || detail.isBlank()
                    ? "Weather is unavailable. Try again later." : detail);
            return;
        }
        final String message = forecast.stale()
                ? "Showing a saved forecast because the provider is unavailable." : "Forecast loaded.";
        presenter.prepareSuccessView(new ViewAddressWeatherOutputData(forecast, message));
    }

    private boolean isActiveCoach(String username) {
        final User user = accounts.get(username);
        return user != null && user.isActive() && user.getRole() == Role.COACH;
    }
}
