package org.Mengine.Plugin.AppLovin.Core;

import androidx.annotation.NonNull;

import org.Mengine.Base.MengineActivity;

public interface MengineAppLovinRewardedAdInterface extends MengineAppLovinAdInterface {
    boolean canOfferRewarded(String _placement);
    boolean canYouShowRewarded(String _placement);
    boolean showRewarded(@NonNull MengineActivity _activity, String _placement);
    boolean isShowingRewarded();
}
