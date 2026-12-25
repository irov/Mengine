package org.Mengine.Plugin.AdMob.Core;

import androidx.annotation.NonNull;

import org.Mengine.Base.MengineActivity;

public interface MengineAdMobRewardedInterstitialAdInterface extends MengineAdMobAdInterface {
    boolean canYouShowRewardedInterstitial(String _placement);
    boolean showRewardedInterstitial(@NonNull MengineActivity _activity, String _placement);
    boolean isShowingRewardedInterstitial();
}
