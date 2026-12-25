package org.Mengine.Plugin.AdMob.RewardedAd;

import androidx.annotation.NonNull;
import androidx.annotation.Size;

import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback;
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest;
import com.google.android.libraries.ads.mobile.sdk.common.AdValue;
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError;
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError;
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd;
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback;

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
import org.Mengine.Plugin.AdMob.Core.MengineAdMobRewardedAdInterface;

import java.util.Map;

public class MengineAdMobRewardedAd extends MengineAdMobBase implements MengineAdMobRewardedAdInterface {
    public static final MengineTag TAG = MengineTag.of("MNGAdMobRewardedAd");

    private LoadCallback m_loadCallback;
    private volatile RewardedAd m_rewardedAd;

    public MengineAdMobRewardedAd(@NonNull MengineAdService _adService, @NonNull MengineAdMobPluginInterface _plugin, @NonNull String _adUnitId) {
        super(_adService, _plugin, MengineAdFormat.ADFORMAT_REWARDED, _adUnitId);
    }

    protected MengineAnalyticsEventBuilderInterface buildRewardedAdEvent(@Size(min = 1, max = 40) String _event) {
        MengineAnalyticsEventBuilderInterface builder = this.buildAdEvent("mng_admob_rewarded_" + _event);

        return builder;
    }

    protected void setRewardedState(@NonNull String _state) {
        this.setState("admob.rewarded.state." + m_adUnitId, _state);
    }

    @Override
    public void onActivityCreate(@NonNull MengineActivity _activity) {
        super.onActivityCreate(_activity);

        m_loadCallback = new LoadCallback(this);

        this.log("create");

        this.setRewardedState("init");

        this.loadAd();
    }

    @Override
    public void onActivityDestroy(@NonNull MengineActivity _activity) {
        super.onActivityDestroy(_activity);

        if (m_loadCallback != null) {
            m_loadCallback.destroy();
            m_loadCallback = null;
        }

        this.destroyRewardedAd();
    }

    private void destroyRewardedAd() {
        if (m_rewardedAd != null) {
            m_rewardedAd.setAdEventCallback(null);
            m_rewardedAd.destroy();

            m_rewardedAd = null;
        }

        m_fullscreenAdShow.cancelShow();
    }

    @Override
    protected void requestAd() {
        if (m_plugin.hasOption("admob.rewarded.disable") == true || m_plugin.hasOption("admob.ad.disable") == true) {
            return;
        }

        this.log("loadAd");

        this.increaseRequestId();

        this.buildRewardedAdEvent("load")
            .log();

        this.setRewardedState("load");

        MengineActivity activity = m_plugin.getMengineActivity();

        if (activity == null) {
            return;
        }

        try {
            AdRequest adRequest = new AdRequest.Builder(m_adUnitId).build();

            RewardedAd.load(adRequest, m_loadCallback);
        } catch (final Exception e) {
            this.logError("loadAd", e);

            this.buildRewardedAdEvent("load_exception")
                .addParameterException("exception", e)
                .log();

            this.setRewardedState("load_exception");

            this.retryLoadAd();
        }
    }

    private void handleAdLoaded(@NonNull RewardedAd _rewardedAd) {
        this.destroyRewardedAd();

        m_rewardedAd = _rewardedAd;

        m_rewardedAd.setAdEventCallback(new RewardedAdEventCallback() {
            @Override
            public void onAdDismissedFullScreenContent() {
                MengineAdMobRewardedAd.this.performOnMainThread(() -> {
                    if (m_rewardedAd != _rewardedAd) {
                        return;
                    }

                    m_rewardedAd = null;

                    _rewardedAd.destroy();

                    MengineAdMobRewardedAd.this.log("onAdDismissedFullScreenContent");

                    MengineAdMobRewardedAd.this.buildRewardedAdEvent("dismissed")
                        .log();

                    MengineAdMobRewardedAd.this.setRewardedState("dismissed");

                    m_fullscreenAdShow.finishShow(null);

                    MengineAdMobRewardedAd.this.loadAd();
                });
            }

            @Override
            public void onAdFailedToShowFullScreenContent(@NonNull FullScreenContentError _adError) {
                MengineAdMobRewardedAd.this.performOnMainThread(() -> {
                    if (m_rewardedAd != _rewardedAd) {
                        return;
                    }

                    m_rewardedAd = null;

                    _rewardedAd.destroy();

                    MengineAdMobRewardedAd.this.logAdError("onAdFailedToShowFullScreenContent", _adError);

                    int errorCode = _adError.getCode().getValue();

                    MengineAdMobRewardedAd.this.buildRewardedAdEvent("show_failed")
                        .addParameterJSON("error", MengineAdMobRewardedAd.this.getAdErrorParams(_adError))
                        .addParameterLong("error_code", errorCode)
                        .log();

                    MengineAdMobRewardedAd.this.setRewardedState("show_failed." + errorCode);

                    m_fullscreenAdShow.finishShow(errorCode);

                    MengineAdMobRewardedAd.this.loadAd();
                });
            }

            @Override
            public void onAdShowedFullScreenContent() {
                MengineAdMobRewardedAd.this.log("onAdShowedFullScreenContent");

                MengineAdMobRewardedAd.this.buildRewardedAdEvent("showed")
                    .log();

                MengineAdMobRewardedAd.this.setRewardedState("showed");
            }

            @Override
            public void onAdClicked() {
                MengineAdMobRewardedAd.this.log("onAdClicked");

                MengineAdMobRewardedAd.this.buildRewardedAdEvent("clicked")
                    .log();

                MengineAdMobRewardedAd.this.setRewardedState("clicked");
            }

            @Override
            public void onAdImpression() {
                MengineAdMobRewardedAd.this.log("onAdImpression");

                MengineAdMobRewardedAd.this.buildRewardedAdEvent("impression")
                    .log();

                MengineAdMobRewardedAd.this.setRewardedState("impression");
            }

            @Override
            public void onAdPaid(@NonNull AdValue _adValue) {
                String placement = m_fullscreenAdShow.getPlacement();

                MengineAdMobRewardedAd.this.log("onPaidEvent");

                long valueMicros = _adValue.getValueMicros();
                double value = valueMicros / 1000000.0;

                MengineAdMobRewardedAd.this.revenuePaid(MengineAdFormat.ADFORMAT_REWARDED, placement, value);
            }
        });

        this.log("onAdLoaded");

        this.buildRewardedAdEvent("loaded")
            .log();

        this.setRewardedState("loaded");

        m_requestAttempt = 0;
    }

    private void handleAdFailedToLoad(@NonNull LoadAdError _loadAdError) {
        this.destroyRewardedAd();

        this.logLoadAdError("onAdFailedToLoad", _loadAdError);

        int errorCode = _loadAdError.getCode().getValue();

        this.buildRewardedAdEvent("load_failed")
            .addParameterJSON("error", this.getLoadAdErrorParams(_loadAdError))
            .addParameterLong("error_code", errorCode)
            .log();

        this.setRewardedState("load_failed." + errorCode);

        this.retryLoadAd();
    }

    public boolean canOfferRewarded(String _placement) {
        if (MengineNetwork.isNetworkAvailable() == false) {
            return false;
        }

        boolean ready = m_rewardedAd != null;

        if (m_fullscreenAdShow.isShowing() == true) {
            ready = false;
        }

        this.log("canOfferRewarded", Map.of("placement", _placement, "ready", ready));

        this.buildRewardedAdEvent("offer")
            .addParameterString("placement", _placement)
            .addParameterBoolean("ready", ready)
            .log();

        if (ready == false) {
            return false;
        }

        return true;
    }

    public boolean canYouShowRewarded(String _placement) {
        if (MengineNetwork.isNetworkAvailable() == false) {
            return false;
        }

        boolean ready = m_rewardedAd != null;

        if (m_fullscreenAdShow.isShowing() == true) {
            ready = false;
        }

        this.log("canYouShowRewarded", Map.of("placement", _placement, "ready", ready));

        if (ready == false) {
            this.buildRewardedAdEvent("show")
                .addParameterString("placement", _placement)
                .addParameterBoolean("ready", false)
                .log();

            return false;
        }

        return true;
    }

    public boolean showRewarded(@NonNull MengineActivity _activity, @NonNull String _placement) {
        if (MengineNetwork.isNetworkAvailable() == false) {
            return false;
        }

        RewardedAd showAd = m_rewardedAd;
        boolean ready = showAd != null;

        if (m_fullscreenAdShow.isShowing() == true) {
            ready = false;
        }

        this.log("showRewarded", Map.of("placement", _placement, "ready", ready));

        this.buildRewardedAdEvent("show")
            .addParameterString("placement", _placement)
            .addParameterBoolean("ready", ready)
            .log();

        if (ready == false) {
            return false;
        }

        boolean scheduled = m_fullscreenAdShow.show(_activity, _placement, () -> {
            return m_rewardedAd == showAd;
        }, () -> {
            showAd.show(_activity, _rewardItem -> {
                String rewardType = _rewardItem.getType();
                int rewardAmount = _rewardItem.getAmount();

                MengineAdMobRewardedAd.this.log("onUserEarnedReward");

                MengineAdMobRewardedAd.this.buildRewardedAdEvent("user_rewarded")
                    .addParameterString("placement", _placement)
                    .addParameterString("reward_type", rewardType)
                    .addParameterLong("reward_amount", rewardAmount)
                    .log();

                MengineAdResponseInterface adResponse = m_adService.getAdResponse();

                adResponse.onAdUserRewarded(MengineAdMediation.ADMEDIATION_ADMOB, MengineAdFormat.ADFORMAT_REWARDED, _placement, rewardType, rewardAmount);
            });
        });

        if (scheduled == false) {
            return false;
        }

        return true;
    }

    @Override
    public boolean isShowingRewarded() {
        if (m_fullscreenAdShow.isShowing() == false) {
            return false;
        }

        return true;
    }

    private static class LoadCallback implements AdLoadCallback<RewardedAd> {
        private MengineAdMobRewardedAd m_ad;

        public LoadCallback(@NonNull MengineAdMobRewardedAd _ad) {
            m_ad = _ad;
        }

        public void destroy() {
            m_ad = null;
        }

        @Override
        public void onAdLoaded(@NonNull RewardedAd _ad) {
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
