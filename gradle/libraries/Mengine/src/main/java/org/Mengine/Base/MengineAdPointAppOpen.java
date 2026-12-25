package org.Mengine.Base;

import androidx.annotation.NonNull;

import org.json.JSONObject;

public class MengineAdPointAppOpen extends MengineAdPointBase {
    public static final MengineTag TAG = MengineTag.of("MNGAdPointAppOpen");

    protected final long m_timeSleep;
    protected final int m_actionOffset;
    protected final int m_actionCooldown;
    protected final long m_timeOffset;
    protected final long m_timeCooldown;
    protected final long m_installTimeOffset;
    protected final long m_sessionOffset;

    MengineAdPointAppOpen(@NonNull String _name, @NonNull JSONObject _values) {
        super(_name, _values);

        m_timeSleep = this.parseAdPointTime(_values, "time_sleep", false, -1, null, null);
        m_actionOffset = this.parseAdPointInteger(_values, "trigger_action_offset", false, -1, null, null);
        m_actionCooldown = this.parseAdPointInteger(_values, "trigger_action_cooldown", false, -1, null, null);
        m_timeOffset = this.parseAdPointTime(_values, "trigger_time_offset", false, -1, null, null);
        m_timeCooldown = this.parseAdPointTime(_values, "trigger_time_cooldown", false, -1, null, null);
        m_installTimeOffset = this.parseAdPointTime(_values, "trigger_install_time_offset", false, 600, null, null);
        m_sessionOffset = this.parseAdPointLong(_values, "trigger_session_offset", false, -1, null, null);
    }

    public long getTimeSleep() {
        return m_timeSleep;
    }

    public int getActionOffset() {
        return m_actionOffset;
    }

    public int getActionCooldown() {
        return m_actionCooldown;
    }

    public long getTimeOffset() {
        return m_timeOffset;
    }

    public long getTimeCooldown() {
        return m_timeCooldown;
    }

    public long getInstallTimeOffset() {
        return m_installTimeOffset;
    }

    public long getSessionOffset() {
        return m_sessionOffset;
    }

    public boolean canYouShowAd(@NonNull MengineApplication _application, long _timeStop) {
        if (BuildConfig.DEBUG == true) {
            if (MengineUtils.hasOption(_application, "adservice.always_appopen_point") == true) {
                return true;
            }

            if (MengineUtils.hasOption(_application, "adservice.always_appopen_point." + m_name) == true) {
                return true;
            }
        }

        if (m_enabled == false) {
            return false;
        }

        if (m_sessionOffset > 0) {
            long sessionIndex = _application.getSessionIndex();

            if (sessionIndex < m_sessionOffset) {
                return false;
            }
        }

        int attempt = m_attempts.incrementAttempts();

        if (m_actionOffset >= 0 && attempt < m_actionOffset) {
            return false;
        }

        if (m_actionCooldown > 0) {
            if (m_actionOffset >= 0) {
                if ((attempt - m_actionOffset) % m_actionCooldown != 0) {
                    return false;
                }
            } else {
                if (attempt % m_actionCooldown != 0) {
                    return false;
                }
            }
        }

        long currentTimestamp = MengineUtils.getTimestamp();

        if (m_installTimeOffset > 0) {
            long installTimestamp = _application.getInstallTimestamp();

            if (currentTimestamp - installTimestamp < m_installTimeOffset) {
                return false;
            }
        }

        if (m_timeOffset > 0) {
            long sessionTimestamp = _application.getSessionTimestamp();

            if (currentTimestamp - sessionTimestamp < m_timeOffset) {
                return false;
            }
        }

        long cooldownTimestamp = m_cooldown.getLastShownTimestamp();

        if (m_timeCooldown > 0) {
            if (currentTimestamp - cooldownTimestamp < m_timeCooldown) {
                return false;
            }
        }

        if (m_timeSleep >= 0) {
            if (m_timeSleep > _timeStop) {
                return false;
            }
        }

        return true;
    }
}