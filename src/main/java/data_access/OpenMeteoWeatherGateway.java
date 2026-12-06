package data_access;

import java.io.IOException;
import java.text.Normalizer;
import java.time.Clock;
import java.time.Duration;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import okhttp3.OkHttpClient;
import okhttp3.HttpUrl;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import use_case.view_event_weather.EventWeatherGateway;
import use_case.view_event_weather.WeatherForecast;

/**
 * Resolves a street address with Photon and requests its Open-Meteo forecast.
 *
 * No key and no account are needed: a plain GET returns JSON. The forecast is
 * shown next to a scheduled practice or game, and a high chance of rain flags
 * the event as at risk of cancellation.
 *
 * Example request:
 * https://api.open-meteo.com/v1/forecast?latitude=43.66&longitude=-79.39
 *   &daily=temperature_2m_max,precipitation_probability_max&timezone=auto
 *
 * Network trouble surfaces as IllegalStateException so callers can show a
 * friendly message instead of crashing.
 */
public class OpenMeteoWeatherGateway implements EventWeatherGateway {

    private static final String BASE_URL = "https://api.open-meteo.com/v1/forecast";
    private static final String GEOCODING_URL = "https://photon.komoot.io/api/";
    private static final String ADDRESS_HINT = "Enter a street number, street name, and city or postal code.";
    private static final Pattern STREET_NUMBER = Pattern.compile(
            "(?:^|[\\s,])\\p{L}*\\p{Nd}[\\p{L}\\p{Nd}-]*\\s+[\\p{L}\\p{Nd}]");
    private static final Pattern POSTAL_CODE = Pattern.compile("\\b([a-z]\\d[a-z])\\s+(\\d[a-z]\\d)\\b");
    private static final Map<String, String> STREET_ABBREVIATIONS = Map.ofEntries(
            Map.entry("ave", "avenue"), Map.entry("blvd", "boulevard"), Map.entry("ct", "court"),
            Map.entry("dr", "drive"), Map.entry("hwy", "highway"), Map.entry("ln", "lane"),
            Map.entry("pkwy", "parkway"), Map.entry("pl", "place"), Map.entry("rd", "road"),
            Map.entry("st", "street"), Map.entry("ter", "terrace"),
            Map.entry("n", "north"), Map.entry("e", "east"), Map.entry("s", "south"), Map.entry("w", "west"));
    private static final Map<String, String> PROVINCE_ABBREVIATIONS = Map.ofEntries(
            Map.entry("ab", "alberta"), Map.entry("bc", "british columbia"), Map.entry("mb", "manitoba"),
            Map.entry("nb", "new brunswick"), Map.entry("nl", "newfoundland and labrador"),
            Map.entry("ns", "nova scotia"), Map.entry("nt", "northwest territories"), Map.entry("nu", "nunavut"),
            Map.entry("on", "ontario"), Map.entry("pe", "prince edward island"), Map.entry("qc", "quebec"),
            Map.entry("sk", "saskatchewan"), Map.entry("yt", "yukon"));
    private static final String DAILY = "daily";
    private static final String TIME = "time";
    private static final String MAX_TEMPERATURE = "temperature_2m_max";
    private static final String PRECIPITATION = "precipitation_probability_max";

    /** Chance of rain, in percent, at which an outdoor event looks risky. */
    private static final int RAIN_RISK_PERCENT = 60;

    private final OkHttpClient client;
    private final String forecastUrl;
    private final String geocodingUrl;
    private final Clock clock;
    private final Map<String, WeatherForecast> cache = new ConcurrentHashMap<>();
    private final Map<String, ResolvedPlace> places = new ConcurrentHashMap<>();
    private static final Duration FRESH_FOR = Duration.ofMinutes(15);
    private static final Duration STALE_FOR = Duration.ofHours(24);

    /** Uses the public endpoints only when a caller explicitly requests weather. */
    public OpenMeteoWeatherGateway() {
        this(new OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS).callTimeout(15, TimeUnit.SECONDS).build(),
                BASE_URL, GEOCODING_URL, Clock.systemDefaultZone());
    }

    /** Accepts local test endpoints, a bounded HTTP client, and a reproducible clock. */
    public OpenMeteoWeatherGateway(OkHttpClient client, String forecastUrl,
                                  String geocodingUrl, Clock clock) {
        this.client = client;
        this.forecastUrl = forecastUrl;
        this.geocodingUrl = geocodingUrl;
        this.clock = clock;
    }

    /** The forecast for one day at one place. */
    public static class DailyForecast {
        private final LocalDate date;
        private final double maxTemperatureCelsius;
        private final int precipitationProbabilityPercent;

        /**
         * Creates a forecast.
         *
         * @param date                            the day
         * @param maxTemperatureCelsius           high temperature, in Celsius
         * @param precipitationProbabilityPercent chance of precipitation, in percent
         */
        public DailyForecast(LocalDate date, double maxTemperatureCelsius,
                             int precipitationProbabilityPercent) {
            this.date = date;
            this.maxTemperatureCelsius = maxTemperatureCelsius;
            this.precipitationProbabilityPercent = precipitationProbabilityPercent;
        }

        public LocalDate getDate() {
            return date;
        }

        public double getMaxTemperatureCelsius() {
            return maxTemperatureCelsius;
        }

        public int getPrecipitationProbabilityPercent() {
            return precipitationProbabilityPercent;
        }

        /**
         * Says whether rain is likely enough to threaten an outdoor event.
         *
         * @return true if the chance of precipitation is at least 60 percent
         */
        public boolean isRainRisk() {
            return precipitationProbabilityPercent >= RAIN_RISK_PERCENT
                    && precipitationProbabilityPercent <= 100;
        }
    }

    /**
     * Fetches the forecast for one day.
     *
     * @param latitude  the venue's latitude
     * @param longitude the venue's longitude
     * @param date      the day to look up
     * @return that day's forecast
     * @throws IllegalStateException if the API cannot be reached or has no data for the day
     */
    public DailyForecast getForecast(double latitude, double longitude, LocalDate date) {
        checkCoordinates(latitude, longitude);
        checkDate(date);
        final WeatherForecast forecast = forecastAt(new ResolvedPlace(latitude, longitude,
                latitude + "," + longitude), date);
        return new DailyForecast(forecast.date(), forecast.maxTemperatureCelsius(),
                forecast.precipitationProbabilityPercent());
    }

    /** Looks up a forecast only after the venue's street address is resolved. */
    @Override
    public WeatherForecast getForecast(String address, LocalDate date) {
        checkDate(date);
        if (address == null || !STREET_NUMBER.matcher(address.strip()).find()
                || address.codePoints().noneMatch(Character::isLetter)) {
            throw new IllegalArgumentException(ADDRESS_HINT);
        }
        final String query = address.strip();
        final String addressKey = normalizeAddress(query);
        final ResolvedPlace place = places.computeIfAbsent(addressKey, key -> resolveAddress(query, key));
        return forecastAt(place, date);
    }

    private void checkDate(LocalDate date) {
        if (date == null) {
            throw new IllegalArgumentException("Choose a forecast date.");
        }
        final LocalDate today = LocalDate.now(clock);
        if (date.isBefore(today) || date.isAfter(today.plusDays(15))) {
            throw new IllegalStateException("The date is outside the 16-day forecast window.");
        }
    }

    private WeatherForecast forecastAt(ResolvedPlace place, LocalDate date) {
        final String coordinateKey = place.latitude() + "," + place.longitude() + "|";
        final WeatherForecast previous = cache.get(coordinateKey + date);
        if (usable(previous, FRESH_FOR)) {
            return forAddress(previous, place, false);
        }
        try {
            final HttpUrl url = HttpUrl.get(forecastUrl).newBuilder()
                    .addQueryParameter("latitude", Double.toString(place.latitude()))
                    .addQueryParameter("longitude", Double.toString(place.longitude()))
                    .addQueryParameter(DAILY, MAX_TEMPERATURE + "," + PRECIPITATION)
                    .addQueryParameter("timezone", "auto")
                    .addQueryParameter("forecast_days", "16").build();
            final String json = request(url, "Open-Meteo");
            final DailyForecast parsed = parse(json, date);
            final Instant fetchedAt = clock.instant();
            // One response can cover several events at the same venue on different days.
            final JSONArray days = new JSONObject(json).getJSONObject(DAILY).getJSONArray(TIME);
            for (int i = 0; i < days.length(); i++) {
                try {
                    final LocalDate day = LocalDate.parse(days.getString(i));
                    final DailyForecast available = parse(json, day);
                    cache.put(coordinateKey + day, toForecast(available, place, fetchedAt));
                }
                catch (IllegalArgumentException | IllegalStateException | JSONException | DateTimeException ex) {
                    // Missing values on another day do not invalidate the requested day's forecast.
                }
            }
            return toForecast(parsed, place, fetchedAt);
        }
        catch (IllegalStateException | IllegalArgumentException | JSONException ex) {
            if (usable(previous, STALE_FOR)) {
                return forAddress(previous, place, true);
            }
            throw new IllegalStateException(ex.getMessage(), ex);
        }
    }

    private static WeatherForecast toForecast(DailyForecast parsed, ResolvedPlace place, Instant fetchedAt) {
        return new WeatherForecast(parsed.getDate(), parsed.getMaxTemperatureCelsius(),
                parsed.getPrecipitationProbabilityPercent(), place.name(), fetchedAt, false);
    }

    private static WeatherForecast forAddress(WeatherForecast cached, ResolvedPlace place, boolean stale) {
        return new WeatherForecast(cached.date(), cached.maxTemperatureCelsius(),
                cached.precipitationProbabilityPercent(), place.name(), cached.fetchedAt(), stale);
    }

    private boolean usable(WeatherForecast forecast, Duration maximumAge) {
        return forecast != null && !forecast.fetchedAt().isAfter(clock.instant())
                && Duration.between(forecast.fetchedAt(), clock.instant()).compareTo(maximumAge) <= 0;
    }

    private ResolvedPlace resolveAddress(String query, String normalizedQuery) {
        final HttpUrl url = HttpUrl.get(geocodingUrl).newBuilder().addQueryParameter("q", query)
                .addQueryParameter("limit", "5").addQueryParameter("lang", "en").build();
        try {
            final JSONArray features = new JSONObject(request(url, "The address service")).getJSONArray("features");
            for (int i = 0; i < features.length(); i++) {
                final JSONObject feature = features.getJSONObject(i);
                final JSONObject properties = feature.getJSONObject("properties");
                final String number = properties.optString("housenumber");
                final String street = properties.optString("street");
                final String numberedStreet = number + " " + street;
                if (!number.isBlank() && !street.isBlank()
                        && matchesAddress(normalizedQuery, numberedStreet, properties)) {
                    final JSONArray coordinates = feature.getJSONObject("geometry").getJSONArray("coordinates");
                    final double longitude = coordinates.getDouble(0);
                    final double latitude = coordinates.getDouble(1);
                    checkCoordinates(latitude, longitude);
                    final String locality = Stream.of("city", "district", "locality", "county")
                            .map(properties::optString).filter(part -> !part.isBlank()).findFirst().orElse("");
                    final String label = Stream.of(numberedStreet, locality,
                                    properties.optString("state"), properties.optString("postcode"),
                                    properties.optString("country"))
                            .filter(part -> !part.isBlank()).distinct().collect(Collectors.joining(", "));
                    return new ResolvedPlace(latitude, longitude, label);
                }
            }
        }
        catch (JSONException | IllegalArgumentException ex) {
            throw new IllegalStateException("The address service returned unusable address data. Try again later.", ex);
        }
        throw new IllegalStateException(
                "Street address not found. Check the street number, street name, and city or postal code.");
    }

    private static boolean matchesAddress(String query, String numberedStreet, JSONObject properties) {
        final String street = " " + normalizeAddress(numberedStreet) + " ";
        final String paddedQuery = " " + query + " ";
        final int index = paddedQuery.indexOf(street);
        if (index < 0) {
            return false;
        }
        // Require the complete street before the locality so a similar street cannot match.
        final String area = paddedQuery.substring(index + street.length()).strip();
        final List<String> placeNames = Stream.of("city", "district", "locality", "county", "postcode")
                .map(properties::optString).filter(part -> !part.isBlank())
                .map(OpenMeteoWeatherGateway::normalizeAddress).toList();
        if (placeNames.stream().noneMatch(part -> area.equals(part) || area.startsWith(part + " "))) {
            return false;
        }
        // Check any supplied province, postal code, or country against the candidate as well.
        final String knownArea = Stream.concat(placeNames.stream(), Stream.of("state", "country", "countrycode")
                        .map(properties::optString).map(OpenMeteoWeatherGateway::normalizeAddress))
                .collect(Collectors.joining(" "));
        final List<String> knownWords = Arrays.asList(knownArea.split(" "));
        final boolean canadian = "ca".equalsIgnoreCase(properties.optString("countrycode"))
                || "canada".equalsIgnoreCase(properties.optString("country"));
        return Arrays.stream(area.split(" "))
                .map(part -> canadian ? PROVINCE_ABBREVIATIONS.getOrDefault(part, part) : part)
                .flatMap(part -> Arrays.stream(part.split(" "))).allMatch(knownWords::contains);
    }

    private static String normalizeAddress(String value) {
        final String plain = Normalizer.normalize(value, Normalizer.Form.NFKD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
        final String words = POSTAL_CODE.matcher(plain.replaceAll("[^\\p{L}\\p{N}]+", " ")).replaceAll("$1$2");
        return Arrays.stream(words.split(" "))
                .filter(token -> !token.isBlank())
                .map(token -> STREET_ABBREVIATIONS.getOrDefault(token, token)).collect(Collectors.joining(" "));
    }

    private String request(HttpUrl url, String service) {
        final Request request = new Request.Builder().url(url)
                .header("User-Agent", "TEAM/0.1 (https://github.com/AlanJacob387/csc207-project)").build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IllegalStateException(service + " returned HTTP " + response.code() + ". Try again later.");
            }
            final ResponseBody body = response.body();
            if (body == null) {
                throw new IllegalStateException(service + " returned an empty response.");
            }
            return body.string();
        }
        catch (IOException ex) {
            throw new IllegalStateException(service + " could not be reached. Check your connection and try again.",
                    ex);
        }
    }

    private static void checkCoordinates(double latitude, double longitude) {
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
                || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException("Latitude must be -90 to 90 and longitude -180 to 180.");
        }
    }

    private record ResolvedPlace(double latitude, double longitude, String name) { }

    /**
     * Builds the request URL. Package-private so it can be unit tested offline.
     *
     * @param latitude  the venue's latitude
     * @param longitude the venue's longitude
     * @return the full request URL
     */
    static String buildUrl(double latitude, double longitude) {
        return BASE_URL + "?latitude=" + latitude + "&longitude=" + longitude
                + "&daily=" + MAX_TEMPERATURE + "," + PRECIPITATION + "&timezone=auto&forecast_days=16";
    }

    /**
     * Reads one day out of an Open-Meteo response.
     * Package-private so it can be unit tested offline.
     *
     * @param json the response body
     * @param date the day to read
     * @return that day's forecast
     */
    static DailyForecast parse(String json, LocalDate date) {
        final JSONObject daily = new JSONObject(json).getJSONObject(DAILY);
        final JSONArray days = daily.getJSONArray(TIME);
        for (int i = 0; i < days.length(); i++) {
            if (date.toString().equals(days.getString(i))) {
                final Object temperatureValue = daily.getJSONArray(MAX_TEMPERATURE).opt(i);
                final Object probabilityValue = daily.getJSONArray(PRECIPITATION).opt(i);
                if (!(temperatureValue instanceof Number temperature)
                        || !(probabilityValue instanceof Number probability)
                        || !Double.isFinite(temperature.doubleValue())
                        || !Double.isFinite(probability.doubleValue())
                        || probability.doubleValue() < 0 || probability.doubleValue() > 100
                        || probability.doubleValue() != probability.intValue()) {
                    throw new IllegalStateException("Open-Meteo has no usable temperature or rain probability for "
                            + date);
                }
                return new DailyForecast(date, temperature.doubleValue(), probability.intValue());
            }
        }
        throw new IllegalStateException("Open-Meteo returned no forecast for " + date);
    }
}
