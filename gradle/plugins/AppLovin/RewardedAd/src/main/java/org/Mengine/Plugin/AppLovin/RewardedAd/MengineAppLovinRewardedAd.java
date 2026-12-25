package org.Mengine.Plugin.AppLovin.RewardedAd;

import androidx.annotation.NonNull;
import androidx.annotation.Size;

import com.applovin.mediation.MaxAd;
import com.applovin.mediation.MaxAdExpirationListener;
import com.applovin.mediation.MaxAdFormat;
import com.applovin.mediation.MaxAdRequestListener;
import com.applovin.mediation.MaxAdRevenueListener;
import com.applovin.mediation.MaxAdReviewListener;
import com.applovin.mediation.MaxError;
import com.applovin.mediation.MaxReward;
import com.applovin.mediation.MaxRewardedAdListener;
import com.applovin.mediation.ads.MaxRewardedAd;

import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineAdFormat;
import org.Mengine.Base.MengineAdMediation;
import org.Mengine.Base.MengineAdResponseInterface;
import org.Mengine.Base.MengineAdService;
import org.Mengine.Base.MengineAnalyticsEventBuilderInterface;
import org.Mengine.Base.MengineNetwork;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineUtils;
import org.Mengine.Base.MengineTag;

import org.Mengine.Plugin.AppLovin.Core.MengineAppLovinBase;
import org.Mengine.Plugin.AppLovin.Core.MengineAppLovinPluginInterface;
import org.Mengine.Plugin.AppLovin.Core.MengineAppLovinRewardedAdInterface;

import java.util.Map;

public class MengineAppLovinRewardedAd extends MengineAppLovinBase implements MengineAppLovinRewardedAdInterface, MaxAdRequestListener, MaxRewardedAdListener, MaxAdRevenueListener, MaxAdExpirationListener, MaxAdReviewListener {
    public static final MengineTag TAG = MengineTag.of("MNGAppLovinRewardedAd");


    private volatile MaxRewardedAd m_rewardedAd;

    public MengineAppLovinRewardedAd(@NonNull MengineAdService _adService, @NonNull MengineAppLovinPluginInterface _plugin, @NonNull String _adUnitId) throws MengineServiceInvalidInitializeException {
        super(_adService, _plugin, MaxAdFormat.REWARDED, _adUnitId);
    }

    protected MengineAnalyticsEventBuilderInterface buildRewardedAdEvent(@Size(min = 1, max = 40) String _event) {
        MengineAnalyticsEventBuilderInterface builder = this.buildAdEvent("mng_applovin_rewarded_" + _event);

        return builder;
    }

    protected void setRewardedState(@NonNull String _state) {
        this.setState("applovin.rewarded.state." + m_adUnitId, _state);
    }

    @Override
    public void onActivityCreate(@NonNull MengineActivity _activity) {
        super.onActivityCreate(_activity);

        MaxRewardedAd rewardedAd = MaxRewardedAd.getInstance(m_adUnitId);

        rewardedAd.setListener(this);
        rewardedAd.setRequestListener(this);
        rewardedAd.setRevenueListener(this);
        rewardedAd.setExpirationListener(this);
        rewardedAd.setAdReviewListener(this);

        m_rewardedAd = rewardedAd;

        this.log("create");

        this.setRewardedState("init");

        this.firstLoadAd((_mediation, _callback) -> {
            _mediation.loadMediatorRewarded(_activity, m_plugin, m_rewardedAd, _callback);
        });
    }

    @Override
    public void onActivityDestroy(@NonNull MengineActivity _activity) {
        super.onActivityDestroy(_activity);

        MaxRewardedAd ad = m_rewardedAd;
        m_rewardedAd = null;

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
        if (m_rewardedAd == null) {
            return;
        }

        if (m_plugin.hasOption("applovin.rewarded.disable") == true || m_plugin.hasOption("applovin.ad.disable") == true) {
            return;
        }

        this.log("loadAd");

        this.increaseRequestId();

        this.buildRewardedAdEvent("load")
            .log();

        this.setRewardedState("load");

        try {
            m_rewardedAd.loadAd();
        } catch (final Exception e) {
            this.logError("loadAd", e);

            this.buildRewardedAdEvent("load_exception")
                .addParameterException("exception", e)
                .log();

            this.retryLoadAd();
        }
    }

    public boolean canOfferRewarded(String _placement) {
        if (m_rewardedAd == null) {
            return false;
        }

        if (MengineNetwork.isNetworkAvailable() == false) {
            return false;
        }

        boolean ready = m_rewardedAd.isReady();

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
        if (m_rewardedAd == null) {
            return false;
        }

        if (MengineNetwork.isNetworkAvailable() == false) {
            return false;
        }

        boolean ready = m_rewardedAd.isReady();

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

    public boolean showRewarded(@NonNull MengineActivity _activity, String _placement) {
        MaxRewardedAd showAd = m_rewardedAd;

        if (showAd == null) {
            return false;
        }

        if (MengineNetwork.isNetworkAvailable() == false) {
            return false;
        }

        boolean ready = showAd.isReady();

        this.log("showRewarded", Map.of("placement", _placement, "ready", ready));

        this.buildRewardedAdEvent("show")
            .addParameterString("placement", _placement)
            .addParameterBoolean("ready", ready)
            .log();

        if (ready == false) {
            return false;
        }

        boolean started = m_fullscreenAdShow.show(_activity, _placement, () -> {
            return m_rewardedAd == showAd;
        }, () -> {
            showAd.showAd(_placement, _activity);
        });

        if (started == false) {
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

    @Override
    public void onAdRequestStarted(@NonNull String _adUnitId) {
        this.log("onAdRequestStarted");

        this.buildRewardedAdEvent("request_started")
            .log();

        this.setRewardedState("request_started");
    }

    @Override
    public void onUserRewarded(@NonNull MaxAd _ad, @NonNull MaxReward _reward) {
        this.logMaxAdReward("onUserRewarded", _ad, _reward);

        String placement = _ad.getPlacement();

        String label = _reward.getLabel();
        int amount = _reward.getAmount();

        this.buildRewardedAdEvent("user_rewarded")
            .addParameterString("placement", placement)
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .addParameterString("reward_label", label)
            .addParameterLong("reward_amount", amount)
            .log();

        MengineAdResponseInterface adResponse = m_adService.getAdResponse();

        adResponse.onAdUserRewarded(MengineAdMediation.ADMEDIATION_APPLOVINMAX, MengineAdFormat.ADFORMAT_REWARDED, placement, label, amount);
    }

    @Override
    public void onAdLoaded(@NonNull MaxAd _ad) {
        this.logMaxAd("onAdLoaded", _ad);

        this.buildRewardedAdEvent("loaded")
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .log();

        this.setRewardedState("loaded." + _ad.getNetworkName());

        m_requestAttempt = 0;
    }

    @Override
    public void onAdDisplayed(@NonNull MaxAd _ad) {
        this.logMaxAd("onAdDisplayed", _ad);

        String placement = _ad.getPlacement();

        this.buildRewardedAdEvent("displayed")
            .addParameterString("placement", placement)
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .log();

        this.setRewardedState("displayed." + placement + "." + _ad.getNetworkName());
    }

    @Override
    public void onAdHidden(@NonNull MaxAd _ad) {
        this.logMaxAd("onAdHidden", _ad);

        String placement = _ad.getPlacement();

        this.buildRewardedAdEvent("hidden")
            .addParameterString("placement", placement)
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .log();

        this.setRewardedState("hidden." + placement + "." + _ad.getNetworkName());

        m_fullscreenAdShow.finishShow(null);

        MengineUtils.performOnMainThread(() -> {
            this.loadAd();
        });
    }

    @Override
    public void onAdClicked(@NonNull MaxAd _ad) {
        this.logMaxAd("onAdClicked", _ad);

        String placement = _ad.getPlacement();

        this.buildRewardedAdEvent("clicked")
            .addParameterString("placement", placement)
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .log();

        this.setRewardedState("clicked." + placement + "." + _ad.getNetworkName());
    }

    @Override
    public void onAdLoadFailed(@NonNull String _adUnitId, @NonNull MaxError _error) {
        this.logMaxError("onAdLoadFailed", _error);

        int errorCode = _error.getCode();

        this.buildRewardedAdEvent("load_failed")
            .addParameterJSON("error", this.getMaxErrorParams(_error))
            .addParameterLong("error_code", errorCode)
            .log();

        this.setRewardedState("load_failed." + errorCode);

        this.retryLoadAd();
    }

    @Override
    public void onAdDisplayFailed(@NonNull MaxAd _ad, @NonNull MaxError _error) {
        this.logMaxError("onAdDisplayFailed", _error);

        String placement = _ad.getPlacement();

        int errorCode = _error.getCode();

        this.buildRewardedAdEvent("display_failed")
            .addParameterString("placement", placement)
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .addParameterJSON("error", this.getMaxErrorParams(_error))
            .addParameterLong("error_code", errorCode)
            .log();

        this.setRewardedState("display_failed." + placement + "." + _ad.getNetworkName() + "." + errorCode);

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

        this.buildRewardedAdEvent("expired_reloaded")
            .addParameterJSON("old_ad", this.getMAAdParams(_adOld))
            .addParameterJSON("new_ad", this.getMAAdParams(_adNew))
            .log();
    }

    @Override
    public void onCreativeIdGenerated(@NonNull String _creativeId, @NonNull MaxAd _ad) {
        //ToDo
    }
}
