package com.itmecasey.smwti;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.loading.FMLPaths;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

/**
 * The player's own choices, stored in {@code smwti-options.toml}: the values of the settings other
 * mods add to the settings screen (see {@link com.itmecasey.smwti.api.Setting}) and the blocks and
 * entity types the player hid from the overlay. Both are lists, because the settings mods add are
 * not known when the loader builds the config spec: a spec cannot gain keys later, so each choice
 * is one {@code "namespace:path=value"} line and the list can hold any number of them.
 *
 * <p>Before 2026.11.7 these lived in {@code config/smwti-options.json} and
 * {@code config/smwti-hidden.json}. The first time this file is created, {@code OptionsFile} imports
 * those two files if they exist and never changes or deletes them.
 */
public final class SmwtiOptionsConfig {
    /** The config file name inside {@code config/}. */
    public static final String FILE = "smwti-options.toml";

    /**
     * Whether {@code smwti-options.toml} did not exist when the mod was constructed, which is before
     * the loader creates it. Set when this class is first used, from the mod constructor.
     */
    private static final boolean FRESH = !Files.exists(FMLPaths.CONFIGDIR.get().resolve(FILE));

    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> VALUES = BUILDER
            .comment("The choices for the settings other mods add to SMWTI's settings screen, one \"namespace:path=value\" line each: true or false, a whole number, or a choice name. Change them in the settings screen; a setting that is not listed has its default.")
            .defineListAllowEmpty("values", List.<String>of(), value -> value instanceof String text && text.indexOf('=') > 0);

    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> HIDDEN = BUILDER
            .comment("Blocks and entity types you hid from the overlay, by id: [\"minecraft:chest\", \"minecraft:cow\"]. The hide key and the settings screen edit this list.")
            .defineListAllowEmpty("hidden", List.<String>of(), value -> value instanceof String text && OptionsCodec.validId(text));

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private SmwtiOptionsConfig() {
    }

    /** Whether the file was missing at startup, so old files should be imported. */
    public static boolean fresh() {
        return FRESH;
    }

    /** Whether the loader has read the file. */
    public static boolean loaded() {
        return SPEC.isLoaded();
    }

    /** The saved setting choices, id to text. */
    public static Map<String, String> values() {
        return SPEC.isLoaded() ? OptionsCodec.decode(VALUES.get()) : Map.of();
    }

    /** Replaces the saved setting choices; call {@link #save()} to write the file. */
    public static void setValues(Map<String, ?> values) {
        if (SPEC.isLoaded()) {
            VALUES.set(OptionsCodec.encode(values));
        }
    }

    /** The ids the player hid. */
    public static List<String> hidden() {
        return SPEC.isLoaded() ? List.copyOf(HIDDEN.get()) : List.of();
    }

    /** Replaces the hidden ids; call {@link #save()} to write the file. */
    public static void setHidden(List<String> ids) {
        if (SPEC.isLoaded()) {
            HIDDEN.set(ids);
        }
    }

    /** Writes the file. */
    public static void save() {
        if (SPEC.isLoaded()) {
            SPEC.save();
        }
    }
}
