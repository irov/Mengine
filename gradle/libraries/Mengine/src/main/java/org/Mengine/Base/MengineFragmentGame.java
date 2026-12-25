package org.Mengine.Base;

public class MengineFragmentGame extends MengineFragment<MengineListenerGame> {
    public static MengineFragmentGame INSTANCE = null;

    MengineFragmentGame() {
        super(MengineListenerGame.class);

        INSTANCE = this;
    }

    public void unlockAchievement(String _achievementId) {
        this.propagate(MengineListenerGame::onMengineUnlockAchievement, _achievementId);
    }

    public void incrementAchievement(String _achievementId, int _numSteps) {
        this.propagate(MengineListenerGame::onMengineIncrementAchievement, _achievementId, _numSteps);
    }

    public void revealAchievement(String _achievementId) {
        this.propagate(MengineListenerGame::onMengineRevealAchievement, _achievementId);
    }

    public void submitLeaderboardScore(String _leaderboardId, long _score) {
        this.propagate(MengineListenerGame::onMengineSubmitLeaderboardScore, _leaderboardId, _score);
    }
}
