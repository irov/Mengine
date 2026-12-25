package org.Mengine.Plugin.AdMob.RewardedInterstitialAd;

import androidx.annotation.NonNull;
import androidx.annotation.Size;

import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback;
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest;
import com.google.android.libraries.ads.mobile.sdk.common.AdValue;
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError;
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError;
import com.google.android.libraries.ads.mobile.sdk.rewardedinterstitial.RewardedInterstitialAd;
import com.google.android.libraries.ads.mobile.sdk.rewardedinterstitial.RewardedInterstitialAdEventCallback;

import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineAdFormat;
import org.Mengine.Base.MengineAdMediation;
import org.Mengine.Base.MengineAdResponseInterface;
import org.Mengine.Base.MengineAdService;
import org.Mengine.Base.MengineAnalyticsEventBuilderInterface;
import org.Mengine.Base.MengineNetwork;
import org.Mengine.Base.MengineTag;
import org.Mengine.Base.MengineUtils;
import org.Mengine.Plugin.AdMob.Core.MengineAdMobBase;
import org.Mengine.Plugin.AdMob.Core.MengineAdMobPluginInterface;
import org.Mengine.Plugin.AdMob.Core.MengineAdMobRewardedInterstitialAdInterface;

import java.util.Map;

public class MengineAdMobRewardedInterstitialAd extends MengineAdMobBase implements MengineAdMobRewardedInterstitialAdInterface {
    public static final MengineTag TAG = MengineTag.of("MNGAdMobRewardedIntAd");

    private LoadCallback m_loadCallback;
    private volatile RewardedInterstitialAd m_rewardedInterstitialAd;

    public MengineAdMobRewardedInterstitialAd(@NonNull MengineAdService _adService, @NonNull MengineAdMobPluginInterface _plugin, @NonNull String _adUnitId) {
        super(_adService, _plugin, MengineAdFormat.ADFORMAT_REWARDED_INTERSTITIAL, _adUnitId);
    }

    protected MengineAnalyticsEventBuilderInterface buildRewardedInterstitialAdEvent(@Size(min = 1, max = 40) String _event) {
        MengineAnalyticsEventBuilderInterface builder = this.buildAdEvent("mng_admob_rewarded_int_" + _event);

        return builder;
    }

    protected void setRewardedInterstitialState(@NonNull String _state) {
        this.setState("admob.rewarded_interstitial.state." + m_adUnitId, _state);
    }

    @Override
    public void onActivityCreate(@NonNull MengineActivity _activity) {
        super.onActivityCreate(_activity);

        m_loadCallback = new LoadCallback(this);

        this.log("create");

        this.setRewardedInterstitialState("init");

        this.loadAd();
    }

    @Override
    public void onActivityDestroy(@NonNull MengineActivity _activity) {
        super.onActivityDestroy(_activity);

        if (m_loadCallback != null) {
            m_loadCallback.destroy();
            m_loadCallback = null;
        }

        this.destroyRewardedInterstitialAd();
    }

    private void destroyRewardedInterstitialAd() {
        if (m_rewardedInterstitialAd != null) {
            m_rewardedInterstitialAd.setAdEventCallback(null);
            m_rewardedInterstitialAd.destroy();

            m_rewardedInterstitialAd = null;
        }

        m_fullscreenAdShow.cancelShow();
    }

    @Override
    protected void requestAd() {
        if (m_plugin.hasOption("admob.rewarded_interstitial.disable") == true || m_plugin.hasOption("admob.ad.disable") == true) {
            return;
        }

        this.log("loadAd");

        this.increaseRequestId();

        this.buildRewardedInterstitialAdEvent("load")
            .log();

        this.setRewardedInterstitialState("load");

        MengineActivity activity = m_plugin.getMengineActivity();

        if (activity == null) {
            return;
        }

        try {
            AdRequest adRequest = new AdRequest.Builder(m_adUnitId).build();

            RewardedInterstitialAd.load(adRequest, m_loadCallback);
        } catch (final Exception e) {
            this.logError("loadAd", e);

            this.buildRewardedInterstitialAdEvent("load_exception")
                .addParameterException("exception", e)
                .log();

            this.setRewardedInterstitialState("load_exception");

            this.retryLoadAd();
        }
    }

    private void handleAdLoaded(@NonNull RewardedInterstitialAd _rewardedAd) {
        this.destroyRewardedInterstitialAd();

        m_rewardedInterstitialAd = _rewardedAd;

        m_rewardedInterstitialAd.setAdEventCallback(new RewardedInterstitialAdEventCallback() {
            @Override
            public void onAdDismissedFullScreenContent() {
                MengineAdMobRewardedInterstitialAd.this.performOnMainThread(() -> {
                    if (m_rewardedInterstitialAd != _rewardedAd) {
                        return;
                    }

                    m_rewardedInterstitialAd = null;

                    _rewardedAd.destroy();

                    MengineAdMobRewardedInterstitialAd.this.log("onAdDismissedFullScreenContent");

                    MengineAdMobRewardedInterstitialAd.this.buildRewardedInterstitialAdEvent("dismissed")
                        .log();

                    MengineAdMobRewardedInterstitialAd.this.setRewardedInterstitialState("dismissed");

                    m_fullscreenAdShow.finishShow(null);

                    MengineAdMobRewardedInterstitialAd.this.loadAd();
                });
            }

            @Override
            public void onAdFailedToShowFullScreenContent(@NonNull FullScreenContentError _adError) {
                MengineAdMobRewardedInterstitialAd.this.performOnMainThread(() -> {
                    if (m_rewardedInterstitialAd != _rewardedAd) {
                        return;
                    }

                    m_rewardedInterstitialAd = null;

                    _rewardedAd.destroy();

                    MengineAdMobRewardedInterstitialAd.this.logAdError("onAdFailedToShowFullScreenContent", _adError);

                    int errorCode = _adError.getCode().getValue();

                    MengineAdMobRewardedInterstitialAd.this.buildRewardedInterstitialAdEvent("show_failed")
                        .addParameterJSON("error", MengineAdMobRewardedInterstitialAd.this.getAdErrorParams(_adError))
                        .addParameterLong("error_code", errorCode)
                        .log();

                    MengineAdMobRewardedInterstitialAd.this.setRewardedInterstitialState("show_failed." + errorCode);

                    m_fullscreenAdShow.finishShow(errorCode);

                    MengineAdMobRewardedInterstitialAd.this.loadAd();
                });
            }

            @Override
            public void onAdShowedFullScreenContent() {
                MengineAdMobRewardedInterstitialAd.this.log("onAdShowedFullScreenContent");

                MengineAdMobRewardedInterstitialAd.this.buildRewardedInterstitialAdEvent("showed")
                    .log();

                MengineAdMobRewardedInterstitialAd.this.setRewardedInterstitialState("showed");
            }

            @Override
            public void onAdClicked() {
                MengineAdMobRewardedInterstitialAd.this.log("onAdClicked");

                MengineAdMobRewardedInterstitialAd.this.buildRewardedInterstitialAdEvent("clicked")
                    .log();

                MengineAdMobRewardedInterstitialAd.this.setRewardedInterstitialState("clicked");
            }

            @Override
            public void onAdImpression() {
                MengineAdMobRewardedInterstitialAd.this.log("onAdImpression");

                MengineAdMobRewardedInterstitialAd.this.buildRewardedInterstitialAdEvent("impression")
                    .log();

                MengineAdMobRewardedInterstitialAd.this.setRewardedInterstitialState("impression");
            }

            @Override
            public void onAdPaid(@NonNull AdValue _adValue) {
                String placement = m_fullscreenAdShow.getPlacement();

                MengineAdMobRewardedInterstitialAd.this.log("onPaidEvent");

                long valueMicros = _adValue.getValueMicros();
                double value = valueMicros / 1000000.0;

                MengineAdMobRewardedInterstitialAd.this.revenuePaid(MengineAdFormat.ADFORMAT_REWARDED_INTERSTITIAL, placement, value);
            }
        });

        this.log("onAdLoaded");

        this.buildRewardedInterstitialAdEvent("loaded")
            .log();

        this.setRewardedInterstitialState("loaded");

        m_requestAttempt = 0;
    }

    private void handleAdFailedToLoad(@NonNull LoadAdError _loadAdError) {
        this.destroyRewardedInterstitialAd();

        this.logLoadAdError("onAdFailedToLoad", _loadAdError);

        int errorCode = _loadAdError.getCode().getValue();

        this.buildRewardedInterstitialAdEvent("load_failed")
            .addParameterJSON("error", this.getLoadAdErrorParams(_loadAdError))
            .addParameterLong("error_code", errorCode)
            .log();

        this.setRewardedInterstitialState("load_failed." + errorCode);

        this.retryLoadAd();
    }

    public boolean canYouShowRewardedInterstitial(String _placement) {
        if (MengineNetwork.isNetworkAvailable() == false) {
            return false;
        }

        boolean ready = m_rewardedInterstitialAd != null;

        if (m_fullscreenAdShow.isShowing() == true) {
            ready = false;
        }

        this.log("canYouShowRewardedInterstitial", Map.of("placement", _placement, "ready", ready));

        if (ready == false) {
            this.buildRewardedInterstitialAdEvent("show")
                .addParameterString("placement", _placement)
                .addParameterBoolean("ready", false)
                .log();

            return false;
        }

        return true;
    }

    public boolean showRewardedInterstitial(@NonNull MengineActivity _activity, @NonNull String _placement) {
        if (MengineNetwork.isNetworkAvailable() == false) {
            return false;
        }

        RewardedInterstitialAd showAd = m_rewardedInterstitialAd;
        boolean ready = showAd != null;

        if (m_fullscreenAdShow.isShowing() == true) {
            ready = false;
        }

        this.log("showRewardedInterstitial", Map.of("placement", _placement, "ready", ready));

        this.buildRewardedInterstitialAdEvent("show")
            .addParameterString("placement", _placement)
            .addParameterBoolean("ready", ready)
            .log();

        if (ready == false) {
            return false;
        }

        boolean scheduled = m_fullscreenAdShow.show(_activity, _placement, () -> {
            return m_rewardedInterstitialAd == showAd;
        }, () -> {
            showAd.show(_activity, _rewardItem -> {
                String rewardType = _rewardItem.getType();
                int rewardAmount = _rewardItem.getAmount();

                MengineAdMobRewardedInterstitialAd.this.log("onUserEarnedReward");

                MengineAdMobRewardedInterstitialAd.this.buildRewardedInterstitialAdEvent("user_rewarded")
                    .addParameterString("placement", _placement)
                    .addParameterString("reward_type", rewardType)
                    .addParameterLong("reward_amount", rewardAmount)
                    .log();

                MengineAdResponseInterface adResponse = m_adService.getAdResponse();

                adResponse.onAdUserRewarded(MengineAdMediation.ADMEDIATION_ADMOB, MengineAdFormat.ADFORMAT_REWARDED_INTERSTITIAL, _placement, rewardType, rewardAmount);
            });
        });

        if (scheduled == false) {
            return false;
        }

        return true;
    }

    @Override
    public boolean isShowingRewardedInterstitial() {
        if (m_fullscreenAdShow.isShowing() == false) {
            return false;
        }

        return true;
    }

    private static class LoadCallback implements AdLoadCallback<RewardedInterstitialAd> {
        private MengineAdMobRewardedInterstitialAd m_ad;

        public LoadCallback(@NonNull MengineAdMobRewardedInterstitialAd _ad) {
            m_ad = _ad;
        }

        public void destroy() {
            m_ad = null;
        }

        @Override
        public void onAdLoaded(@NonNull RewardedInterstitialAd _ad) {
            MengineUtils.performOnMainThread(() -> {
                if (m_ad == null) {
                    _ad.destroy();

                    return;
                }

                m_ad.handleAdLoaded(_ad);
            });
        }

        @Override
        public void onAdFailedToLoad(@NonNull LoadAdError _error) {
            MengineUtils.performOnMainThread(() -> {
                if (m_ad == null) {
                    return;
                }

                m_ad.handleAdFailedToLoad(_error);
            });
        }
    }
}
