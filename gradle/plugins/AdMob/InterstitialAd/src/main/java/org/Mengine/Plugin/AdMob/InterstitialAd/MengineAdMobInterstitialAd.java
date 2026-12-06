package org.Mengine.Plugin.AdMob.InterstitialAd;

import androidx.annotation.NonNull;
import androidx.annotation.Size;

import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback;
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest;
import com.google.android.libraries.ads.mobile.sdk.common.AdValue;
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError;
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError;
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd;
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback;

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
import org.Mengine.Plugin.AdMob.Core.MengineAdMobInterstitialAdInterface;
import org.Mengine.Plugin.AdMob.Core.MengineAdMobPluginInterface;

import java.util.Map;

public class MengineAdMobInterstitialAd extends MengineAdMobBase implements MengineAdMobInterstitialAdInterface {
    public static final MengineTag TAG = MengineTag.of("MNGAdMobInterstitialAd");

    private LoadCallback m_loadCallback;
    private volatile InterstitialAd m_interstitialAd;

    public MengineAdMobInterstitialAd(@NonNull MengineAdService adService, @NonNull MengineAdMobPluginInterface plugin, @NonNull String adUnitId) {
        super(adService, plugin, MengineAdFormat.ADFORMAT_INTERSTITIAL, adUnitId);
    }

    protected MengineAnalyticsEventBuilderInterface buildInterstitialAdEvent(@Size(min = 1, max = 40) String event) {
        MengineAnalyticsEventBuilderInterface builder = this.buildAdEvent("mng_admob_interstitial_" + event);

        return builder;
    }

    protected void setInterstitialState(@NonNull String state) {
        this.setState("admob.interstitial.state." + m_adUnitId, state);
    }

    @Override
    public void onActivityCreate(@NonNull MengineActivity activity) {
        super.onActivityCreate(activity);

        m_loadCallback = new LoadCallback(this);

        this.log("create");

        this.setInterstitialState("init");

        this.loadAd();
    }

    @Override
    public void onActivityDestroy(@NonNull MengineActivity activity) {
        super.onActivityDestroy(activity);

        if (m_loadCallback != null) {
            m_loadCallback.destroy();
            m_loadCallback = null;
        }

        this.destroyInterstitialAd();
    }

    private void destroyInterstitialAd() {
        if (m_interstitialAd != null) {
            m_interstitialAd.setAdEventCallback(null);
            m_interstitialAd.destroy();

            m_interstitialAd = null;
        }

        m_fullscreenAdShow.finishShow();
    }

    @Override
    public void loadAd() {
        if (m_plugin.hasOption("admob.interstitial.disable") == true || m_plugin.hasOption("admob.ad.disable") == true) {
            return;
        }

        this.increaseRequestId();

        this.log("loadAd");

        this.buildInterstitialAdEvent("load")
            .log();

        this.setInterstitialState("load");

        MengineActivity activity = m_plugin.getMengineActivity();

        if (activity == null) {
            return;
        }

        try {
            AdRequest adRequest = new AdRequest.Builder(m_adUnitId).build();

            InterstitialAd.load(adRequest, m_loadCallback);
        } catch (final Exception e) {
            this.logError("loadAd", e);

            this.buildInterstitialAdEvent("load_exception")
                .addParameterException("exception", e)
                .log();

            this.setInterstitialState("load_exception");

            this.retryLoadAd();
        }
    }

    private void handleAdLoaded(@NonNull InterstitialAd interstitialAd) {
        this.destroyInterstitialAd();

        m_interstitialAd = interstitialAd;

        m_interstitialAd.setAdEventCallback(new InterstitialAdEventCallback() {
            @Override
            public void onAdDismissedFullScreenContent() {
                MengineAdMobInterstitialAd.this.performOnMainThread(() -> {
                    if (m_interstitialAd != interstitialAd) {
                        return;
                    }

                    m_interstitialAd = null;

                    interstitialAd.destroy();

                    MengineAdMobInterstitialAd.this.log("onAdDismissedFullScreenContent");

                    MengineAdMobInterstitialAd.this.buildInterstitialAdEvent("dismissed")
                        .log();

                    MengineAdMobInterstitialAd.this.setInterstitialState("dismissed");

                    String placement = m_fullscreenAdShow.finishShow();

                    MengineAdResponseInterface adResponse = m_adService.getAdResponse();

                    adResponse.onAdShowSuccess(MengineAdMediation.ADMEDIATION_ADMOB, MengineAdFormat.ADFORMAT_INTERSTITIAL, placement);

                    MengineAdMobInterstitialAd.this.loadAd();
                });
            }

            @Override
            public void onAdFailedToShowFullScreenContent(@NonNull FullScreenContentError adError) {
                MengineAdMobInterstitialAd.this.performOnMainThread(() -> {
                    if (m_interstitialAd != interstitialAd) {
                        return;
                    }

                    m_interstitialAd = null;

                    interstitialAd.destroy();

                    MengineAdMobInterstitialAd.this.logAdError("onAdFailedToShowFullScreenContent", adError);

                    int errorCode = adError.getCode().getValue();

                    MengineAdMobInterstitialAd.this.buildInterstitialAdEvent("show_failed")
                        .addParameterJSON("error", MengineAdMobInterstitialAd.this.getAdErrorParams(adError))
                        .addParameterLong("error_code", errorCode)
                        .log();

                    MengineAdMobInterstitialAd.this.setInterstitialState("show_failed." + errorCode);

                    String placement = m_fullscreenAdShow.finishShow();

                    MengineAdResponseInterface adResponse = m_adService.getAdResponse();

                    adResponse.onAdShowFailed(MengineAdMediation.ADMEDIATION_ADMOB, MengineAdFormat.ADFORMAT_INTERSTITIAL, placement, errorCode);

                    MengineAdMobInterstitialAd.this.loadAd();
                });
            }

            @Override
            public void onAdShowedFullScreenContent() {
                MengineAdMobInterstitialAd.this.log("onAdShowedFullScreenContent");

                MengineAdMobInterstitialAd.this.buildInterstitialAdEvent("showed")
                    .log();

                MengineAdMobInterstitialAd.this.setInterstitialState("showed");
            }

            @Override
            public void onAdClicked() {
                MengineAdMobInterstitialAd.this.log("onAdClicked");

                MengineAdMobInterstitialAd.this.buildInterstitialAdEvent("clicked")
                    .log();

                MengineAdMobInterstitialAd.this.setInterstitialState("clicked");
            }

            @Override
            public void onAdImpression() {
                MengineAdMobInterstitialAd.this.log("onAdImpression");

                MengineAdMobInterstitialAd.this.buildInterstitialAdEvent("impression")
                    .log();

                MengineAdMobInterstitialAd.this.setInterstitialState("impression");
            }

            @Override
            public void onAdPaid(@NonNull AdValue adValue) {
                String placement = m_fullscreenAdShow.getPlacement();

                MengineAdMobInterstitialAd.this.log("onPaidEvent");

                long valueMicros = adValue.getValueMicros();
                double value = valueMicros / 1000000.0;

                MengineAdMobInterstitialAd.this.revenuePaid(MengineAdFormat.ADFORMAT_INTERSTITIAL, placement, value);
            }
        });

        this.log("onAdLoaded");

        this.buildInterstitialAdEvent("loaded")
            .log();

        this.setInterstitialState("loaded");

        m_requestAttempt = 0;
    }

    private void handleAdFailedToLoad(@NonNull LoadAdError loadAdError) {
        this.destroyInterstitialAd();

        this.logLoadAdError("onAdFailedToLoad", loadAdError);

        int errorCode = loadAdError.getCode().getValue();

        this.buildInterstitialAdEvent("load_failed")
            .addParameterJSON("error", this.getLoadAdErrorParams(loadAdError))
            .addParameterLong("error_code", errorCode)
            .log();

        this.setInterstitialState("load_failed." + errorCode);

        this.retryLoadAd();
    }

    public boolean canYouShowInterstitial(String placement) {
        if (MengineNetwork.isNetworkAvailable() == false) {
            return false;
        }

        boolean ready = m_interstitialAd != null;

        if (m_fullscreenAdShow.isShowing() == true) {
            ready = false;
        }

        this.log("canYouShowInterstitial", Map.of("placement", placement, "ready", ready));

        if (ready == false) {
            this.buildInterstitialAdEvent("show")
                .addParameterString("placement", placement)
                .addParameterBoolean("ready", false)
                .log();

            return false;
        }

        return true;
    }

    public boolean showInterstitial(@NonNull MengineActivity activity, @NonNull String placement) {
        if (MengineNetwork.isNetworkAvailable() == false) {
            return false;
        }

        InterstitialAd showAd = m_interstitialAd;
        boolean ready = showAd != null;

        if (m_fullscreenAdShow.isShowing() == true) {
            ready = false;
        }

        this.log("showInterstitial", Map.of("placement", placement, "ready", ready));

        this.buildInterstitialAdEvent("show")
            .addParameterString("placement", placement)
            .addParameterBoolean("ready", ready)
            .log();

        if (ready == false) {
            return false;
        }

        boolean scheduled = m_fullscreenAdShow.show(activity, placement, () -> {
            return m_interstitialAd == showAd;
        }, () -> {
            showAd.show(activity);
        });

        if (scheduled == false) {
            return false;
        }

        return true;
    }

    @Override
    public boolean isShowingInterstitial() {
        if (m_fullscreenAdShow.isShowing() == false) {
            return false;
        }

        return true;
    }

    private static class LoadCallback implements AdLoadCallback<InterstitialAd> {
        private MengineAdMobInterstitialAd m_ad;

        public LoadCallback(@NonNull MengineAdMobInterstitialAd ad) {
            m_ad = ad;
        }

        public void destroy() {
            m_ad = null;
        }

        @Override
        public void onAdLoaded(@NonNull InterstitialAd ad) {
            MengineUtils.performOnMainThread(() -> {
                if (m_ad == null) {
                    ad.destroy();

                    return;
                }

                m_ad.handleAdLoaded(ad);
            });
        }

        @Override
        public void onAdFailedToLoad(@NonNull LoadAdError error) {
            MengineUtils.performOnMainThread(() -> {
                if (m_ad == null) {
                    return;
                }

                m_ad.handleAdFailedToLoad(error);
            });
        }
    }
}
