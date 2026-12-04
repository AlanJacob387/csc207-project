package interface_adapter.view_address_weather;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import entity.Role;
import entity.User;
import interface_adapter.Session;
import use_case.view_event_weather.WeatherForecast;

class ViewAddressWeatherControllerTest {
    private static final String ADDRESS = "100 Queen Street West, Toronto, Ontario";
    private static final User COACH = new User("coach", "pw", "Coach", Role.COACH);
    private final Session session = new Session();
    private final ViewAddressWeatherViewModel model = new ViewAddressWeatherViewModel();

    @Test
    void publishesTheForecastOnSwingAfterFetchingItInTheBackground() throws Exception {
        final CountDownLatch completed = new CountDownLatch(1);
        final AtomicBoolean fetchedOnSwing = new AtomicBoolean(true);
        final AtomicBoolean renderedOnSwing = new AtomicBoolean();
        final LocalDate date = LocalDate.now().plusDays(3);

        SwingUtilities.invokeAndWait(() -> {
            final ViewAddressWeatherController controller = new ViewAddressWeatherController(username -> COACH,
                    (address, day) -> {
                        fetchedOnSwing.set(SwingUtilities.isEventDispatchThread());
                        return forecast(address, day);
                    }, model, session);
            session.setCurrentUser(COACH);
            model.addPropertyChangeListener(event -> {
                if (model.getForecast() != null) {
                    renderedOnSwing.set(SwingUtilities.isEventDispatchThread());
                    completed.countDown();
                }
            });
            controller.execute(ADDRESS, date);
            assertTrue(model.isLoading());
        });

        assertTrue(completed.await(3, TimeUnit.SECONDS));
        assertFalse(fetchedOnSwing.get());
        assertTrue(renderedOnSwing.get());
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(ADDRESS, model.getForecast().location());
            assertEquals(date, model.getForecast().date());
            assertFalse(model.isLoading());
        });
    }

    @Test
    void signingOutAndBackInAsTheSameCoachCancelsThePreviousRequest() throws Exception {
        final CountDownLatch fetching = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final CountDownLatch cancelled = new CountDownLatch(1);
        final AtomicBoolean publishedForecast = new AtomicBoolean();

        try {
            SwingUtilities.invokeAndWait(() -> {
                final ViewAddressWeatherController controller = new ViewAddressWeatherController(username -> COACH,
                        (address, day) -> {
                            fetching.countDown();
                            try {
                                release.await(5, TimeUnit.SECONDS);
                            }
                            catch (InterruptedException ex) {
                                cancelled.countDown();
                            }
                            return forecast(address, day);
                        }, model, session);
                session.setCurrentUser(COACH);
                model.addPropertyChangeListener(event -> {
                    if (model.getForecast() != null) {
                        publishedForecast.set(true);
                    }
                });
                controller.execute(ADDRESS, LocalDate.now().plusDays(3));
            });
            assertTrue(fetching.await(3, TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(() -> {
                session.clearCurrentUser();
                session.setCurrentUser(COACH);
            });
            assertTrue(cancelled.await(3, TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(() -> {
                assertNull(model.getForecast());
                assertEquals("", model.getMessage());
                assertFalse(model.isLoading());
                assertFalse(publishedForecast.get());
            });
        }
        finally {
            release.countDown();
        }
    }

    private static WeatherForecast forecast(String address, LocalDate date) {
        return new WeatherForecast(date, 12, 60, address, Instant.now(), false);
    }
}
