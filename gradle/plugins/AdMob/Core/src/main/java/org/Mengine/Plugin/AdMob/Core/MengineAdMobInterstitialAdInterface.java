package org.Mengine.Plugin.AdMob.Core;

import androidx.annotation.NonNull;

import org.Mengine.Base.MengineActivity;

public interface MengineAdMobInterstitialAdInterface extends MengineAdMobAdInterface {
    boolean canYouShowInterstitial(String _placement);
    boolean showInterstitial(@NonNull MengineActivity _activity, String _placement);
    boolean isShowingInterstitial();
}

