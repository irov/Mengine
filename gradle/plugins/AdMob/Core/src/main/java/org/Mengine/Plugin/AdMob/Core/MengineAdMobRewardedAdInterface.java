package org.Mengine.Plugin.AdMob.Core;

import androidx.annotation.NonNull;

import org.Mengine.Base.MengineActivity;

public interface MengineAdMobRewardedAdInterface extends MengineAdMobAdInterface {
    boolean canOfferRewarded(String _placement);
    boolean canYouShowRewarded(String _placement);
    boolean showRewarded(@NonNull MengineActivity _activity, String _placement);
    boolean isShowingRewarded();
}

