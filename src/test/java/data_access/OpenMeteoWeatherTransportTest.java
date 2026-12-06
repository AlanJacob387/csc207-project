package data_access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import use_case.view_event_weather.WeatherForecast;

/** Intercepts every HTTP exchange locally, including geocoding, errors, and offline fallback. */
class OpenMeteoWeatherTransportTest {
    private static final LocalDate DAY = LocalDate.of(2026, 11, 23);
    private static final String ADDRESS = "100 Queen St W, Toronto, ON";
    private static final String RESOLVED_ADDRESS = "100 Queen Street West, Toronto, Ontario, M5H 2N2, Canada";
    private static final String SAMPLE = "{\"daily\":{\"time\":[\"2026-11-23\",\"2026-11-24\"],"
            + "\"temperature_2m_max\":[12.4,11.0],\"precipitation_probability_max\":[60,59]}}";
    private static final String ADDRESS_FEATURE = """
            {"properties":{"housenumber":"100","street":"Queen Street West","city":"Toronto",
             "state":"Ontario","postcode":"M5H 2N2","country":"Canada"},
             "geometry":{"type":"Point","coordinates":[-79.3834,43.6534]}}
            """;
    private static final String CITY_FEATURE = """
            {"properties":{"city":"Toronto","state":"Ontario","country":"Canada"},
             "geometry":{"type":"Point","coordinates":[-79.4,43.7]}}
            """;

    @Test
    void anExactStreetAddressSuppliesTheCoordinatesAndLabelForSeveralForecastDays() {
        final AtomicInteger geoRequests = new AtomicInteger();
        final AtomicInteger forecasts = new AtomicInteger();
        final OkHttpClient client = new OkHttpClient.Builder().addInterceptor(chain -> {
            if (chain.request().url().encodedPath().equals("/search")) {
                geoRequests.incrementAndGet();
                assertEquals(ADDRESS, chain.request().url().queryParameter("q"));
                return response(chain.request(), 200, features(CITY_FEATURE + "," + ADDRESS_FEATURE));
            }
            forecasts.incrementAndGet();
            assertEquals("/forecast", chain.request().url().encodedPath());
            assertEquals("43.6534", chain.request().url().queryParameter("latitude"));
            assertEquals("-79.3834", chain.request().url().queryParameter("longitude"));
            assertEquals("16", chain.request().url().queryParameter("forecast_days"));
            return response(chain.request(), 200, SAMPLE);
        }).build();
        final OpenMeteoWeatherGateway gateway = gateway(client, new MovingClock());
        final WeatherForecast forecast = gateway.getForecast("  " + ADDRESS + "  ", DAY);
        assertEquals(RESOLVED_ADDRESS, forecast.location());
        assertTrue(forecast.isRainRisk());
        assertFalse(gateway.getForecast("100 Queen Street West, toronto, on", DAY.plusDays(1)).isRainRisk());
        assertEquals(1, geoRequests.get());
        assertEquals(1, forecasts.get());
    }

    @Test
    void distinctStreetAddressesRetainTheirLabelsWhenCoordinatesMatch() {
        final OkHttpClient client = new OkHttpClient.Builder().addInterceptor(chain -> {
            if (chain.request().url().encodedPath().equals("/search")) {
                final String address = chain.request().url().queryParameter("q");
                final String match = address.startsWith("100") ? ADDRESS_FEATURE : ADDRESS_FEATURE.replace("100",
                        "102");
                return response(chain.request(), 200, features(match));
            }
            return response(chain.request(), 200, SAMPLE);
        }).build();
        final OpenMeteoWeatherGateway gateway = gateway(client, new MovingClock());
        assertEquals(RESOLVED_ADDRESS, gateway.getForecast(ADDRESS, DAY).location());
        final WeatherForecast otherAddress = gateway.getForecast(ADDRESS.replace("100", "102"), DAY);
        assertEquals(RESOLVED_ADDRESS.replace("100", "102"), otherAddress.location());
    }

    @Test
    void cityOrSimilarStreetCandidatesDoNotProduceAForecast() {
        for (String feature : new String[] {
            CITY_FEATURE, ADDRESS_FEATURE.replace("100", "101"), ADDRESS_FEATURE.replace("Queen", "King"),
            ADDRESS_FEATURE.replace(" West", ""), ADDRESS_FEATURE.replace("Toronto", "Ottawa"),
            ADDRESS_FEATURE.replace("Ontario", "Quebec"), ""
        }) {
            final AtomicInteger requests = new AtomicInteger();
            final OkHttpClient client = new OkHttpClient.Builder().addInterceptor(chain -> {
                requests.incrementAndGet();
                assertEquals("/search", chain.request().url().encodedPath());
                assertEquals(ADDRESS, chain.request().url().queryParameter("q"));
                return response(chain.request(), 200, features(feature));
            }).build();
            final IllegalStateException failure = assertThrows(IllegalStateException.class,
                    () -> gateway(client, new MovingClock()).getForecast(ADDRESS, DAY));
            assertTrue(failure.getMessage().contains("Street address not found"));
            assertEquals(1, requests.get());
        }
    }

    @Test
    void aMatchingPostalCodeCanLocateTheStreetAddressWithoutACityName() {
        final OkHttpClient client = new OkHttpClient.Builder().addInterceptor(chain ->
                response(chain.request(), 200, chain.request().url().encodedPath().equals("/search")
                        ? features(ADDRESS_FEATURE) : SAMPLE)).build();
        final OpenMeteoWeatherGateway gateway = gateway(client, new MovingClock());
        assertEquals(RESOLVED_ADDRESS, gateway.getForecast("100 Queen St W, M5H2N2", DAY).location());
    }

    @Test
    void failedRefreshUsesOnlyARecentUsableForecastAndMarksItStale() {
        final AtomicReference<String> mode = new AtomicReference<>("ok");
        final MovingClock clock = new MovingClock();
        final OkHttpClient client = new OkHttpClient.Builder().addInterceptor(chain -> {
            if (chain.request().url().encodedPath().equals("/search")) {
                assertEquals("ok", mode.get(), "The address should already be cached");
                return response(chain.request(), 200, features(ADDRESS_FEATURE));
            }
            if (mode.get().equals("timeout")) {
                throw new SocketTimeoutException("local timeout");
            }
            return response(chain.request(), mode.get().equals("http") ? 503 : 200, SAMPLE);
        }).build();
        final OpenMeteoWeatherGateway gateway = gateway(client, clock);
        final WeatherForecast first = gateway.getForecast(ADDRESS, DAY);
        clock.advance(Duration.ofMinutes(16));
        mode.set("timeout");
        final WeatherForecast stale = gateway.getForecast(ADDRESS, DAY);
        assertTrue(stale.stale());
        assertEquals(first.fetchedAt(), stale.fetchedAt());
        assertEquals(60, stale.precipitationProbabilityPercent());
        clock.advance(Duration.ofHours(25));
        assertThrows(IllegalStateException.class, () -> gateway.getForecast(ADDRESS, DAY.plusDays(1)));
    }

    @Test
    void geocodingHttpFailuresAndMalformedBodiesNeverBecomeSafeForecasts() {
        for (String mode : new String[] {
            "http", "malformed", "missing features"
        }) {
            final OkHttpClient client = new OkHttpClient.Builder().addInterceptor(chain -> {
                assertEquals("/search", chain.request().url().encodedPath());
                return response(chain.request(), mode.equals("http") ? 429 : 200,
                        mode.equals("malformed") ? "invalid-json" : "{}");
            }).build();
            final IllegalStateException failure = assertThrows(IllegalStateException.class,
                    () -> gateway(client, new MovingClock()).getForecast(ADDRESS, DAY));
            assertTrue(failure.getMessage().contains("The address service"));
        }
    }

    @Test
    void forecastHttpFailuresAreReportedSeparatelyFromAddressFailures() {
        final OkHttpClient client = new OkHttpClient.Builder().addInterceptor(chain ->
                chain.request().url().encodedPath().equals("/search")
                        ? response(chain.request(), 200, features(ADDRESS_FEATURE))
                        : response(chain.request(), 503, "{}")).build();
        final IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> gateway(client, new MovingClock()).getForecast(ADDRESS, DAY));
        assertTrue(failure.getMessage().contains("Open-Meteo returned HTTP 503"));
    }

    @Test
    void invalidValuesAndOutOfRangeDatesAreUnavailableWithoutAnyTransport() {
        final AtomicInteger requests = new AtomicInteger();
        final OkHttpClient client = new OkHttpClient.Builder().addInterceptor(chain -> {
            requests.incrementAndGet();
            throw new IOException("Transport must not be used");
        }).build();
        final OpenMeteoWeatherGateway gateway = gateway(client, new MovingClock());
        assertThrows(IllegalStateException.class, () -> gateway.getForecast(ADDRESS, DAY.plusDays(16)));
        assertThrows(IllegalStateException.class, () -> gateway.getForecast(ADDRESS, DAY.minusDays(1)));
        assertThrows(IllegalArgumentException.class, () -> gateway.getForecast(ADDRESS, null));
        assertThrows(IllegalArgumentException.class, () -> gateway.getForecast("Toronto, Ontario", DAY));
        assertThrows(IllegalArgumentException.class, () -> gateway.getForecast("43.66,-79.39", DAY));
        assertThrows(IllegalArgumentException.class, () -> gateway.getForecast(91, 0, DAY));
        assertEquals(0, requests.get());
        for (String value : new String[] {
            "null", "-1", "101", "59.5", "\"60\""
        }) {
            final String json = SAMPLE.replace("[60,59]", "[" + value + ",59]");
            assertThrows(IllegalStateException.class, () -> OpenMeteoWeatherGateway.parse(json, DAY));
        }
        assertFalse(new OpenMeteoWeatherGateway.DailyForecast(DAY, 10, 101).isRainRisk());
    }

    private static String features(String features) {
        return "{\"features\":[" + features + "]}";
    }

    private OpenMeteoWeatherGateway gateway(OkHttpClient client, Clock clock) {
        return new OpenMeteoWeatherGateway(client, "https://local.test/forecast", "https://local.test/search", clock);
    }

    private static Response response(Request request, int code, String json) {
        return new Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message("Local fixture")
                .body(ResponseBody.create(json, MediaType.get("application/json"))).build();
    }

    private static final class MovingClock extends Clock {
        private Instant now = Instant.parse("2026-11-23T12:00:00Z");
        void advance(Duration duration) {
            now = now.plus(duration);
        }
        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }
        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
        @Override
        public Instant instant() {
            return now;
        }
    }
}
