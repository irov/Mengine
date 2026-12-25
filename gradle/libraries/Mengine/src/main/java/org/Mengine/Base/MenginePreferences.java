package org.Mengine.Base;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import java.util.HashMap;
import java.util.Map;

public class MenginePreferences {
    public static final MengineTag TAG = MengineTag.of("MNGPreferences");

    protected static String NAME;
    protected static SharedPreferences PREFERENCES;
    protected static final Map<String, Object> SETTINGS = new HashMap<>();
    protected static final Object SETTINGS_SYNC = new Object();

    static public void initialize(@NonNull Context _context, @NonNull MengineTag _tag) {
        String packageName = _context.getPackageName();

        MenginePreferences.NAME = packageName + "." + _tag;
        MenginePreferences.PREFERENCES = _context.getSharedPreferences(MenginePreferences.NAME, Context.MODE_PRIVATE);

        Map<String, ?> settings = MenginePreferences.PREFERENCES.getAll();

        for (Map.Entry<String, ?> entry : settings.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();

            if (value instanceof Set<?> setValue) {
                value = Collections.unmodifiableSet(new HashSet<>(setValue));
            }

            MenginePreferences.SETTINGS.put(key, value);
        }
    }

    static public boolean hasPreference(@NonNull String _name) {
        synchronized (MenginePreferences.SETTINGS_SYNC) {
            boolean has = MenginePreferences.SETTINGS.containsKey(_name);

            return has;
        }
    }

    static public boolean getPreferenceBoolean(@NonNull String _name, boolean _defaultValue) {
        synchronized (MenginePreferences.SETTINGS_SYNC) {
            Boolean value = (Boolean)MenginePreferences.SETTINGS.getOrDefault(_name, _defaultValue);

            return Boolean.TRUE.equals(value);
        }
    }

    static public void setPreferenceBoolean(@NonNull String _name, boolean _value) {
        synchronized (MenginePreferences.SETTINGS_SYNC) {
            Boolean currentValue = (Boolean)MenginePreferences.SETTINGS.getOrDefault(_name, null);

            if (Objects.equals(currentValue, _value) == true) {
                return;
            }

            MenginePreferences.SETTINGS.put(_name, _value);
        }

        SharedPreferences.Editor editor = MenginePreferences.PREFERENCES.edit();
        editor.putBoolean(_name, _value);
        editor.apply();
    }

    static public boolean setPreferenceBooleanImmediately(@NonNull String _name, boolean _value) {
        synchronized (MenginePreferences.SETTINGS_SYNC) {
            MenginePreferences.SETTINGS.put(_name, _value);
        }

        SharedPreferences.Editor editor = MenginePreferences.PREFERENCES.edit();
        editor.putBoolean(_name, _value);

        return editor.commit();
    }

    static public long getPreferenceLong(@NonNull String _name, long _defaultValue) {
        synchronized (MenginePreferences.SETTINGS_SYNC) {
            Long value = (Long)MenginePreferences.SETTINGS.getOrDefault(_name, _defaultValue);

            return value.longValue();
        }
    }

    static public void setPreferenceLong(@NonNull String _name, long _value) {
        synchronized (MenginePreferences.SETTINGS_SYNC) {
            Long currentValue = (Long)MenginePreferences.SETTINGS.getOrDefault(_name, null);

            if (Objects.equals(currentValue, _value) == true) {
                return;
            }

            MenginePreferences.SETTINGS.put(_name, _value);
        }

        SharedPreferences.Editor editor = MenginePreferences.PREFERENCES.edit();
        editor.putLong(_name, _value);
        editor.apply();
    }

    static public long addPreferenceLong(@NonNull String _name, long _value) {
        long newValue;
        synchronized (MenginePreferences.SETTINGS_SYNC) {
            long currentValue = (Long)MenginePreferences.SETTINGS.getOrDefault(_name, 0L);

            if (_value == 0L) {
                return currentValue;
            }

            newValue = currentValue + _value;

            MenginePreferences.SETTINGS.put(_name, newValue);
        }

        SharedPreferences.Editor editor = MenginePreferences.PREFERENCES.edit();
        editor.putLong(_name, newValue);
        editor.apply();

        return newValue;
    }

    static public String getPreferenceString(@NonNull String _name, String _defaultValue) {
        synchronized (MenginePreferences.SETTINGS_SYNC) {
            String value = (String)MenginePreferences.SETTINGS.getOrDefault(_name, _defaultValue);

            return value;
        }
    }

    static public void setPreferenceString(@NonNull String _name, String _value) {
        synchronized (MenginePreferences.SETTINGS_SYNC) {
            String currentValue = (String)MenginePreferences.SETTINGS.getOrDefault(_name, null);

            if (Objects.equals(currentValue, _value) == true) {
                return;
            }

            MenginePreferences.SETTINGS.put(_name, _value);
        }

        SharedPreferences.Editor editor = MenginePreferences.PREFERENCES.edit();
        editor.putString(_name, _value);
        editor.apply();
    }

    @SuppressWarnings("unchecked")
    static public Set<String> getPreferenceStrings(@NonNull String _name, Set<String> _defaultValue) {
        synchronized (MenginePreferences.SETTINGS_SYNC) {
            Set<String> value = (Set<String>)MenginePreferences.SETTINGS.getOrDefault(_name, _defaultValue);

            return value;
        }
    }

    @SuppressWarnings("unchecked")
    static public void setPreferenceStrings(@NonNull String _name, Set<String> _value) {
        Set<String> strings = null;

        if (_value != null) {
            strings = Collections.unmodifiableSet(new HashSet<>(_value));
        }

        synchronized (MenginePreferences.SETTINGS_SYNC) {
            Set<String> currentValue = (Set<String>)MenginePreferences.SETTINGS.getOrDefault(_name, null);

            if (Objects.equals(currentValue, strings) == true) {
                return;
            }

            MenginePreferences.SETTINGS.put(_name, strings);

            SharedPreferences.Editor editor = MenginePreferences.PREFERENCES.edit();
            editor.putStringSet(_name, strings);
            editor.apply();
        }
    }

    @SuppressWarnings("unchecked")
    static public void addPreferenceStrings(@NonNull String _name, Collection<String> _value) {
        synchronized (MenginePreferences.SETTINGS_SYNC) {
            Set<String> currentValue = (Set<String>)MenginePreferences.SETTINGS.getOrDefault(_name, null);

            Set<String> newValue = new HashSet<>();

            if (currentValue != null) {
                newValue.addAll(currentValue);
            }

            newValue.addAll(_value);

            Set<String> strings = Collections.unmodifiableSet(newValue);

            MenginePreferences.SETTINGS.put(_name, strings);

            SharedPreferences.Editor editor = MenginePreferences.PREFERENCES.edit();
            editor.putStringSet(_name, strings);
            editor.apply();
        }
    }

    @SuppressWarnings("unchecked")
    static public void removePreferenceStrings(@NonNull String _name, Collection<String> _value) {
        synchronized (MenginePreferences.SETTINGS_SYNC) {
            Set<String> currentValue = (Set<String>)MenginePreferences.SETTINGS.getOrDefault(_name, null);

            if (currentValue == null) {
                return;
            }

            Set<String> newValue = new HashSet<>(currentValue);

            if (newValue.removeAll(_value) == false) {
                return;
            }

            Set<String> strings = Collections.unmodifiableSet(newValue);

            MenginePreferences.SETTINGS.put(_name, strings);

            SharedPreferences.Editor editor = MenginePreferences.PREFERENCES.edit();
            editor.putStringSet(_name, strings);
            editor.apply();
        }
    }

    static public <T extends Enum<T>> T getPreferenceEnum(@NonNull String _name, Class<T> _enumType, T _defaultValue) {
        String value = MenginePreferences.getPreferenceString(_name, null);

        if (value == null) {
            return _defaultValue;
        }

        try {
            T enumValue = Enum.valueOf(_enumType, value);

            return enumValue;
        } catch (final IllegalArgumentException e) {
            MengineLog.logError(TAG, "invalid get preference: %s enum: %s e: %s"
                , MenginePreferences.NAME
                , _name
                , e.getMessage()
            );

            return _defaultValue;
        }
    }

    static public void setPreferenceEnum(@NonNull String _name, Enum<?> _value) {
        String valueName = _value.name();

        MenginePreferences.setPreferenceString(_name, valueName);
    }

    static public MengineBundle getPreferenceBundle(@NonNull String _name, Supplier<MengineBundle> _defaultValue) {
        JSONObject json = MenginePreferences.getPreferenceJSON(_name, null);

        if (json == null) {
            return _defaultValue != null ? _defaultValue.get() : null;
        }

        MengineBundle bundle = new MengineBundle(json);

        return bundle;
    }

    static public void copyPreferenceBundle(@NonNull String _name, @NonNull MengineBundle _bundle) {
        JSONObject json = MenginePreferences.getPreferenceJSON(_name, null);

        if (json == null) {
            return;
        }

        _bundle.putAll(json);
    }

    static public void setPreferenceBundle(@NonNull String _name, @NonNull MengineBundle _value) {
        JSONObject json = _value.getJSONObject();

        MenginePreferences.setPreferenceJSON(_name, json);
    }

    static public JSONObject getPreferenceJSON(@NonNull String _name, Supplier<? extends JSONObject> _defaultValue) {
        String value = MenginePreferences.getPreferenceString(_name, null);

        if (value == null) {
            return _defaultValue != null ? _defaultValue.get() : null;
        }

        try {
            JSONObject json = new JSONObject(value);

            return json;
        } catch (final JSONException e) {
            MengineLog.logError(TAG, "invalid get preference: %s json: %s e: %s"
                , MenginePreferences.NAME
                , _name
                , e.getMessage()
            );

            return _defaultValue != null ? _defaultValue.get() : null;
        }
    }

    static public void setPreferenceJSON(@NonNull String _name, JSONObject _value) {
        String jsonString = MengineUtils.jsonStringFromJSONObject(_value);

        if (jsonString == null) {
            return;
        }

        MenginePreferences.setPreferenceString(_name, jsonString);
    }

    static public void setPreferences(@NonNull Map<String, ?> _preferences) {
        SharedPreferences.Editor editor = MenginePreferences.PREFERENCES.edit();

        synchronized (MenginePreferences.SETTINGS_SYNC) {
            for (Map.Entry<String, ?> entry : _preferences.entrySet()) {
                String key = entry.getKey();
                Object value = entry.getValue();

                if (value instanceof Integer integerValue) {
                    value = integerValue.longValue();
                }

                if (value instanceof Boolean booleanValue) {
                    editor.putBoolean(key, booleanValue);
                } else if (value instanceof Long longValue) {
                    editor.putLong(key, longValue);
                } else if (value instanceof String stringValue) {
                    editor.putString(key, stringValue);
                } else {
                    MengineLog.logError(TAG, "unsupported preference type: %s key: %s value: %s"
                        , MenginePreferences.NAME
                        , key
                        , value
                    );

                    continue;
                }

                MenginePreferences.SETTINGS.put(key, value);
            }

            editor.apply();
        }
    }

    static public void setPreferences(@NonNull MengineBundle _preferences) {
        Map<String, Object> preferencesMap = new HashMap<>();

        for (String key : _preferences.keys()) {
            Object value = _preferences.getValue(key);
            preferencesMap.put(key, value);
        }

        MenginePreferences.setPreferences(preferencesMap);
    }

    static public void removePreference(@NonNull String _name) {
        synchronized (MenginePreferences.SETTINGS_SYNC) {
            MenginePreferences.SETTINGS.remove(_name);
        }

        SharedPreferences.Editor editor = MenginePreferences.PREFERENCES.edit();
        editor.remove(_name);
        editor.apply();
    }

    static public boolean removePreferenceImmediately(@NonNull String _name) {
        synchronized (MenginePreferences.SETTINGS_SYNC) {
            MenginePreferences.SETTINGS.remove(_name);
        }

        SharedPreferences.Editor editor = MenginePreferences.PREFERENCES.edit();
        editor.remove(_name);

        return editor.commit();
    }

    static public void clearPreferences() {
        synchronized (MenginePreferences.SETTINGS_SYNC) {
            MenginePreferences.SETTINGS.clear();
        }

        SharedPreferences.Editor editor = MenginePreferences.PREFERENCES.edit();
        editor.clear();
        editor.apply();
    }
}
