package com.itmecasey.smwti.client;

import com.itmecasey.smwti.SmwtiOptionsConfig;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;

/**
 * The blocks and entity types the player hid from the overlay in the game (the hide key, or the
 * settings screen), kept as a list of registry ids in {@code smwti-options.toml} (see
 * {@link SmwtiOptionsConfig}). They add to what resource packs hide (see {@link PackRules}); the
 * player can show any of them again from the settings. Builds before 2026.11.7 kept this list in
 * {@code config/smwti-hidden.json}; {@link OptionsFile#migrate()} imports it once.
 */
public final class UserHidden {
    private static final TreeSet<String> HIDDEN = new TreeSet<>();

    private UserHidden() {
    }

    /** Reads the saved list; an empty or missing list hides nothing. */
    public static synchronized void load() {
        OptionsFile.migrate();
        HIDDEN.clear();
        HIDDEN.addAll(SmwtiOptionsConfig.hidden());
    }

    private static void save() {
        SmwtiOptionsConfig.setHidden(new ArrayList<>(HIDDEN));
        SmwtiOptionsConfig.save();
    }

    /** Whether the player hid the thing with this registry id. */
    public static synchronized boolean contains(String id) {
        return HIDDEN.contains(id);
    }

    /** Hides a block or entity type. */
    public static synchronized void add(String id) {
        if (HIDDEN.add(id)) {
            save();
        }
    }

    /** Shows a hidden block or entity type again. */
    public static synchronized void remove(String id) {
        if (HIDDEN.remove(id)) {
            save();
        }
    }

    /** The hidden ids in alphabetical order. */
    public static synchronized List<String> all() {
        return Collections.unmodifiableList(new ArrayList<>(HIDDEN));
    }
}
