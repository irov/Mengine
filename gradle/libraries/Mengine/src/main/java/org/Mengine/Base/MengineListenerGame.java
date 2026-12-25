package org.Mengine.Base;

import androidx.annotation.NonNull;

public interface MengineListenerGame extends MengineServiceInterface {
    void onMengineUnlockAchievement(@NonNull MengineApplication _application, String _achievementId);
    void onMengineIncrementAchievement(@NonNull MengineApplication _application, String _achievementId, int _numSteps);
    void onMengineRevealAchievement(@NonNull MengineApplication _application, String _achievementId);
    void onMengineSubmitLeaderboardScore(@NonNull MengineApplication _application, String _leaderboardId, long _score);
}