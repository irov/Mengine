package org.Mengine.Plugin.AppLovin.Core;

import androidx.annotation.NonNull;

import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineFactorable;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.json.JSONObject;

import com.applovin.mediation.ads.MaxAdView;
import com.applovin.mediation.ads.MaxAppOpenAd;
import com.applovin.mediation.ads.MaxInterstitialAd;
import com.applovin.mediation.ads.MaxRewardedAd;
import com.applovin.mediation.nativeAds.MaxNativeAdLoader;

import java.util.Map;

public interface MengineAppLovinMediationInterface extends MengineFactorable {
    void onAppCreate(@NonNull MengineApplication _application, @NonNull MengineAppLovinPluginInterface _plugin);
    void onAppTerminate(@NonNull MengineApplication _application, @NonNull MengineAppLovinPluginInterface _plugin);

    void onMengineRemoteConfigFetch(@NonNull MengineApplication _application, boolean _updated, @NonNull Map<String, JSONObject> _configs, @NonNull Map<String, Integer> _ids);

    void loadMediatorBanner(@NonNull MengineActivity _activity, @NonNull MengineAppLovinPluginInterface _plugin, @NonNull MaxAdView _adView, MengineAppLovinMediationLoadedCallback _loadAdCallback) throws MengineServiceInvalidInitializeException;
    void loadMediatorInterstitial(@NonNull MengineActivity _activity, @NonNull MengineAppLovinPluginInterface _plugin, @NonNull MaxInterstitialAd _interstitialAd, MengineAppLovinMediationLoadedCallback _loadAdCallback) throws MengineServiceInvalidInitializeException;
    void loadMediatorRewarded(@NonNull MengineActivity _activity, @NonNull MengineAppLovinPluginInterface _plugin, @NonNull MaxRewardedAd _rewardedAd, MengineAppLovinMediationLoadedCallback _loadAdCallback) throws MengineServiceInvalidInitializeException;
    void loadMediatorMREC(@NonNull MengineActivity _activity, @NonNull MengineAppLovinPluginInterface _plugin, @NonNull MaxAdView _adView, MengineAppLovinMediationLoadedCallback _loadAdCallback) throws MengineServiceInvalidInitializeException;
    void loadMediatorNative(@NonNull MengineActivity _activity, @NonNull MengineAppLovinPluginInterface _plugin, @NonNull MaxNativeAdLoader _adLoader, MengineAppLovinMediationLoadedCallback _loadAdCallback) throws MengineServiceInvalidInitializeException;
    void loadMediatorAppOpen(@NonNull MengineActivity _activity, @NonNull MengineAppLovinPluginInterface _plugin, @NonNull MaxAppOpenAd _appOpenAd, MengineAppLovinMediationLoadedCallback _loadAdCallback) throws MengineServiceInvalidInitializeException;
}