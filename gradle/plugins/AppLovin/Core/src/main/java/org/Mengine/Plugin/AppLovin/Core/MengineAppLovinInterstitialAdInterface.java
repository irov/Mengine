package org.Mengine.Plugin.AppLovin.Core;

import androidx.annotation.NonNull;

import org.Mengine.Base.MengineActivity;

public interface MengineAppLovinInterstitialAdInterface extends MengineAppLovinAdInterface {
    boolean canYouShowInterstitial(String _placement);
    boolean showInterstitial(@NonNull MengineActivity _activity, String _placement);
    boolean isShowingInterstitial();
}
