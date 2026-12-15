package com.itmecasey.smwti;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OptionsMigrationTest {
    private static final String RELEASE_FILE = "{\n  \"examplemod:show_energy\": true,\n  \"examplemod:rows\": 5,\n  \"examplemod:unit\": \"percent\"\n}";
    private static final String HEADER = "# Migrated by SMWTI 2026.11.7 on 2026-11-14 to config/smwti-options.toml; this file is no longer read. Kept as a backup.\n";

    /** A store that remembers what was written; it can lie on read-back or refuse to write. */
    private static final class FakeStore implements OptionsMigration.Store {
        List<String> lines = new ArrayList<>();
        boolean corruptReadBack;
        boolean failWrite;
        int writes;

        @Override
        public void write(Map<String, Object> values) throws IOException {
            if (failWrite) {
                throw new IOException("disk full");
            }
            writes++;
            lines = OptionsCodec.encode(values);
        }

        @Override
        public List<String> readBack() {
            return corruptReadBack ? List.of() : lines;
        }
    }

    private static OptionsMigration.Outcome run(Path file, FakeStore store) {
        return OptionsMigration.migrate(file, "2026.11.7", "2026-11-14", "config/smwti-options.toml", store);
    }

    private static Path write(Path dir, String content) throws IOException {
        Path file = dir.resolve("smwti-options.json");
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file;
    }

    @Test
    void successLeavesTheTomlValuesAndABackupButNoOriginal(@TempDir Path dir) throws IOException {
        Path file = write(dir, RELEASE_FILE);
        FakeStore store = new FakeStore();
        OptionsMigration.Outcome outcome = run(file, store);
        assertEquals(OptionsMigration.Result.MOVED, outcome.result());
        assertFalse(Files.exists(file));
        Path backup = dir.resolve("smwti-options.json.back");
        assertEquals(backup, outcome.backup());
        assertArrayEquals((HEADER + RELEASE_FILE).getBytes(StandardCharsets.UTF_8), Files.readAllBytes(backup));
        assertEquals(List.of("examplemod:rows=5", "examplemod:show_energy=true", "examplemod:unit=percent"), store.lines);
    }

    @Test
    void theBackupKeepsTheOriginalBytesExactly(@TempDir Path dir) throws IOException {
        byte[] original = "{\r\n\t\"examplemod:rows\" : 7 }\r\n".getBytes(StandardCharsets.UTF_8);
        Path file = dir.resolve("smwti-options.json");
        Files.write(file, original);
        run(file, new FakeStore());
        byte[] backup = Files.readAllBytes(dir.resolve("smwti-options.json.back"));
        byte[] header = HEADER.getBytes(StandardCharsets.UTF_8);
        assertArrayEquals(original, java.util.Arrays.copyOfRange(backup, header.length, backup.length));
    }

    @Test
    void aCorruptFileStaysAndMakesNoBackup(@TempDir Path dir) throws IOException {
        Path file = write(dir, "{\n  \"examplemod:rows\": 5,\n  \"examplemod:show_en");
        OptionsMigration.Outcome outcome = run(file, new FakeStore());
        assertEquals(OptionsMigration.Result.KEPT_UNREADABLE, outcome.result());
        assertTrue(Files.exists(file));
        assertFalse(Files.exists(dir.resolve("smwti-options.json.back")));
        assertEquals("{\n  \"examplemod:rows\": 5,\n  \"examplemod:show_en", Files.readString(file));
    }

    @Test
    void aPartlyReadableFileStaysImportsTheGoodValuesAndMakesNoBackup(@TempDir Path dir) throws IOException {
        String content = "{\"examplemod:rows\": 4, \"Bad Id\": true}";
        Path file = write(dir, content);
        FakeStore store = new FakeStore();
        OptionsMigration.Outcome outcome = run(file, store);
        assertEquals(OptionsMigration.Result.KEPT_UNREADABLE, outcome.result());
        assertEquals(content, Files.readString(file));
        assertFalse(Files.exists(dir.resolve("smwti-options.json.back")));
        assertEquals(List.of("examplemod:rows=4"), store.lines);
    }

    @Test
    void aFailedReadBackKeepsTheOriginal(@TempDir Path dir) throws IOException {
        Path file = write(dir, RELEASE_FILE);
        FakeStore store = new FakeStore();
        store.corruptReadBack = true;
        assertEquals(OptionsMigration.Result.KEPT_FAILED, run(file, store).result());
        assertEquals(RELEASE_FILE, Files.readString(file));
        assertFalse(Files.exists(dir.resolve("smwti-options.json.back")));
    }

    @Test
    void aFailedWriteKeepsTheOriginal(@TempDir Path dir) throws IOException {
        Path file = write(dir, RELEASE_FILE);
        FakeStore store = new FakeStore();
        store.failWrite = true;
        assertEquals(OptionsMigration.Result.KEPT_FAILED, run(file, store).result());
        assertEquals(RELEASE_FILE, Files.readString(file));
        assertFalse(Files.exists(dir.resolve("smwti-options.json.back")));
    }

    @Test
    void anExistingBackupIsNeverOverwritten(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve("smwti-options.json.back"), "older backup");
        Files.writeString(dir.resolve("smwti-options.json.back2"), "even older");
        Path file = write(dir, RELEASE_FILE);
        OptionsMigration.Outcome outcome = run(file, new FakeStore());
        assertEquals(OptionsMigration.Result.MOVED, outcome.result());
        assertEquals(dir.resolve("smwti-options.json.back3"), outcome.backup());
        assertEquals("older backup", Files.readString(dir.resolve("smwti-options.json.back")));
        assertEquals("even older", Files.readString(dir.resolve("smwti-options.json.back2")));
        assertEquals(HEADER + RELEASE_FILE, Files.readString(dir.resolve("smwti-options.json.back3")));
    }

    @Test
    void aSecondLaunchDoesNothing(@TempDir Path dir) throws IOException {
        Path file = write(dir, RELEASE_FILE);
        FakeStore store = new FakeStore();
        run(file, store);
        assertEquals(1, store.writes);
        assertEquals(OptionsMigration.Result.NOTHING, run(file, store).result());
        assertEquals(1, store.writes);
        assertTrue(Files.exists(dir.resolve("smwti-options.json.back")));
        assertFalse(Files.exists(dir.resolve("smwti-options.json.back2")));
    }

    @Test
    void anEmptyFileIsLeftAlone(@TempDir Path dir) throws IOException {
        Path file = write(dir, "");
        FakeStore store = new FakeStore();
        assertEquals(OptionsMigration.Result.NOTHING, run(file, store).result());
        assertTrue(Files.exists(file));
        assertEquals(0, store.writes);
    }

    @Test
    void anEmptyObjectMigratesToAnEmptyListAndIsMoved(@TempDir Path dir) throws IOException {
        Path file = write(dir, "{}");
        assertEquals(OptionsMigration.Result.MOVED, run(file, new FakeStore()).result());
        assertFalse(Files.exists(file));
    }
}
