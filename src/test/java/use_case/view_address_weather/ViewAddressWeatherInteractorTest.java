package use_case.view_address_weather;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import entity.Role;
import entity.User;
import use_case.view_event_weather.EventWeatherGateway;
import use_case.view_event_weather.WeatherForecast;

class ViewAddressWeatherInteractorTest {
    private static final String ADDRESS = "100 Queen Street West, Toronto, Ontario";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-04T15:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate TODAY = LocalDate.now(CLOCK);
    private static final User COACH = new User("coach", "pw", "Coach", Role.COACH);
    private static final EventWeatherGateway NO_FORECAST_REQUEST = (address, date) ->
            fail("The forecast provider should not be contacted.");

    private final Result result = new Result();
    private final AtomicReference<User> account = new AtomicReference<>(COACH);

    @Test
    void findsAForecastByStreetAddressOnTheLastAvailableDay() {
        final LocalDate date = TODAY.plusDays(15);
        final WeatherForecast forecast = forecast(date, false);

        interactor((address, requestedDate) -> {
            assertEquals(ADDRESS, address);
            assertEquals(date, requestedDate);
            return forecast;
        }).execute(new ViewAddressWeatherInputData("coach", " " + ADDRESS + " ", date));

        assertSame(forecast, result.data.forecast());
        assertNull(result.error);
    }

    @Test
    void labelsCachedForecastWhenTheProviderCannotBeReached() {
        final WeatherForecast forecast = forecast(TODAY, true);
        interactor((address, date) -> forecast).execute(input(TODAY));

        assertSame(forecast, result.data.forecast());
        assertTrue(result.data.message().contains("saved forecast"));
    }

    @Test
    void signedOutNonCoachMissingAndInactiveAccountsCannotRequestForecasts() {
        final ViewAddressWeatherInteractor interactor = interactor(NO_FORECAST_REQUEST);
        interactor.execute(new ViewAddressWeatherInputData("", ADDRESS, TODAY));
        assertTrue(result.error.contains("Sign in"));

        account.set(COACH.withRole(Role.ADMIN));
        interactor.execute(input(TODAY));
        assertTrue(result.error.contains("Only active coaches"));

        account.set(COACH.withActive(false));
        interactor.execute(input(TODAY));
        assertTrue(result.error.contains("Only active coaches"));

        account.set(null);
        interactor.execute(input(TODAY));
        assertTrue(result.error.contains("Only active coaches"));
        assertNull(result.data);
    }

    @Test
    void rejectsInvalidAddressAndForecastDatesBeforeRequestingWeather() {
        final ViewAddressWeatherInteractor interactor = interactor(NO_FORECAST_REQUEST);
        interactor.execute(new ViewAddressWeatherInputData("coach", "  ", TODAY));
        assertTrue(result.error.contains("street address"));

        interactor.execute(new ViewAddressWeatherInputData("coach", "a".repeat(301), TODAY));
        assertTrue(result.error.contains("300 characters"));

        interactor.execute(input(null));
        assertTrue(result.error.contains("YYYY-MM-DD"));

        interactor.execute(input(TODAY.minusDays(1)));
        assertTrue(result.error.contains("next 15 days"));

        interactor.execute(input(TODAY.plusDays(16)));
        assertTrue(result.error.contains("next 15 days"));
        assertNull(result.data);
    }

    @Test
    void accessRevokedWhileLoadingDiscardsTheForecast() {
        interactor((address, date) -> {
            account.set(COACH.withRole(Role.PLAYER));
            return forecast(date, false);
        }).execute(input(TODAY));

        assertTrue(result.error.contains("access changed"));
        assertNull(result.data);
    }

    @Test
    void unavailableAndMismatchedForecastsAreReported() {
        interactor((address, date) -> {
            throw new IllegalStateException("No match for this street address.");
        }).execute(input(TODAY));
        assertEquals("No match for this street address.", result.error);
        assertNull(result.data);

        interactor((address, date) -> forecast(date.plusDays(1), false)).execute(input(TODAY));
        assertTrue(result.error.contains("requested date"));
        assertNull(result.data);
    }

    private ViewAddressWeatherInteractor interactor(EventWeatherGateway gateway) {
        return new ViewAddressWeatherInteractor(username -> account.get(), result, gateway, CLOCK);
    }

    private static ViewAddressWeatherInputData input(LocalDate date) {
        return new ViewAddressWeatherInputData("coach", ADDRESS, date);
    }

    private static WeatherForecast forecast(LocalDate date, boolean stale) {
        return new WeatherForecast(date, 4, 60, ADDRESS, CLOCK.instant(), stale);
    }

    private static final class Result implements ViewAddressWeatherOutputBoundary {
        private ViewAddressWeatherOutputData data;
        private String error;

        @Override
        public void prepareSuccessView(ViewAddressWeatherOutputData value) {
            data = value;
            error = null;
        }

        @Override
        public void prepareFailView(String message) {
            error = message;
            data = null;
        }
    }
}
