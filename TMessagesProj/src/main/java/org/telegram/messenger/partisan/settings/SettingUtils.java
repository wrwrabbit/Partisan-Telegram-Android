package org.telegram.messenger.partisan.settings;

import android.content.SharedPreferences;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class SettingUtils {
    public static List<Setting<?>> getAllSettings(Class<?> settingsClass) {
        List<Setting<?>> settings = new ArrayList<>();
        for (Field field : settingsClass.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) && Setting.class.isAssignableFrom(field.getType())) {
                try {
                    settings.add((Setting<?>) field.get(settingsClass));
                } catch (IllegalAccessException e) {
                    throw new RuntimeException(e);
                }
            }
        }
        return settings;
    }

    public static List<String> getAllSettingKeys(Class<?>... settingsClasses) {
        List<String> keys = new ArrayList<>();
        for (Class<?> settingsClass : settingsClasses) {
            for (Setting<?> setting : getAllSettings(settingsClass)) {
                keys.add(setting.getKey());
            }
        }
        return keys;
    }

    public static boolean migratePreferences(SharedPreferences from, SharedPreferences to, Collection<String> keys) {
        Map<String, ?> allFrom = from.getAll();
        SharedPreferences.Editor toEditor = to.edit();
        SharedPreferences.Editor fromEditor = from.edit();
        boolean hasCopied = false;
        boolean hasToRemove = false;

        for (String key : keys) {
            if (!allFrom.containsKey(key)) {
                continue;
            }
            if (!to.contains(key)) {
                if (putPreferenceValue(toEditor, key, allFrom.get(key))) {
                    hasCopied = true;
                }
            }
            fromEditor.remove(key);
            hasToRemove = true;
        }

        if (hasCopied) {
            if (!toEditor.commit()) {
                return false;
            }
        }
        if (hasToRemove) {
            fromEditor.apply();
        }
        return hasCopied;
    }

    private static boolean putPreferenceValue(SharedPreferences.Editor editor, String key, Object value) {
        if (value instanceof Boolean) {
            editor.putBoolean(key, (Boolean) value);
        } else if (value instanceof Integer) {
            editor.putInt(key, (Integer) value);
        } else if (value instanceof Long) {
            editor.putLong(key, (Long) value);
        } else if (value instanceof Float) {
            editor.putFloat(key, (Float) value);
        } else if (value instanceof String) {
            editor.putString(key, (String) value);
        } else if (value instanceof Set<?>) {
            Set<String> stringSet = new HashSet<>();
            for (Object item : (Set<?>) value) {
                if (item instanceof String) {
                    stringSet.add((String) item);
                }
            }
            editor.putStringSet(key, stringSet);
        } else {
            return false;
        }
        return true;
    }
}
