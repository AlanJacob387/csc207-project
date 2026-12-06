
package data_access;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import entity.AttendanceRecord;

/** Runs the L2 contract against the hosted store using a local REST stub. */
class L2HostedStoreContractTest extends L2StoreContractTest {

    private HttpServer server;
    private boolean rejectWrite;
    private int writeRequests;

    private final Map<List<String>, JSONObject> attendance =
            new LinkedHashMap<>();

    private final Map<List<String>, JSONObject> rsvps =
            new LinkedHashMap<>();

    @BeforeEach
    void startServer() throws IOException {
        attendance.clear();
        rsvps.clear();
        rejectWrite = false;
        writeRequests = 0;

        server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);

        server.createContext("/", this::handle);
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Override
    protected AppDataStore newStore() {
        return new SupabaseAppDataAccessObject(
                "http://127.0.0.1:" + server.getAddress().getPort(),
                "sb_publishable_test");
    }

    @Override
    protected void failNextWrite() {
        rejectWrite = true;
    }

    private static List<String> key(JSONObject row) {
        return List.of(
                row.getString("eventId"),
                row.getString("playerUsername"));
    }

    private static boolean matches(JSONObject row, String query) {
        if (query == null) {
            return true;
        }

        for (String parameter : query.split("&")) {
            final int separator = parameter.indexOf("=eq.");

            if (separator >= 0) {
                final String column =
                        parameter.substring(0, separator);
                final String value =
                        parameter.substring(separator + 4);

                if (!value.equals(row.optString(column))) {
                    return false;
                }
            }
        }

        return true;
    }

    private synchronized void handle(HttpExchange exchange)
            throws IOException {

        final String path = exchange.getRequestURI().getPath();
        final String method = exchange.getRequestMethod();
        final String query = exchange.getRequestURI().getQuery();

        final Map<List<String>, JSONObject> table;

        if ("/rest/v1/attendance".equals(path)) {
            table = attendance;
        }
        else if ("/rest/v1/rsvps".equals(path)) {
            table = rsvps;
        }
        else {
            respond(exchange, 404, "{}");
            return;
        }

        if ("GET".equals(method)) {
            final JSONArray selected = new JSONArray();

            for (JSONObject row : table.values()) {
                if (matches(row, query)) {
                    selected.put(row);
                }
            }

            respond(exchange, 200, selected.toString());
            return;
        }

        writeRequests++;

        if (rejectWrite) {
            rejectWrite = false;
            respond(exchange, 400,
                    "{\"message\":\"Forced write failure\"}");
            return;
        }

        final String body = new String(
                exchange.getRequestBody().readAllBytes(),
                StandardCharsets.UTF_8);

        if ("POST".equals(method)) {
            if (!"on_conflict=eventId,playerUsername".equals(query)
                    || !"resolution=merge-duplicates,return=minimal"
                    .equals(exchange.getRequestHeaders()
                            .getFirst("Prefer"))) {
                respond(exchange, 400, "{}");
                return;
            }

            final JSONArray rows = body.trim().startsWith("[")
                    ? new JSONArray(body)
                    : new JSONArray().put(new JSONObject(body));

            final Map<List<String>, JSONObject> updated =
                    new LinkedHashMap<>(table);

            for (int i = 0; i < rows.length(); i++) {
                final JSONObject row = rows.getJSONObject(i);
                updated.put(key(row), row);
            }

            table.clear();
            table.putAll(updated);

            respond(exchange, 201, "");
            return;
        }

        if ("PATCH".equals(method)) {
            final JSONObject changes = new JSONObject(body);
            final JSONArray changed = new JSONArray();

            for (JSONObject row : table.values()) {
                if (matches(row, query)) {
                    for (String column : changes.keySet()) {
                        row.put(column, changes.get(column));
                    }
                    changed.put(row);
                }
            }

            respond(exchange, 200, changed.toString());
            return;
        }

        respond(exchange, 405, "{}");
    }

    private static void respond(HttpExchange exchange,
                                int status, String body)
            throws IOException {
        final byte[] bytes =
                body.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().add(
                "Content-Type", "application/json");

        exchange.sendResponseHeaders(
                status, bytes.length == 0 ? -1 : bytes.length);

        if (bytes.length > 0) {
            try (var out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        }

        exchange.close();
    }

    @Test
    void entireRosterUsesExactlyOneWriteRequest() {
        final AppDataStore store = newStore();

        store.saveAttendanceRoster("e1", List.of(
                new AttendanceRecord(
                        "e1", "p1", AttendanceRecord.Status.PRESENT),
                new AttendanceRecord(
                        "e1", "p2", AttendanceRecord.Status.ABSENT),
                new AttendanceRecord(
                        "e1", "p3", AttendanceRecord.Status.EXCUSED)));

        assertEquals(1, writeRequests);
        assertEquals(3, store.getAttendanceFor("e1").size());
    }
}
