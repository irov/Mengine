package org.Mengine.Base;

public interface MengineAdProviderInterface {
    boolean hasBanner();
    boolean isBannerLoaded();

    boolean canYouShowBanner();
    void showBanner();
    void hideBanner();

    int getBannerWidth();
    int getBannerHeight();

    boolean hasTopper();
    boolean isTopperLoaded();

    boolean canYouShowTopper();
    void showTopper();
    void hideTopper();

    int getTopperWidth();
    int getTopperHeight();

    boolean hasInterstitial();

    boolean canYouShowInterstitial(String _placement);
    boolean showInterstitial(String _placement);
    boolean isShowingInterstitial();

    boolean hasRewarded();

    boolean canOfferRewarded(String _placement);
    boolean canYouShowRewarded(String _placement);
    boolean showRewarded(String _placement);
    boolean isShowingRewarded();

    boolean hasRewardedInterstitial();

    boolean canYouShowRewardedInterstitial(String _placement);
    boolean showRewardedInterstitial(String _placement);
    boolean isShowingRewardedInterstitial();

    boolean hasAppOpen();

    boolean canYouShowAppOpen(String _placement, long _timeStop);
    boolean showAppOpen(String _placement);

    boolean hasMREC();

    boolean canYouShowMREC();
    void showMREC(int _leftMargin, int _topMargin);
    void hideMREC();

    int getMRECLeftMargin();
    int getMRECTopMargin();
    int getMRECWidth();
    int getMRECHeight();

    boolean hasNative();

    boolean canYouShowNative();
    void showNative();
    void hideNative();

    int getNativeLeftMargin();
    int getNativeTopMargin();
    int getNativeWidth();
    int getNativeHeight();
}