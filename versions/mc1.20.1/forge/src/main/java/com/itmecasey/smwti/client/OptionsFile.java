package com.itmecasey.smwti.client;

import com.itmecasey.smwti.OptionsCodec;
import com.itmecasey.smwti.Smwti;
import com.itmecasey.smwti.SmwtiOptionsConfig;
import com.itmecasey.smwti.api.SettingValues;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * Connects the player's choices for the settings mods add (see {@link com.itmecasey.smwti.api.Setting})
 * to {@link SettingValues}. They are kept in {@link SmwtiOptionsConfig} ({@code smwti-options.toml}),
 * the loader's own config.
 *
 * <p><b>Migrating.</b> Builds before 2026.11.7 kept them in {@code config/smwti-options.json} and the
 * hidden list in {@code config/smwti-hidden.json}. When {@code smwti-options.toml} did not exist at
 * startup, {@link #migrate()} imports what those files hold. It only reads them: the old files are
 * never changed, moved or deleted. Values that are not valid are logged and left at their defaults.
 */
public final class OptionsFile {
    private static boolean migrated;

    private OptionsFile() {
    }

    private static Path legacy(String name) {
        return FMLPaths.CONFIGDIR.get().resolve(name);
    }

    private static String read(Path file) {
        try {
            return Files.isRegularFile(file) ? Files.readString(file, StandardCharsets.UTF_8) : null;
        } catch (IOException | RuntimeException e) {
            Smwti.LOGGER.warn("Could not read {}; nothing is imported from it", file, e);
            return null;
        }
    }

    /**
     * Imports the two old JSON files once, only when {@code smwti-options.toml} was just created.
     * Safe to call from either load method; it runs once per start.
     */
    public static synchronized void migrate() {
        if (migrated || !SmwtiOptionsConfig.fresh() || !SmwtiOptionsConfig.loaded()) {
            return;
        }
        migrated = true;
        Path optionsFile = legacy("smwti-options.json");
        String options = read(optionsFile);
        if (options != null) {
            OptionsCodec.LegacyOptions result = OptionsCodec.readLegacyOptions(options);
            result.problems().forEach(problem -> Smwti.LOGGER.warn("{}: {}; using the default", optionsFile, problem));
            SmwtiOptionsConfig.setValues(result.values());
            Smwti.LOGGER.info("Imported {} setting choice(s) from {} into smwti-options.toml; the old file is untouched",
                    result.values().size(), optionsFile);
        }
        Path hiddenFile = legacy("smwti-hidden.json");
        String hidden = read(hiddenFile);
        if (hidden != null) {
            OptionsCodec.LegacyHidden result = OptionsCodec.readLegacyHidden(hidden);
            result.problems().forEach(problem -> Smwti.LOGGER.warn("{}: {}; skipped", hiddenFile, problem));
            SmwtiOptionsConfig.setHidden(result.ids());
            Smwti.LOGGER.info("Imported {} hidden id(s) from {} into smwti-options.toml; the old file is untouched",
                    result.ids().size(), hiddenFile);
        }
        if (options != null || hidden != null) {
            SmwtiOptionsConfig.save();
        }
    }

    /** Reads the saved choices; a setting that is not listed stays at its default. */
    public static void load() {
        migrate();
        for (Map.Entry<String, String> entry : SmwtiOptionsConfig.values().entrySet()) {
            ResourceLocation id = ResourceLocation.tryParse(entry.getKey());
            if (id != null) {
                SettingValues.set(id, entry.getValue());
            }
        }
    }

    /** Writes every recorded choice. */
    public static void save() {
        Map<String, Object> values = new LinkedHashMap<>();
        SettingValues.all().forEach((id, value) -> values.put(id.toString(), value));
        SmwtiOptionsConfig.setValues(values);
        SmwtiOptionsConfig.save();
    }
}
