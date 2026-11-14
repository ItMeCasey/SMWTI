package com.itmecasey.smwti.client;

import com.electronwill.nightconfig.toml.TomlParser;
import com.itmecasey.smwti.OptionsCodec;
import com.itmecasey.smwti.OptionsMigration;
import com.itmecasey.smwti.Smwti;
import com.itmecasey.smwti.SmwtiOptionsConfig;
import com.itmecasey.smwti.api.SettingValues;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * Connects the player's choices for the settings mods add (see {@link com.itmecasey.smwti.api.Setting})
 * to {@link SettingValues}. They are kept in {@link SmwtiOptionsConfig} ({@code smwti-options.toml}),
 * the loader's own config.
 *
 * <p><b>Migrating.</b> Builds before 2026.11.7 kept them in {@code config/smwti-options.json} and the
 * hidden list in {@code config/smwti-hidden.json}. When {@code smwti-options.toml} did not exist at
 * startup, {@link #migrate()} imports both. {@code smwti-options.json} is then moved to
 * {@code smwti-options.json.back} by {@link OptionsMigration} (only after the values were written
 * and read back, and never if the file is broken or only partly readable). {@code smwti-hidden.json}
 * is only read, never changed.
 */
public final class OptionsFile {
    private static boolean migrated;

    private OptionsFile() {
    }

    private static Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    private static String read(Path file) {
        try {
            return Files.isRegularFile(file) ? Files.readString(file, StandardCharsets.UTF_8) : null;
        } catch (IOException | RuntimeException e) {
            Smwti.LOGGER.warn("Could not read {}; nothing is imported from it", file, e);
            return null;
        }
    }

    /** Writes the migrated values to the config file and reads the file back from disk. */
    private static final OptionsMigration.Store STORE = new OptionsMigration.Store() {
        @Override
        public void write(Map<String, Object> values) {
            SmwtiOptionsConfig.setValues(values);
            SmwtiOptionsConfig.save();
        }

        @Override
        public List<String> readBack() throws IOException {
            try (Reader reader = Files.newBufferedReader(configDir().resolve(SmwtiOptionsConfig.FILE), StandardCharsets.UTF_8)) {
                Object lines = new TomlParser().parse(reader).get("values");
                List<String> result = new ArrayList<>();
                if (lines instanceof List<?> list) {
                    for (Object line : list) {
                        result.add(String.valueOf(line));
                    }
                }
                return result;
            }
        }
    };

    /**
     * Imports the old files once, only when {@code smwti-options.toml} was just created. Safe to
     * call from either load method; it runs once per start.
     */
    public static synchronized void migrate() {
        if (migrated || !SmwtiOptionsConfig.fresh() || !SmwtiOptionsConfig.loaded()) {
            return;
        }
        migrated = true;
        Path hiddenFile = configDir().resolve("smwti-hidden.json");
        String hidden = read(hiddenFile);
        if (hidden != null) {
            OptionsCodec.LegacyHidden result = OptionsCodec.readLegacyHidden(hidden);
            result.problems().forEach(problem -> Smwti.LOGGER.warn("{}: {}; skipped", hiddenFile, problem));
            SmwtiOptionsConfig.setHidden(result.ids());
            SmwtiOptionsConfig.save();
            Smwti.LOGGER.info("Imported {} hidden id(s) from {} into smwti-options.toml; that file is left as it is",
                    result.ids().size(), hiddenFile);
        }
        Path optionsFile = configDir().resolve("smwti-options.json");
        String version = ModList.get().getModContainerById(Smwti.MODID)
                .map(container -> container.getModInfo().getVersion().toString()).orElse("unknown");
        OptionsMigration.Outcome outcome = OptionsMigration.migrate(optionsFile, version, LocalDate.now().toString(),
                "config/" + SmwtiOptionsConfig.FILE, STORE);
        switch (outcome.result()) {
            case MOVED -> Smwti.LOGGER.info("Migrated {} setting choice(s): old file {} moved to {}, new config {}",
                    outcome.imported(), optionsFile, outcome.backup(), configDir().resolve(SmwtiOptionsConfig.FILE));
            case KEPT_UNREADABLE, KEPT_FAILED -> Smwti.LOGGER.warn("{}: {}; the file is left where it is and the settings it could not give use their defaults",
                    optionsFile, outcome.message());
            case NOTHING -> {
            }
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
