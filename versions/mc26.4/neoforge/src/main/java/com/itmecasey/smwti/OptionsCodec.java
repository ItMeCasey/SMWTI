package com.itmecasey.smwti;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Pure helpers (no Minecraft or loader classes) for two jobs: reading the old hand-written files
 * {@code smwti-options.json} and {@code smwti-hidden.json} that builds before 2026.11.7 kept in
 * {@code config/}, and turning the player's setting values into the text lines of
 * {@code smwti-options.toml} and back.
 *
 * <p>The old options file was a flat JSON object from setting id to true or false, a whole number
 * or a text; the old hidden file was a JSON array of registry ids. Every released build wrote
 * exactly those formats.
 */
public final class OptionsCodec {
    private static final Pattern ID = Pattern.compile("([a-z0-9_.-]+:)?[a-z0-9_./-]+");

    private OptionsCodec() {
    }

    /** What was read from an old options file: the values to import and what was skipped. */
    public record LegacyOptions(Map<String, Object> values, List<String> problems) {
    }

    /** What was read from an old hidden file: the ids to import and what was skipped. */
    public record LegacyHidden(List<String> ids, List<String> problems) {
    }

    /** A valid registry or setting id; a missing namespace means {@code minecraft}. */
    public static boolean validId(String id) {
        return id != null && ID.matcher(id).matches();
    }

    private static String normalized(String id) {
        return id.indexOf(':') < 0 ? "minecraft:" + id : id;
    }

    /**
     * Reads the text of an old {@code smwti-options.json}. Every well-formed entry is returned with
     * its exact value ({@link Boolean}, {@link Integer} or {@link String}); anything else is left
     * out and named in the problems, so that setting stays at its default. Unknown ids are kept:
     * a mod that is not installed now may be back later.
     */
    public static LegacyOptions readLegacyOptions(String text) {
        Map<String, Object> values = new LinkedHashMap<>();
        List<String> problems = new ArrayList<>();
        JsonElement root = parse(text, problems);
        if (root == null) {
            return new LegacyOptions(values, problems);
        }
        if (!root.isJsonObject()) {
            problems.add("expected a JSON object of setting ids, found something else");
            return new LegacyOptions(values, problems);
        }
        for (Map.Entry<String, JsonElement> entry : ((JsonObject) root).entrySet()) {
            String key = entry.getKey();
            if (!validId(key)) {
                problems.add("\"" + key + "\" is not a valid setting id");
                continue;
            }
            JsonElement element = entry.getValue();
            if (!element.isJsonPrimitive()) {
                problems.add(key + " is not a true or false, a whole number or a text");
                continue;
            }
            JsonPrimitive value = element.getAsJsonPrimitive();
            if (value.isBoolean()) {
                values.put(normalized(key), value.getAsBoolean());
            } else if (value.isNumber()) {
                Integer whole = wholeNumber(value);
                if (whole == null) {
                    problems.add(key + " is " + value.getAsString() + ", not a whole number the game can use");
                } else {
                    values.put(normalized(key), whole);
                }
            } else {
                values.put(normalized(key), value.getAsString());
            }
        }
        return new LegacyOptions(values, problems);
    }

    /**
     * Reads the text of an old {@code smwti-hidden.json}: a JSON array of registry ids. Entries that
     * are not valid ids are left out and named in the problems.
     */
    public static LegacyHidden readLegacyHidden(String text) {
        List<String> ids = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        JsonElement root = parse(text, problems);
        if (root == null) {
            return new LegacyHidden(ids, problems);
        }
        if (!root.isJsonArray()) {
            problems.add("expected a JSON array of ids, found something else");
            return new LegacyHidden(ids, problems);
        }
        JsonArray array = root.getAsJsonArray();
        for (JsonElement element : array) {
            if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString() && validId(element.getAsString())) {
                String id = normalized(element.getAsString());
                if (!ids.contains(id)) {
                    ids.add(id);
                }
            } else {
                problems.add(element + " is not a valid id");
            }
        }
        return new LegacyHidden(ids, problems);
    }

    /** Parses lenient JSON like the old reader did; an empty file is nothing to import, not a problem. */
    private static JsonElement parse(String text, List<String> problems) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            JsonElement root = JsonParser.parseString(text);
            if (root == null || root instanceof JsonNull) {
                return null;
            }
            return root;
        } catch (RuntimeException e) {
            problems.add("the file is not valid JSON (" + e.getMessage() + ")");
            return null;
        }
    }

    private static Integer wholeNumber(JsonPrimitive value) {
        try {
            return new BigDecimal(value.getAsString()).intValueExact();
        } catch (ArithmeticException | NumberFormatException e) {
            return null;
        }
    }

    // The lines kept in smwti-options.toml: "namespace:path=value".

    /** The toml lines for these values, in id order. */
    public static List<String> encode(Map<String, ?> values) {
        List<String> lines = new ArrayList<>();
        new java.util.TreeMap<String, Object>(values).forEach((id, value) -> {
            if (validId(id) && (value instanceof Boolean || value instanceof Number || value instanceof String)) {
                lines.add(id + "=" + (value instanceof Number number ? Integer.toString(number.intValue()) : value));
            }
        });
        return lines;
    }

    /** The values in these toml lines, as text; a line that is not {@code id=value} is skipped. */
    public static Map<String, String> decode(List<? extends String> lines) {
        Map<String, String> values = new LinkedHashMap<>();
        for (String line : lines) {
            int at = line.indexOf('=');
            if (at > 0 && validId(line.substring(0, at))) {
                values.put(normalized(line.substring(0, at)), line.substring(at + 1));
            }
        }
        return values;
    }
}
