package data_access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests where the database settings are found: the environment first, then the
 * system properties, then the file the settings page writes, and that the names
 * from before the app was renamed TEAM still work. Also tests that a
 * key which bypasses row level security - in either of Supabase's two formats -
 * or a URL that is not HTTPS is refused before it can be saved.
 */
class DatabaseConfigTest {

    @TempDir
    Path tempDir;

    private static Map<String, String> env(String url, String key) {
        final Map<String, String> environment = new HashMap<>();
        if (url != null) {
            environment.put(DatabaseConfig.URL_VARIABLE, url);
        }
        if (key != null) {
            environment.put(DatabaseConfig.KEY_VARIABLE, key);
        }
        return environment;
    }

    private static Properties properties(String url, String key) {
        final Properties properties = new Properties();
        if (url != null) {
            properties.setProperty(DatabaseConfig.URL_PROPERTY, url);
        }
        if (key != null) {
            properties.setProperty(DatabaseConfig.KEY_PROPERTY, key);
        }
        return properties;
    }

    @Test
    void theEnvironmentWinsOverEverythingElse() throws IOException {
        final Path file = DatabaseConfig.save(tempDir.resolve("database.properties"),
                "https://file.example", "file-key");

        final DatabaseConfig config = DatabaseConfig.resolve(
                env("https://env.example", "env-key"),
                properties("https://prop.example", "prop-key"), file);

        assertEquals("https://env.example", config.getUrl());
        assertEquals("env-key", config.getKey());
        assertEquals("environment", config.getSource());
    }

    @Test
    void theSystemPropertiesComeBeforeTheFile() throws IOException {
        final Path file = DatabaseConfig.save(tempDir.resolve("database.properties"),
                "https://file.example", "file-key");

        final DatabaseConfig config = DatabaseConfig.resolve(env(null, null),
                properties("https://prop.example", "prop-key"), file);

        assertEquals("https://prop.example", config.getUrl());
        assertEquals("system properties", config.getSource());
    }

    @Test
    void theSavedFileIsUsedWhenNothingElseIsSet() throws IOException {
        final Path file = DatabaseConfig.save(tempDir.resolve("database.properties"),
                "https://file.example", "file-key");

        final DatabaseConfig config = DatabaseConfig.resolve(env(null, null),
                properties(null, null), file);

        assertEquals("https://file.example", config.getUrl());
        assertEquals(file.toString(), config.getSource());
    }

    @Test
    void nothingConfiguredResolvesToNull() {
        assertNull(DatabaseConfig.resolve(env(null, null), properties(null, null),
                tempDir.resolve("missing.properties")));
    }

    @Test
    void anIncompletePairIsIgnored() {
        assertNull(DatabaseConfig.fromValues("https://x.example", "   ", "test"));
        assertNull(DatabaseConfig.fromValues(null, "key", "test"));
    }

    @Test
    void aSecretKeyIsRefused() {
        final IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> DatabaseConfig.fromValues("https://x.example", "sb_secret_abc123", "test"));

        assertTrue(thrown.getMessage().contains("publishable"));
        assertTrue(thrown.getMessage().contains("row level security"));
    }

    @Test
    void aLegacyServiceRoleKeyIsRefusedToo() {
        final IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> DatabaseConfig.fromValues("https://x.example",
                        LegacyKeys.of("service_role"), "test"));

        assertTrue(thrown.getMessage().contains("row level security"),
                "the old service_role JWT is as powerful as the new secret key");
    }

    @Test
    void aLegacyAnonKeyIsAccepted() {
        final String key = LegacyKeys.of("anon");

        final DatabaseConfig config = DatabaseConfig.fromValues("https://x.example", key, "test");

        assertEquals(key, config.getKey(), "the legacy anon key is the low-privilege key");
    }

    @Test
    void aKeyThatIsNotAJwtIsLeftForTheDatabaseToJudge() {
        final DatabaseConfig config =
                DatabaseConfig.fromValues("https://x.example", "not-a-key", "test");

        assertEquals("not-a-key", config.getKey());
    }

    @Test
    void aUrlWithoutASchemeIsRefused() {
        final IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> DatabaseConfig.fromValues("x.supabase.co", "sb_publishable_key", "test"));

        assertTrue(thrown.getMessage().contains("https://"));
    }

    @Test
    void aPlainHttpUrlIsRefusedBecauseTheKeyWouldTravelInTheClear() {
        final IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> DatabaseConfig.fromValues("http://x.example", "sb_publishable_key", "test"));

        assertTrue(thrown.getMessage().contains("https://"));
    }

    @Test
    void settingsRoundTripThroughTheSavedFile() throws IOException {
        final Path file = tempDir.resolve("nested").resolve("database.properties");

        DatabaseConfig.save(file, "  https://round.example  ", " sb_publishable_key ");

        final DatabaseConfig loaded = DatabaseConfig.load(file);
        assertEquals("https://round.example", loaded.getUrl());
        assertEquals("sb_publishable_key", loaded.getKey());
        assertTrue(Files.exists(file));
    }

    @Test
    void aFileWithoutBothValuesIsRejected() throws IOException {
        final Path file = tempDir.resolve("half.properties");
        Files.writeString(file, "url=https://x.example\n");

        assertThrows(IOException.class, () -> DatabaseConfig.load(file));
    }

    @Test
    void theSettingsFileSitsInTheHomeFolder() {
        final Path file = DatabaseConfig.userFile();

        assertEquals(DatabaseConfig.FILE_NAME, file.getFileName().toString());
        assertEquals(".team", file.getParent().getFileName().toString());
        assertEquals(".team-sports", DatabaseConfig.oldUserFile().getParent().getFileName().toString());
    }

    // ------------------------------------------------------------------
    // Names from before the app was renamed TEAM
    // ------------------------------------------------------------------

    @Test
    void theEnvironmentVariablesFromBeforeTheRenameStillWork() {
        final Map<String, String> environment = new HashMap<>();
        environment.put(DatabaseConfig.OLD_URL_VARIABLE, "https://old.example");
        environment.put(DatabaseConfig.OLD_KEY_VARIABLE, "old-key");

        final DatabaseConfig config = DatabaseConfig.resolve(environment, properties(null, null), null);

        assertEquals("https://old.example", config.getUrl());
        assertEquals("old-key", config.getKey());
        assertEquals("environment", config.getSource());
    }

    @Test
    void aNewEnvironmentVariableWinsOverItsOldName() {
        final Map<String, String> environment = env("https://new.example", "new-key");
        environment.put(DatabaseConfig.OLD_URL_VARIABLE, "https://old.example");
        environment.put(DatabaseConfig.OLD_KEY_VARIABLE, "old-key");

        final DatabaseConfig config = DatabaseConfig.resolve(environment, properties(null, null), null);

        assertEquals("https://new.example", config.getUrl());
        assertEquals("new-key", config.getKey());
    }

    @Test
    void theSystemPropertiesFromBeforeTheRenameStillWork() {
        final Properties properties = new Properties();
        properties.setProperty(DatabaseConfig.OLD_URL_PROPERTY, "https://old.example");
        properties.setProperty(DatabaseConfig.OLD_KEY_PROPERTY, "old-key");

        final DatabaseConfig config = DatabaseConfig.resolve(env(null, null), properties, null);

        assertEquals("https://old.example", config.getUrl());
        assertEquals("system properties", config.getSource());
    }

    @Test
    void theFileSavedBeforeTheRenameIsReadWhenThereIsNoNewOne() throws IOException {
        final Path oldFile = DatabaseConfig.save(tempDir.resolve(".team-sports").resolve("database.properties"),
                "https://old.example", "old-key");

        final DatabaseConfig config = DatabaseConfig.resolve(env(null, null), properties(null, null),
                tempDir.resolve(".team").resolve("database.properties"), oldFile);

        assertEquals("https://old.example", config.getUrl());
        assertEquals(oldFile.toString(), config.getSource());
    }

    @Test
    void theNewFileWinsOverTheOneSavedBeforeTheRename() throws IOException {
        final Path oldFile = DatabaseConfig.save(tempDir.resolve(".team-sports").resolve("database.properties"),
                "https://old.example", "old-key");
        final Path newFile = DatabaseConfig.save(tempDir.resolve(".team").resolve("database.properties"),
                "https://new.example", "new-key");

        final DatabaseConfig config = DatabaseConfig.resolve(env(null, null), properties(null, null),
                newFile, oldFile);

        assertEquals("https://new.example", config.getUrl());
        assertEquals(newFile.toString(), config.getSource());
    }
}
