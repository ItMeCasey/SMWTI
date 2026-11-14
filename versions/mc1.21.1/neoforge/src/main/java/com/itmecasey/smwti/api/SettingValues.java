package com.itmecasey.smwti.api;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;

/**
 * The player's choices for the settings mods register (see {@link Setting}), by setting id. A value
 * is a {@link Boolean}, an {@link Integer} or a {@link String} depending on the kind of setting.
 * The client fills this from {@code config/smwti-options.toml} and the settings screen; mods never
 * write to it, they ask their {@link Setting}.
 */
public final class SettingValues {
    private static final Map<ResourceLocation, Object> VALUES = new ConcurrentHashMap<>();

    private SettingValues() {
    }

    /** The recorded value, or {@code null} when the player has not chosen. */
    static Object get(ResourceLocation id) {
        return VALUES.get(id);
    }

    /** The recorded value as a flag; the text true or false (from the config file) counts too, anything else is null. */
    static Boolean getBoolean(ResourceLocation id) {
        Object value = VALUES.get(id);
        if (value instanceof Boolean flag) {
            return flag;
        }
        if (value instanceof String text && (text.equals("true") || text.equals("false"))) {
            return Boolean.valueOf(text);
        }
        return null;
    }

    /** The recorded value as a whole number; a numeric text (from the config file) counts too, anything else is null. */
    static Integer getInt(ResourceLocation id) {
        Object value = VALUES.get(id);
        if (value instanceof Integer number) {
            return number;
        }
        if (value instanceof String text) {
            try {
                return Integer.valueOf(text.trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    /** The recorded value as a text, or null. */
    static String getString(ResourceLocation id) {
        return VALUES.get(id) instanceof String text ? text : null;
    }

    /** Records the player's choice; called by the settings screen and the file loader. */
    public static void set(ResourceLocation id, Object value) {
        VALUES.put(id, value);
    }

    /** Every recorded choice, for saving. */
    public static Map<ResourceLocation, Object> all() {
        return VALUES;
    }
}
