package com.itmecasey.smwti;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Reads the old {@code smwti-options.json} and {@code smwti-hidden.json} files. The files under
 * {@code legacy/release-*} have the format every release from 2026.11.2 to 2026.11.6 wrote (the
 * writer code is identical in all of them); the others are edited, partial, empty or broken files.
 */
class OptionsCodecTest {
    private static final List<String> RELEASES = List.of("2026.11.2", "2026.11.3", "2026.11.4", "2026.11.5", "2026.11.6");

    private static String fixture(String path) {
        try (InputStream in = OptionsCodecTest.class.getResourceAsStream("/legacy/" + path)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(path, e);
        }
    }

    @Test
    void everyReleasedOptionsFileImportsWithExactValues() {
        for (String release : RELEASES) {
            OptionsCodec.LegacyOptions result = OptionsCodec.readLegacyOptions(fixture("release-" + release + "/smwti-options.json"));
            Map<String, Object> expected = new LinkedHashMap<>();
            expected.put("examplemod:show_energy", true);
            expected.put("examplemod:rows", 5);
            expected.put("examplemod:unit", "percent");
            expected.put("othermod:compact", false);
            assertEquals(expected, result.values(), release);
            assertTrue(result.problems().isEmpty(), release);
        }
    }

    @Test
    void everyReleasedHiddenFileImports() {
        for (String release : RELEASES) {
            OptionsCodec.LegacyHidden result = OptionsCodec.readLegacyHidden(fixture("release-" + release + "/smwti-hidden.json"));
            assertEquals(List.of("minecraft:chest", "minecraft:cow", "examplemod:machine"), result.ids(), release);
            assertTrue(result.problems().isEmpty(), release);
        }
    }

    @Test
    void aHandEditedOptionsFileStillImports() {
        OptionsCodec.LegacyOptions result = OptionsCodec.readLegacyOptions(fixture("options-edited.json"));
        assertEquals(Map.of("examplemod:rows", 7, "examplemod:show_energy", false), result.values());
        assertTrue(result.problems().isEmpty());
    }

    @Test
    void aPartialOptionsFileKeepsTheGoodEntriesAndNamesTheBadOnes() {
        OptionsCodec.LegacyOptions result = OptionsCodec.readLegacyOptions(fixture("options-partial.json"));
        assertEquals(Map.of("examplemod:rows", 4, "examplemod:unit", "fe"), result.values());
        assertEquals(5, result.problems().size());
        assertTrue(result.problems().stream().anyMatch(problem -> problem.contains("Bad Id")));
        assertTrue(result.problems().stream().anyMatch(problem -> problem.contains("examplemod:ratio")));
        assertTrue(result.problems().stream().anyMatch(problem -> problem.contains("examplemod:huge")));
    }

    @Test
    void anEmptyOrEmptyObjectOptionsFileImportsNothing() {
        for (String name : List.of("options-empty.json", "options-empty-object.json")) {
            OptionsCodec.LegacyOptions result = OptionsCodec.readLegacyOptions(fixture(name));
            assertTrue(result.values().isEmpty(), name);
            assertTrue(result.problems().isEmpty(), name);
        }
    }

    @Test
    void aCorruptOrWrongTypeOptionsFileImportsNothingAndSaysWhy() {
        for (String name : List.of("options-corrupt.json", "options-wrongtype.json")) {
            OptionsCodec.LegacyOptions result = OptionsCodec.readLegacyOptions(fixture(name));
            assertTrue(result.values().isEmpty(), name);
            assertEquals(1, result.problems().size(), name);
        }
    }

    @Test
    void anIdWithoutANamespaceMeansMinecraft() {
        assertEquals(Map.of("minecraft:flag", true), OptionsCodec.readLegacyOptions("{\"flag\": true}").values());
    }

    @Test
    void aHandEditedHiddenFileDropsDuplicatesAndFillsInTheNamespace() {
        OptionsCodec.LegacyHidden result = OptionsCodec.readLegacyHidden(fixture("hidden-edited.json"));
        assertEquals(List.of("minecraft:chest", "minecraft:cow"), result.ids());
        assertTrue(result.problems().isEmpty());
    }

    @Test
    void aPartialHiddenFileKeepsTheGoodIds() {
        OptionsCodec.LegacyHidden result = OptionsCodec.readLegacyHidden(fixture("hidden-partial.json"));
        assertEquals(List.of("minecraft:chest", "minecraft:cow"), result.ids());
        assertEquals(3, result.problems().size());
    }

    @Test
    void anEmptyHiddenFileImportsNothing() {
        for (String name : List.of("hidden-empty.json", "hidden-empty-array.json")) {
            OptionsCodec.LegacyHidden result = OptionsCodec.readLegacyHidden(fixture(name));
            assertTrue(result.ids().isEmpty(), name);
            assertTrue(result.problems().isEmpty(), name);
        }
    }

    @Test
    void aCorruptOrWrongTypeHiddenFileImportsNothingAndSaysWhy() {
        for (String name : List.of("hidden-corrupt.json", "hidden-wrongtype.json")) {
            OptionsCodec.LegacyHidden result = OptionsCodec.readLegacyHidden(fixture(name));
            assertTrue(result.ids().isEmpty(), name);
            assertEquals(1, result.problems().size(), name);
        }
    }

    @Test
    void valuesRoundTripThroughTheTomlLines() {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("examplemod:unit", "percent");
        values.put("examplemod:rows", 5);
        values.put("examplemod:show_energy", true);
        List<String> lines = OptionsCodec.encode(values);
        assertEquals(List.of("examplemod:rows=5", "examplemod:show_energy=true", "examplemod:unit=percent"), lines);
        assertEquals(Map.of("examplemod:rows", "5", "examplemod:show_energy", "true", "examplemod:unit", "percent"),
                OptionsCodec.decode(lines));
    }

    @Test
    void aMalformedTomlLineIsSkipped() {
        assertEquals(Map.of("a:b", "1"), OptionsCodec.decode(List.of("no equals sign", "=5", "Bad Id=1", "a:b=1")));
        assertFalse(OptionsCodec.validId("Bad Id"));
    }
}
