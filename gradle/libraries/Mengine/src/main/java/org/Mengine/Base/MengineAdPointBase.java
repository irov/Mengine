package org.Mengine.Base;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONObject;

public class MengineAdPointBase {
    public static final MengineTag TAG = MengineTag.of("MNGAdBasePoint");

    protected final String m_name;

    protected final int m_id;
    protected final boolean m_enabled;

    protected final String m_cooldownGroupName;

    protected MengineAdAttempts m_attempts;
    protected MengineAdCooldown m_cooldown;

    protected long m_lastShowTime;

    MengineAdPointBase(@NonNull String _name, @NonNull JSONObject _values) {
        m_name = _name;

        m_id = this.parseAdPointInteger(_values, "id", false, 1, null, null);
        m_enabled = this.parseAdPointBoolean(_values, "enable", true, false);

        m_cooldownGroupName = this.parseAdPointString(_values, "trigger_cooldown_group", false, null);

        m_lastShowTime = 0;
    }

    public String getName() {
        return m_name;
    }

    public void setAttempts(MengineAdAttempts _attempts) {
        m_attempts = _attempts;
    }

    public MengineAdAttempts getAttempts() {
        return m_attempts;
    }

    public String getCooldownGroupName() {
        return m_cooldownGroupName;
    }

    public void setCooldown(MengineAdCooldown _cooldown) {
        m_cooldown = _cooldown;
    }

    public MengineAdCooldown getCooldown() {
        return m_cooldown;
    }

    protected boolean parseAdPointBoolean(@NonNull JSONObject _values, @NonNull String _key, boolean _required, boolean _defaultValue) {
        if (_values.has(_key) == false) {
            if (_required == true) {
                MengineLog.logError(TAG, "%s attribute %s is required"
                    , m_name
                    , _key
                );
            }

            return _defaultValue;
        }

        Object value = _values.opt(_key);

        if (value instanceof Boolean == false) {
            MengineLog.logError(TAG, "%s attribute %s must be a boolean, but not a %s"
                , m_name
                , _key
                , value.getClass().getSimpleName()
            );

            return _defaultValue;
        }

        return (boolean)value;
    }

    // Bounds are inclusive; null disables the corresponding bound.
    protected int parseAdPointInteger(@NonNull JSONObject _values, @NonNull String _key, boolean _required, int _defaultValue, @Nullable Integer _minValue, @Nullable Integer _maxValue) {
        if (_values.has(_key) == false) {
            if (_required == true) {
                MengineLog.logError(TAG, "%s attribute %s is required"
                    , m_name
                    , _key
                );
            }

            return _defaultValue;
        }

        Object value = _values.opt(_key);

        if (value instanceof Integer == false) {
            MengineLog.logError(TAG, "%s attribute %s must be an integer, but not a %s"
                , m_name
                , _key
                , value.getClass().getSimpleName()
            );

            return _defaultValue;
        }

        int result = (int)value;

        if (_minValue != null && result < _minValue) {
            MengineLog.logError(TAG, "%s attribute %s must be >= %d, but got %d; using default %d"
                , m_name
                , _key
                , _minValue
                , result
                , _defaultValue
            );

            return _defaultValue;
        }

        if (_maxValue != null && result > _maxValue) {
            MengineLog.logError(TAG, "%s attribute %s must be <= %d, but got %d; using default %d"
                , m_name
                , _key
                , _maxValue
                , result
                , _defaultValue
            );

            return _defaultValue;
        }

        return result;
    }

    protected long parseAdPointLong(@NonNull JSONObject _values, @NonNull String _key, boolean _required, long _defaultValue, @Nullable Long _minValue, @Nullable Long _maxValue) {
        if (_values.has(_key) == false) {
            if (_required == true) {
                MengineLog.logError(TAG, "%s attribute %s is required"
                    , m_name
                    , _key
                );
            }

            return _defaultValue;
        }

        Object value = _values.opt(_key);
        long result;

        if (value instanceof Integer == true) {
            result = (int)value;
        } else if (value instanceof Long == true) {
            result = (long)value;
        } else {
            Class<?> valueClass = value.getClass();
            String valueClassName = valueClass.getSimpleName();

            MengineLog.logError(TAG, "%s attribute %s must be an integer or a long, but not a %s"
                , m_name
                , _key
                , valueClassName
            );

            return _defaultValue;
        }

        if (_minValue != null && result < _minValue) {
            MengineLog.logError(TAG, "%s attribute %s must be >= %d, but got %d; using default %d"
                , m_name
                , _key
                , _minValue
                , result
                , _defaultValue
            );

            return _defaultValue;
        }

        if (_maxValue != null && result > _maxValue) {
            MengineLog.logError(TAG, "%s attribute %s must be <= %d, but got %d; using default %d"
                , m_name
                , _key
                , _maxValue
                , result
                , _defaultValue
            );

            return _defaultValue;
        }

        return result;
    }

    // JSON, default value and bounds are seconds; the result is milliseconds.
    protected long parseAdPointTime(@NonNull JSONObject _values, @NonNull String _key, boolean _required, long _defaultValue, @Nullable Long _minValue, @Nullable Long _maxValue) {
        long value = this.parseAdPointLong(_values, _key, _required, _defaultValue, _minValue, _maxValue);

        long time = value * 1000;

        return time;
    }

    protected String parseAdPointString(@NonNull JSONObject _values, @NonNull String _key, boolean _required, String _defaultValue) {
        if (_values.has(_key) == false) {
            if (_required == true) {
                MengineLog.logError(TAG, "%s attribute %s is required"
                    , m_name
                    , _key
                );
            }

            return _defaultValue;
        }

        Object value = _values.opt(_key);

        if (value instanceof String == false && value != null) {
            MengineLog.logError(TAG, "%s attribute %s must be a string or null, but not a %s"
                , m_name
                , _key
                , value.getClass().getSimpleName()
            );

            return _defaultValue;
        }

        return (String)value;
    }

    public boolean isEnabled() {
        return m_enabled;
    }

    public long getLastShowTime() {
        return m_lastShowTime;
    }

    public void showAd() {
        m_lastShowTime = MengineUtils.getTimestamp();

        m_cooldown.resetShownTimestamp();
    }
}