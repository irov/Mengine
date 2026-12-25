package org.Mengine.Plugin.AppLovin.InterstitialAd;

import androidx.annotation.NonNull;
import androidx.annotation.Size;

import com.applovin.mediation.MaxAd;
import com.applovin.mediation.MaxAdExpirationListener;
import com.applovin.mediation.MaxAdFormat;
import com.applovin.mediation.MaxAdListener;
import com.applovin.mediation.MaxAdRequestListener;
import com.applovin.mediation.MaxAdRevenueListener;
import com.applovin.mediation.MaxAdReviewListener;
import com.applovin.mediation.MaxError;
import com.applovin.mediation.ads.MaxInterstitialAd;

import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineAdService;
import org.Mengine.Base.MengineAnalyticsEventBuilderInterface;
import org.Mengine.Base.MengineNetwork;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineUtils;
import org.Mengine.Base.MengineTag;
import org.Mengine.Plugin.AppLovin.Core.MengineAppLovinBase;
import org.Mengine.Plugin.AppLovin.Core.MengineAppLovinInterstitialAdInterface;
import org.Mengine.Plugin.AppLovin.Core.MengineAppLovinPluginInterface;

import java.util.Map;

public class MengineAppLovinInterstitialAd extends MengineAppLovinBase implements MengineAppLovinInterstitialAdInterface, MaxAdListener, MaxAdRequestListener, MaxAdRevenueListener, MaxAdExpirationListener, MaxAdReviewListener {
    public static final MengineTag TAG = MengineTag.of("MNGAppLovinInterstitialAd");


    private volatile MaxInterstitialAd m_interstitialAd;

    public MengineAppLovinInterstitialAd(@NonNull MengineAdService _adService, @NonNull MengineAppLovinPluginInterface _plugin, @NonNull String _adUnitId) throws MengineServiceInvalidInitializeException {
        super(_adService, _plugin, MaxAdFormat.INTERSTITIAL, _adUnitId);
    }

    protected MengineAnalyticsEventBuilderInterface buildInterstitialAdEvent(@Size(min = 1, max = 40) String _event) {
        MengineAnalyticsEventBuilderInterface builder = this.buildAdEvent("mng_applovin_interstitial_" + _event);

        return builder;
    }

    protected void setInterstitialState(@NonNull String _state) {
        this.setState("applovin.interstitial.state." + m_adUnitId, _state);
    }

    @Override
    public void onActivityCreate(@NonNull MengineActivity _activity) {
        super.onActivityCreate(_activity);

        MaxInterstitialAd interstitialAd = new MaxInterstitialAd(m_adUnitId);

        interstitialAd.setListener(this);
        interstitialAd.setRequestListener(this);
        interstitialAd.setRevenueListener(this);
        interstitialAd.setExpirationListener(this);
        interstitialAd.setAdReviewListener(this);

        m_interstitialAd = interstitialAd;

        this.log("create");

        this.setInterstitialState("init");

        this.firstLoadAd((_mediation, _callback) -> {
            _mediation.loadMediatorInterstitial(_activity, m_plugin, m_interstitialAd, _callback);
        });
    }

    @Override
    public void onActivityDestroy(@NonNull MengineActivity _activity) {
        super.onActivityDestroy(_activity);

        MaxInterstitialAd ad = m_interstitialAd;
        m_interstitialAd = null;

        m_fullscreenAdShow.cancelShow();

        if (ad == null) {
            return;
        }

        ad.setListener(null);
        ad.setRequestListener(null);
        ad.setRevenueListener(null);
        ad.setExpirationListener(null);
        ad.setAdReviewListener(null);

        ad.destroy();
    }

    @Override
    public void loadAd() {
        if (m_interstitialAd == null) {
            return;
        }

        if (m_plugin.hasOption("applovin.interstitial.disable") == true || m_plugin.hasOption("applovin.ad.disable") == true) {
            return;
        }

        this.increaseRequestId();

        this.log("loadAd");

        this.buildInterstitialAdEvent("load")
            .log();

        this.setInterstitialState("load");

        try {
            m_interstitialAd.loadAd();
        } catch (final Exception e) {
            this.logError("loadAd", e);

            this.buildInterstitialAdEvent("load_exception")
                .addParameterException("exception", e)
                .log();

            this.setInterstitialState("load_exception");

            this.retryLoadAd();
        }
    }

    public boolean canYouShowInterstitial(String _placement) {
        if (m_interstitialAd == null) {
            return false;
        }

        if (MengineNetwork.isNetworkAvailable() == false) {
            return false;
        }

        boolean ready = m_interstitialAd.isReady();

        this.log("canYouShowInterstitial", Map.of("placement", _placement, "ready", ready));

        if (ready == false) {
            this.buildInterstitialAdEvent("show")
                .addParameterString("placement", _placement)
                .addParameterBoolean("ready", false)
                .log();

            return false;
        }

        return true;
    }

    public boolean showInterstitial(@NonNull MengineActivity _activity, String _placement) {
        MaxInterstitialAd showAd = m_interstitialAd;

        if (showAd == null) {
            return false;
        }

        if (MengineNetwork.isNetworkAvailable() == false) {
            return false;
        }

        boolean ready = showAd.isReady();

        this.log("showInterstitial", Map.of("placement", _placement, "ready", ready));

        this.buildInterstitialAdEvent("show")
            .addParameterString("placement", _placement)
            .addParameterBoolean("ready", ready)
            .log();

        if (ready == false) {
            return false;
        }

        boolean started = m_fullscreenAdShow.show(_activity, _placement, () -> {
            return m_interstitialAd == showAd;
        }, () -> {
            showAd.showAd(_placement, _activity);
        });

        if (started == false) {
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

    @Override
    public void onAdRequestStarted(@NonNull String _adUnitId) {
        this.log("onAdRequestStarted");

        this.buildInterstitialAdEvent("request_started")
            .log();

        this.setInterstitialState("request_started");
    }

    @Override
    public void onAdLoaded(@NonNull MaxAd _ad) {
        this.logMaxAd("onAdLoaded", _ad);

        this.buildInterstitialAdEvent("loaded")
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .log();

        this.setInterstitialState("loaded." + _ad.getNetworkName());

        m_requestAttempt = 0;
    }

    @Override
    public void onAdDisplayed(@NonNull MaxAd _ad) {
        this.logMaxAd("onAdDisplayed", _ad);

        String placement = _ad.getPlacement();

        this.buildInterstitialAdEvent("displayed")
            .addParameterString("placement", placement)
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .log();

        this.setInterstitialState("displayed." + placement + "." + _ad.getNetworkName());
    }

    @Override
    public void onAdHidden(@NonNull MaxAd _ad) {
        this.logMaxAd("onAdHidden", _ad);

        String placement = _ad.getPlacement();

        this.buildInterstitialAdEvent("hidden")
            .addParameterString("placement", placement)
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .log();

        this.setInterstitialState("hidden." + placement + "." + _ad.getNetworkName());

        m_fullscreenAdShow.finishShow(null);

        MengineUtils.performOnMainThread(() -> {
            this.loadAd();
        });
    }

    @Override
    public void onAdClicked(@NonNull MaxAd _ad) {
        this.logMaxAd("onAdClicked", _ad);

        String placement = _ad.getPlacement();

        this.buildInterstitialAdEvent("clicked")
            .addParameterString("placement", placement)
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .log();

        this.setInterstitialState("clicked." + placement + "." + _ad.getNetworkName());
    }

    @Override
    public void onAdLoadFailed(@NonNull String _adUnitId, @NonNull MaxError _error) {
        this.logMaxError("onAdLoadFailed", _error);

        int errorCode = _error.getCode();

        this.buildInterstitialAdEvent("load_failed")
            .addParameterJSON("error", this.getMaxErrorParams(_error))
            .addParameterLong("error_code", errorCode)
            .log();

        this.setInterstitialState("load_failed." + errorCode);

        this.retryLoadAd();
    }

    @Override
    public void onAdDisplayFailed(@NonNull MaxAd _ad, @NonNull MaxError _error) {
        this.logMaxError("onAdDisplayFailed", _error);

        String placement = _ad.getPlacement();

        int errorCode = _error.getCode();

        this.buildInterstitialAdEvent("display_failed")
            .addParameterString("placement", placement)
            .addParameterJSON("error", this.getMaxErrorParams(_error))
            .addParameterLong("error_code", errorCode)
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .log();

        this.setInterstitialState("display_failed." + placement + "." + _ad.getNetworkName() + "." + errorCode);

        m_fullscreenAdShow.finishShow(errorCode);

        MengineUtils.performOnMainThread(() -> {
            this.loadAd();
        });
    }

    @Override
    public void onAdRevenuePaid(@NonNull MaxAd _ad) {
        this.logMaxAd("onAdRevenuePaid", _ad);

        this.revenuePaid(_ad);
    }

    @Override
    public void onExpiredAdReloaded(@NonNull MaxAd _adOld, @NonNull MaxAd _adNew) {
        this.logMaxAd("onExpiredAdReloaded", _adOld);

        this.buildInterstitialAdEvent("expired_reloaded")
            .addParameterJSON("old_ad", this.getMAAdParams(_adOld))
            .addParameterJSON("new_ad", this.getMAAdParams(_adNew))
            .log();
    }

    @Override
    public void onCreativeIdGenerated(@NonNull String _creativeId, @NonNull MaxAd _ad) {
        //ToDo
    }
}