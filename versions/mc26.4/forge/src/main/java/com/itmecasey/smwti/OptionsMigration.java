package com.itmecasey.smwti;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Moves the old {@code config/smwti-options.json} into the loader config, safely. No Minecraft or
 * loader classes, so it can be tested with plain files. The steps, in order:
 * <ol>
 * <li>write the new config (through the {@link Store});</li>
 * <li>read it back and check every migrated value matches;</li>
 * <li>the old file must have parsed cleanly (no skipped entries);</li>
 * <li>write {@code smwti-options.json.back}: one header line, then the exact original bytes (the
 * name gets {@code 2}, {@code 3}, ... after {@code .back} when one exists; a backup is never
 * overwritten);</li>
 * <li>read the backup back and check it holds the header and the original bytes;</li>
 * <li>only then delete the original.</li>
 * </ol>
 * If any step fails, or the old file is broken or only partly readable, the original stays exactly
 * where it is, no backup is left, and the settings that could not be read keep their defaults.
 */
public final class OptionsMigration {
    private OptionsMigration() {
    }

    /** Where the migrated values go and where they are read back from. */
    public interface Store {
        /** Writes the values to the new config file. */
        void write(Map<String, Object> values) throws IOException;

        /** Reads the values back from the file on disk, as the lines {@code id=value}. */
        List<String> readBack() throws IOException;
    }

    /** What happened. */
    public enum Result {
        /** There was no old file, or it was empty: nothing to do. */
        NOTHING,
        /** Imported, backed up and the original removed. */
        MOVED,
        /** Imported what could be read; the original stays because it was broken or partly readable. */
        KEPT_UNREADABLE,
        /** The check or the backup failed; the original stays. */
        KEPT_FAILED
    }

    /** The result with a short text for the log and the paths involved. */
    public record Outcome(Result result, String message, Path backup, int imported) {
    }

    /**
     * Migrates {@code oldFile}.
     *
     * @param oldFile the old {@code smwti-options.json}
     * @param version the mod version for the backup's header
     * @param date    today, for the backup's header
     * @param target  the new config file's path, for the backup's header
     * @param store   writes and reads back the new config
     */
    public static Outcome migrate(Path oldFile, String version, String date, String target, Store store) {
        byte[] original;
        try {
            if (!Files.isRegularFile(oldFile)) {
                return new Outcome(Result.NOTHING, "no old file", null, 0);
            }
            original = Files.readAllBytes(oldFile);
        } catch (IOException | RuntimeException e) {
            return new Outcome(Result.KEPT_FAILED, "could not read " + oldFile + ": " + e, null, 0);
        }
        String text = new String(original, StandardCharsets.UTF_8);
        if (text.isBlank()) {
            return new Outcome(Result.NOTHING, "the old file is empty", null, 0);
        }
        OptionsCodec.LegacyOptions parsed = OptionsCodec.readLegacyOptions(text);
        // 1. write the new config with everything that could be read
        try {
            store.write(parsed.values());
        } catch (IOException | RuntimeException e) {
            return new Outcome(Result.KEPT_FAILED, "could not write the new config: " + e, null, 0);
        }
        // 3. a broken or partly readable file stays where it is
        if (!parsed.problems().isEmpty()) {
            return new Outcome(Result.KEPT_UNREADABLE, String.join("; ", parsed.problems())
                    + "; the readable values were imported, the file stays where it is", null, parsed.values().size());
        }
        // 2. read the new config back and compare
        try {
            Map<String, String> expected = OptionsCodec.decode(OptionsCodec.encode(parsed.values()));
            Map<String, String> actual = OptionsCodec.decode(store.readBack());
            if (!expected.equals(actual)) {
                return new Outcome(Result.KEPT_FAILED, "the new config does not hold the migrated values", null, 0);
            }
        } catch (IOException | RuntimeException e) {
            return new Outcome(Result.KEPT_FAILED, "could not read the new config back: " + e, null, 0);
        }
        // 4. the backup: a header line, then the original bytes
        byte[] header = ("# Migrated by SMWTI " + version + " on " + date + " to " + target
                + "; this file is no longer read. Kept as a backup.\n").getBytes(StandardCharsets.UTF_8);
        byte[] content = new byte[header.length + original.length];
        System.arraycopy(header, 0, content, 0, header.length);
        System.arraycopy(original, 0, content, header.length, original.length);
        Path backup = null;
        try {
            backup = freeBackupName(oldFile);
            Files.write(backup, content, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            // 5. check the backup
            if (!Arrays.equals(content, Files.readAllBytes(backup))) {
                Files.deleteIfExists(backup);
                return new Outcome(Result.KEPT_FAILED, "the backup " + backup + " did not match the original", null, 0);
            }
            // 6. only now remove the original
            Files.delete(oldFile);
        } catch (IOException | RuntimeException e) {
            return new Outcome(Result.KEPT_FAILED, "could not back up or remove " + oldFile + ": " + e, null, 0);
        }
        return new Outcome(Result.MOVED, "moved", backup, parsed.values().size());
    }

    /** {@code name.back}, or {@code name.back2}, {@code name.back3} ... for the first one that does not exist. */
    static Path freeBackupName(Path file) {
        Path candidate = file.resolveSibling(file.getFileName() + ".back");
        for (int n = 2; Files.exists(candidate); n++) {
            candidate = file.resolveSibling(file.getFileName() + ".back" + n);
        }
        return candidate;
    }
}
