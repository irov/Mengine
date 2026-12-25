package org.Mengine.Base;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Iterator;
import java.util.Map;

public final class MengineBundle {
    private static final MengineTag TAG = MengineTag.of("MNGBundle");

    private final JSONObject m_values;

    public MengineBundle() {
        this(new JSONObject());
    }

    MengineBundle(@NonNull JSONObject _values) {
        m_values = _values;
    }

    @NonNull
    JSONObject getJSONObject() {
        return m_values;
    }

    public boolean containsKey(@NonNull String _name) {
        if (m_values.has(_name) == false) {
            return false;
        }

        return true;
    }

    @NonNull
    public Iterable<String> keys() {
        Iterable<String> keys = m_values::keys;

        return keys;
    }

    @Nullable
    Object getValue(@NonNull String _name) {
        Object value = m_values.opt(_name);

        if (value == JSONObject.NULL) {
            return null;
        }

        return value;
    }

    private void putValue(@NonNull String _name, @Nullable Object _value) {
        try {
            m_values.put(_name, _value);
        } catch (final JSONException e) {
            MengineLog.logException(TAG, e, Map.of("key", _name));
        }
    }

    void putAll(@NonNull JSONObject _values) {
        Iterator<String> keys = _values.keys();

        while (keys.hasNext() == true) {
            String key = keys.next();
            Object value = _values.opt(key);

            if (value == JSONObject.NULL) {
                continue;
            }

            this.putValue(key, value);
        }
    }

    public void putBoolean(@NonNull String _name, boolean _value) {
        this.putValue(_name, _value);
    }

    public boolean getBoolean(@NonNull String _name, boolean _defaultValue) {
        Object value = m_values.opt(_name);

        if (value instanceof Boolean booleanValue) {
            return booleanValue;
        }

        return _defaultValue;
    }

    public void putInt(@NonNull String _name, int _value) {
        this.putValue(_name, _value);
    }

    public int getInt(@NonNull String _name, int _defaultValue) {
        long value = this.getLong(_name, _defaultValue);

        if (value < Integer.MIN_VALUE) {
            return _defaultValue;
        }

        if (value > Integer.MAX_VALUE) {
            return _defaultValue;
        }

        return (int)value;
    }

    public void putLong(@NonNull String _name, long _value) {
        this.putValue(_name, _value);
    }

    public long getLong(@NonNull String _name, long _defaultValue) {
        Object value = m_values.opt(_name);
        long longValue = MengineBundle.getLongValue(value, _defaultValue);

        return longValue;
    }

    static long getLongValue(@Nullable Object _value, long _defaultValue) {
        if (_value instanceof Long longValue) {
            return longValue;
        }

        // JSON numbers in the int range are parsed as Integer.
        if (_value instanceof Integer integerValue) {
            return integerValue;
        }

        return _defaultValue;
    }

    public void putDouble(@NonNull String _name, double _value) {
        this.putValue(_name, _value);
    }

    public double getDouble(@NonNull String _name, double _defaultValue) {
        Object value = m_values.opt(_name);

        if (value instanceof Number number) {
            double doubleValue = number.doubleValue();

            return doubleValue;
        }

        return _defaultValue;
    }

    public void putString(@NonNull String _name, @Nullable String _value) {
        this.putValue(_name, _value);
    }

    @Nullable
    public String getString(@NonNull String _name, @Nullable String _defaultValue) {
        Object value = m_values.opt(_name);

        if (value instanceof String stringValue) {
            return stringValue;
        }

        return _defaultValue;
    }

    public void putBundle(@NonNull String _name, @NonNull MengineBundle _value) {
        this.putValue(_name, _value.m_values);
    }

    @Nullable
    public MengineBundle getBundle(@NonNull String _name) {
        JSONObject values = m_values.optJSONObject(_name);

        if (values == null) {
            return null;
        }

        MengineBundle bundle = new MengineBundle(values);

        return bundle;
    }

    @NonNull
    @Override
    public String toString() {
        String json = MengineUtils.jsonStringFromJSONObject(m_values);

        if (json == null) {
            return "{}";
        }

        return json;
    }
}
