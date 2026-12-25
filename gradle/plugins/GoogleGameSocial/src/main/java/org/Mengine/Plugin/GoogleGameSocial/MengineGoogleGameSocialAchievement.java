package org.Mengine.Plugin.GoogleGameSocial;

import androidx.annotation.NonNull;

import com.google.android.gms.games.achievement.Achievement;

import org.json.JSONException;
import org.json.JSONObject;

public final class MengineGoogleGameSocialAchievement {
    private final String m_id;
    private String m_name;
    private String m_description;
    private int m_state;
    private int m_type;
    private long m_xpValue;
    private long m_lastUpdatedTimestamp;
    private int m_currentSteps;
    private int m_totalSteps;

    public MengineGoogleGameSocialAchievement(@NonNull Achievement _achievement) {
        m_id = _achievement.getAchievementId();

        this.updateFromAchievement(_achievement);
    }

    private MengineGoogleGameSocialAchievement(@NonNull String _achievementId) {
        m_id = _achievementId;

        m_name = "";
        m_description = "";
        m_state = Achievement.STATE_HIDDEN;
        m_type = Achievement.TYPE_STANDARD;
        m_xpValue = 0L;
        m_lastUpdatedTimestamp = 0L;
        m_currentSteps = 0;
        m_totalSteps = 0;
    }

    public static MengineGoogleGameSocialAchievement placeholder(@NonNull String _achievementId) {
        return new MengineGoogleGameSocialAchievement(_achievementId);
    }

    public void updateFromAchievement(@NonNull Achievement _achievement) {
        m_name = _achievement.getName();
        m_description = _achievement.getDescription();
        m_state = _achievement.getState();
        m_type = _achievement.getType();
        m_xpValue = _achievement.getXpValue();
        m_lastUpdatedTimestamp = _achievement.getLastUpdatedTimestamp();

        if (_achievement.getType() == Achievement.TYPE_INCREMENTAL) {
            m_currentSteps = _achievement.getCurrentSteps();
            m_totalSteps = _achievement.getTotalSteps();
        } else {
            m_currentSteps = 0;
            m_totalSteps = 0;
        }
    }

    public boolean isUnlocked() {
        return m_state == Achievement.STATE_UNLOCKED;
    }

    public boolean isIncremental() {
        return m_type == Achievement.TYPE_INCREMENTAL;
    }

    public String getId() {
        return m_id;
    }

    public void markUnlocked(long _timestamp) {
        m_state = Achievement.STATE_UNLOCKED;
        m_lastUpdatedTimestamp = _timestamp;

        if (this.isIncremental() == true) {
            m_currentSteps = m_totalSteps;
        }
    }

    public void markRevealed(long _timestamp) {
        if (m_state == Achievement.STATE_HIDDEN) {
            m_state = Achievement.STATE_REVEALED;
        }

        m_lastUpdatedTimestamp = _timestamp;
    }

    public void incrementSteps(int _numSteps, long _timestamp) {
        if (this.isIncremental() == false) {
            return;
        }

        if (_numSteps <= 0) {
            return;
        }

        m_currentSteps = Math.min(m_totalSteps, m_currentSteps + _numSteps);
        m_lastUpdatedTimestamp = _timestamp;

        if (m_currentSteps >= m_totalSteps && m_totalSteps > 0) {
            m_state = Achievement.STATE_UNLOCKED;
        }
    }

    public JSONObject toJSONObject() throws JSONException {
        JSONObject achievementJSON = new JSONObject();

        boolean unlocked = this.isUnlocked();
        boolean incremental = this.isIncremental();

        achievementJSON.put("name", m_name);
        achievementJSON.put("description", m_description);
        achievementJSON.put("state", m_state);
        achievementJSON.put("type", m_type);
        achievementJSON.put("xpValue", m_xpValue);
        achievementJSON.put("lastUpdatedTimestamp", m_lastUpdatedTimestamp);
        achievementJSON.put("currentSteps", m_currentSteps);
        achievementJSON.put("totalSteps", m_totalSteps);
        achievementJSON.put("isUnlocked", unlocked);
        achievementJSON.put("isIncremental", incremental);

        return achievementJSON;
    }
}
