package org.Mengine.Base;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ProcessLifecycleOwner;

import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

public class MengineAdService extends MengineService implements DefaultLifecycleObserver, MengineAdProviderInterface, MengineAdResponseInterface, MengineListenerApplication, MengineListenerActivity, MengineListenerRemoteConfig, MengineListenerInAppPurchase {
    public static final String SERVICE_NAME = "AdService";
    public static final boolean SERVICE_EMBEDDING = true;
    public static final int SAVE_VERSION = 1;

    public static final String INAPPURCHASE_DISABLE_ADS = "disable_ads";

    private static final String COOLDOWN_GROUP_PREFIX = "mengine.ad.cooldown.group.";
    private static final String COOLDOWN_INTERSTITIAL_PREFIX = "mengine.ad.cooldown.interstitial.";

    private final Map<String, MengineAdPointInterstitial> m_adInterstitialPoints = new HashMap<>();
    private final Map<String, MengineAdPointRewarded> m_adRewardedPoints = new HashMap<>();
    private final Map<String, MengineAdPointAppOpen> m_adAppOpenPoints = new HashMap<>();

    private final Map<String, MengineAdCooldown> m_adCooldowns = new HashMap<>();
    private final Map<String, MengineAdAttempts> m_adAttempts = new HashMap<>();
    private final Map<String, MengineAdFrequency> m_adRewardedFrequencies = new HashMap<>();

    private final Object m_syncronizationAdPoints = new Object();

    private MengineAdProviderInterface m_adProvider;

    protected long m_timestampStop = -1;

    protected long m_lastShowInterstitial = -1;
    protected long m_lastShowRewarded = -1;
    protected long m_lastShowAppOpen = -1;

    protected long m_countShowInterstitial = 0;
    protected long m_countShowRewarded = 0;
    protected long m_countShowAppOpen = 0;

    protected boolean m_optionNoAds = false;
    protected boolean m_noAds = false;

    public void setAdProvider(MengineAdProviderInterface _adProvider) {
        m_adProvider = _adProvider;
    }

    public MengineAdProviderInterface getAdProvider() {
        return m_adProvider;
    }

    public MengineAdResponseInterface getAdResponse() {
        return this;
    }

    @Override
    public void onAppCreate(@NonNull MengineApplication _application) throws MengineServiceInvalidInitializeException {
        m_optionNoAds = this.hasOption("ad.no_ads");

        m_noAds = MengineFragmentInAppPurchase.INSTANCE.isOwnedInAppProduct(INAPPURCHASE_DISABLE_ADS);
    }

    @Override
    public void onCreate(@NonNull MengineActivity _activity, Bundle _savedInstanceState) throws MengineServiceInvalidInitializeException {
        if (this.hasAppOpen() == true) {
            ProcessLifecycleOwner.get().getLifecycle().addObserver(this);
        }
    }

    @Override
    public void onDestroy(@NonNull MengineActivity _activity) {
        if (this.hasAppOpen() == true) {
            ProcessLifecycleOwner.get().getLifecycle().removeObserver(this);
        }
    }

    public void readyAdProvider(boolean _successful) {
        this.activateSemaphore("AdServiceReady", _successful);
    }

    private void setupAdBasePointAttemts(MengineAdPointBase _adPoint) {
        String adPointName = _adPoint.getName();

        if (m_adAttempts.containsKey(adPointName) == false) {
            MengineAdAttempts newAttempts = new MengineAdAttempts();

            m_adAttempts.put(adPointName, newAttempts);
        }

        MengineAdAttempts attempts = m_adAttempts.get(adPointName);

        _adPoint.setAttempts(attempts);
    }

    private void setupAdBasePointCooldown(MengineAdPointBase _adPoint) {
        String cooldownGroupName = _adPoint.getCooldownGroupName();
        String cooldownKey = null;

        if (cooldownGroupName != null) {
            cooldownKey = COOLDOWN_GROUP_PREFIX + cooldownGroupName;
        } else if (_adPoint instanceof MengineAdPointInterstitial) {
            cooldownKey = COOLDOWN_INTERSTITIAL_PREFIX + _adPoint.getName();
        }

        if (cooldownKey == null) {
            MengineAdCooldown cooldown = new MengineAdCooldown();
            _adPoint.setCooldown(cooldown);

            return;
        }

        MengineAdCooldown cooldown = m_adCooldowns.get(cooldownKey);

        if (cooldown == null) {
            cooldown = new MengineAdCooldown();

            m_adCooldowns.put(cooldownKey, cooldown);
        }

        _adPoint.setCooldown(cooldown);
    }

    public MengineAdPointInterstitial getAdInterstitialPoint(String _adPointName) {
        synchronized (m_syncronizationAdPoints) {
            return m_adInterstitialPoints.getOrDefault(_adPointName, null);
        }
    }

    public MengineAdPointRewarded getAdRewardedPoint(String _adPointName) {
        synchronized (m_syncronizationAdPoints) {
            return m_adRewardedPoints.getOrDefault(_adPointName, null);
        }
    }

    public MengineAdPointAppOpen getAdAppOpenPoint(String _adPointName) {
        synchronized (m_syncronizationAdPoints) {
            return m_adAppOpenPoints.getOrDefault(_adPointName, null);
        }
    }

    public void forEachAdInterstitialPoint(@NonNull Consumer<? super MengineAdPointInterstitial> _consumer) {
        synchronized (m_syncronizationAdPoints) {
            for (MengineAdPointInterstitial point : m_adInterstitialPoints.values()) {
                _consumer.accept(point);
            }
        }
    }

    public void forEachAdRewardedPoint(@NonNull Consumer<? super MengineAdPointRewarded> _consumer) {
        synchronized (m_syncronizationAdPoints) {
            for (MengineAdPointRewarded point : m_adRewardedPoints.values()) {
                _consumer.accept(point);
            }
        }
    }

    public void forEachAdAppOpenPoint(@NonNull Consumer<? super MengineAdPointAppOpen> _consumer) {
        synchronized (m_syncronizationAdPoints) {
            for (MengineAdPointAppOpen point : m_adAppOpenPoints.values()) {
                _consumer.accept(point);
            }
        }
    }

    private void parseAdInterstitialPoint(String _adPointName, JSONObject _adPointConfig) {
        if (m_adInterstitialPoints.containsKey(_adPointName) == true) {
            this.logError("ad interstitial point '%s' already exists", _adPointName);

            return;
        }

        MengineAdPointInterstitial adPoint = new MengineAdPointInterstitial(_adPointName, _adPointConfig);

        this.setupAdBasePointCooldown(adPoint);
        this.setupAdBasePointAttemts(adPoint);

        m_adInterstitialPoints.put(_adPointName, adPoint);
    }

    private void setupAdRewardedPointFrequency(MengineAdPointRewarded _adPoint) {
        String adPointName = _adPoint.getName();
        MengineAdFrequency frequency = m_adRewardedFrequencies.get(adPointName);

        if (frequency == null) {
            frequency = new MengineAdFrequency();

            m_adRewardedFrequencies.put(adPointName, frequency);
        }

        _adPoint.setFrequency(frequency);
    }

    private void parseAdRewardedPoint(String _adPointName, JSONObject _adPointConfig) {
        if (m_adRewardedPoints.containsKey(_adPointName) == true) {
            this.logError("ad rewarded point '%s' already exists", _adPointName);

            return;
        }

        MengineAdPointRewarded adPoint = new MengineAdPointRewarded(_adPointName, _adPointConfig);

        this.setupAdBasePointCooldown(adPoint);
        this.setupAdBasePointAttemts(adPoint);
        this.setupAdRewardedPointFrequency(adPoint);

        m_adRewardedPoints.put(_adPointName, adPoint);
    }

    private void parseAdAppOpenPoint(String _adPointName, JSONObject _adPointConfig) {
        if (m_adAppOpenPoints.containsKey(_adPointName) == true) {
            this.logError("ad appopen point '%s' already exists", _adPointName);

            return;
        }

        MengineAdPointAppOpen adPoint = new MengineAdPointAppOpen(_adPointName, _adPointConfig);

        this.setupAdBasePointCooldown(adPoint);
        this.setupAdBasePointAttemts(adPoint);

        m_adAppOpenPoints.put(_adPointName, adPoint);
    }

    @Override
    public void onMengineRemoteConfigFetch(@NonNull MengineApplication _application, boolean _updated, @NonNull Map<String, JSONObject> _remoteConfig, @NonNull Map<String, Integer> _ids) {
        synchronized (m_syncronizationAdPoints) {
            m_adInterstitialPoints.clear();
            m_adRewardedPoints.clear();
            m_adAppOpenPoints.clear();

            String ad_interstitial_prefix = "ad_interstitial_";
            String ad_rewarded_prefix = "ad_rewarded_";
            String ad_appopen_prefix = "ad_appopen_";

            for (Map.Entry<String, JSONObject> entry : _remoteConfig.entrySet()) {
                String key = entry.getKey();
                JSONObject adPointConfig = entry.getValue();

                if (key.startsWith(ad_interstitial_prefix) == true) {
                    String adPointName = key.substring(ad_interstitial_prefix.length());

                    this.parseAdInterstitialPoint(adPointName, adPointConfig);
                } else if (key.startsWith(ad_rewarded_prefix) == true) {
                    String adPointName = key.substring(ad_rewarded_prefix.length());

                    this.parseAdRewardedPoint(adPointName, adPointConfig);
                } else if (key.startsWith(ad_appopen_prefix) == true) {
                    String adPointName = key.substring(ad_appopen_prefix.length());

                    this.parseAdAppOpenPoint(adPointName, adPointConfig);
                }
            }
        }
    }

    @Override
    public MengineBundle onSave(@NonNull MengineApplication _application) {
        MengineBundle bundle = new MengineBundle();

        bundle.putInt("version", SAVE_VERSION);

        synchronized (m_syncronizationAdPoints) {
            MengineBundle attemptsBundle = new MengineBundle();

            for (Map.Entry<String, MengineAdAttempts> entry : m_adAttempts.entrySet()) {
                String attemptsPointName = entry.getKey();
                MengineAdAttempts attempts = entry.getValue();

                MengineBundle attemptsPointBundle = attempts.onSave(_application);

                attemptsBundle.putBundle(attemptsPointName, attemptsPointBundle);
            }

            bundle.putBundle("attempts", attemptsBundle);

            MengineBundle cooldownsBundle = new MengineBundle();

            for (Map.Entry<String, MengineAdCooldown> entry : m_adCooldowns.entrySet()) {
                String key = entry.getKey();
                MengineAdCooldown cooldown = entry.getValue();
                MengineBundle cooldownBundle = cooldown.onSave(_application);

                cooldownsBundle.putBundle(key, cooldownBundle);
            }

            bundle.putBundle("cooldowns", cooldownsBundle);

            MengineBundle rewardedFrequenciesBundle = new MengineBundle();

            for (Map.Entry<String, MengineAdFrequency> entry : m_adRewardedFrequencies.entrySet()) {
                String adPointName = entry.getKey();
                MengineAdFrequency frequency = entry.getValue();

                MengineBundle frequencyBundle = frequency.onSave(_application);

                rewardedFrequenciesBundle.putBundle(adPointName, frequencyBundle);
            }

            bundle.putBundle("rewarded_frequencies", rewardedFrequenciesBundle);
        }

        return bundle;
    }

    @Override
    public void onLoad(@NonNull MengineApplication _application, @NonNull MengineBundle _bundle) {
        int version = _bundle.getInt("version", 0);

        synchronized (m_syncronizationAdPoints) {
            MengineBundle attemptsBundle = _bundle.getBundle("attempts");

            if (attemptsBundle != null) {
                for (String key : attemptsBundle.keys()) {
                    MengineAdAttempts attempts = new MengineAdAttempts();

                    MengineBundle attemptsPointBundle = attemptsBundle.getBundle(key);

                    if (attemptsPointBundle != null) {
                        attempts.onLoad(_application, attemptsPointBundle);
                    }

                    m_adAttempts.put(key, attempts);
                }
            }

            MengineBundle cooldownsBundle = _bundle.getBundle("cooldowns");

            if (cooldownsBundle != null) {
                for (String key : cooldownsBundle.keys()) {
                    MengineBundle cooldownBundle = cooldownsBundle.getBundle(key);

                    if (cooldownBundle == null) {
                        continue;
                    }

                    MengineAdCooldown cooldown = new MengineAdCooldown();
                    cooldown.onLoad(_application, cooldownBundle);

                    m_adCooldowns.put(key, cooldown);
                }
            }

            MengineBundle rewardedFrequenciesBundle = _bundle.getBundle("rewarded_frequencies");

            if (rewardedFrequenciesBundle != null) {
                for (String key : rewardedFrequenciesBundle.keys()) {
                    MengineAdFrequency frequency = new MengineAdFrequency();

                    MengineBundle frequencyBundle = rewardedFrequenciesBundle.getBundle(key);

                    if (frequencyBundle != null) {
                        frequency.onLoad(_application, frequencyBundle);
                    }

                    m_adRewardedFrequencies.put(key, frequency);
                }
            }
        }
    }

    @Override
    public void onStart(@NonNull LifecycleOwner _owner) {
        if (m_timestampStop == -1) {
            return;
        }

        boolean noAds = this.getNoAds();

        if (noAds == true) {
            return;
        }

        String placement = "start";

        long timeStop = MengineUtils.getTimestamp() - m_timestampStop;

        if (this.canYouShowAppOpen(placement, timeStop) == false) {
            return;
        }

        if (this.showAppOpen(placement) == false) {
            return;
        }
    }

    @Override
    public void onStop(@NonNull LifecycleOwner _owner) {
        m_timestampStop = MengineUtils.getTimestamp();
    }

    public void setNoAds(boolean _noAds) {
        if (m_noAds == _noAds) {
            return;
        }

        m_noAds = _noAds;

        if (m_noAds == true) {
            if (m_adProvider != null) {
                m_adProvider.hideBanner();
                m_adProvider.hideTopper();
            }
        }
    }

    public boolean getNoAds() {
        if (m_optionNoAds == true) {
            return true;
        }

        if (m_noAds == true) {
            return true;
        }

        return false;
    }

    @Override
    public boolean hasBanner() {
        if (m_adProvider == null) {
            return false;
        }

        if (this.getNoAds() == true) {
            return false;
        }

        boolean available = m_adProvider.hasBanner();

        return available;
    }

    @Override
    public boolean isBannerLoaded() {
        if (this.hasBanner() == false) {
            return false;
        }

        boolean loaded = m_adProvider.isBannerLoaded();

        return loaded;
    }

    @Override
    public boolean canYouShowBanner() {
        if (m_adProvider == null) {
            return false;
        }

        boolean noAds = this.getNoAds();

        if (noAds == true) {
            return false;
        }

        if (m_adProvider.canYouShowBanner() == false) {
            return false;
        }

        return true;
    }

    @Override
    public void showBanner() {
        if (this.hasBanner() == false) {
            return;
        }

        this.logInfo("show banner ad");

        m_adProvider.showBanner();
    }

    @Override
    public void hideBanner() {
        if (m_adProvider == null) {
            return;
        }

        this.logInfo("hide banner ad");

        m_adProvider.hideBanner();
    }

    @Override
    public int getBannerWidth() {
        if (m_adProvider == null) {
            return 0;
        }

        int width = m_adProvider.getBannerWidth();

        return width;
    }

    @Override
    public int getBannerHeight() {
        if (m_adProvider == null) {
            return 0;
        }

        int height = m_adProvider.getBannerHeight();

        return height;
    }

    @Override
    public boolean hasTopper() {
        if (m_adProvider == null) {
            return false;
        }

        if (this.getNoAds() == true) {
            return false;
        }

        boolean available = m_adProvider.hasTopper();

        return available;
    }

    @Override
    public boolean isTopperLoaded() {
        if (this.hasTopper() == false) {
            return false;
        }

        boolean loaded = m_adProvider.isTopperLoaded();

        return loaded;
    }

    @Override
    public boolean canYouShowTopper() {
        if (m_adProvider == null) {
            return false;
        }

        boolean noAds = this.getNoAds();

        if (noAds == true) {
            return false;
        }

        if (m_adProvider.canYouShowTopper() == false) {
            return false;
        }

        return true;
    }

    @Override
    public void showTopper() {
        if (this.hasTopper() == false) {
            return;
        }

        this.logInfo("show topper ad");

        m_adProvider.showTopper();
    }

    @Override
    public void hideTopper() {
        if (m_adProvider == null) {
            return;
        }

        this.logInfo("hide topper ad");

        m_adProvider.hideTopper();
    }

    @Override
    public int getTopperWidth() {
        if (m_adProvider == null) {
            return 0;
        }

        int width = m_adProvider.getTopperWidth();

        return width;
    }

    @Override
    public int getTopperHeight() {
        if (m_adProvider == null) {
            return 0;
        }

        int height = m_adProvider.getTopperHeight();

        return height;
    }

    @Override
    public boolean hasInterstitial() {
        if (m_adProvider == null) {
            return false;
        }

        if (this.getNoAds() == true) {
            return false;
        }

        if (m_adProvider.hasInterstitial() == false) {
            return false;
        }

        return true;
    }

    @Override
    public boolean canYouShowInterstitial(String _placement) {
        if (m_adProvider == null) {
            return false;
        }

        boolean noAds = this.getNoAds();

        if (noAds == true) {
            this.logInfo("no ads enabled. skip can you show interstitial ad");

            return false;
        }

        if (this.canShowFullscreenAd() == false) {
            return false;
        }

        MengineAdPointInterstitial adPoint = this.getAdInterstitialPoint(_placement);

        if (adPoint == null) {
            this.logError("ad interstitial point '%s' not found", _placement);

            return false;
        }

        MengineApplication application = MengineApplication.INSTANCE;

        if (adPoint.canYouShowAd(application) == false) {
            this.logInfo("ad interstitial point '%s' can't show ad", _placement);

            return false;
        }

        if (m_adProvider.canYouShowInterstitial(_placement) == false) {
            this.logInfo("ad provider can't show interstitial ad for placement '%s'", _placement);

            return false;
        }

        this.logInfo("can show interstitial ad for placement '%s'", _placement);

        return true;
    }

    @Override
    public boolean showInterstitial(String _placement) {
        if (m_adProvider == null) {
            return false;
        }

        boolean noAds = this.getNoAds();

        if (noAds == true) {
            return false;
        }

        if (this.canShowFullscreenAd() == false) {
            return false;
        }

        MengineAdPointInterstitial adPoint = this.getAdInterstitialPoint(_placement);

        if (adPoint == null) {
            this.logError("ad interstitial point '%s' not found", _placement);

            return false;
        }

        if (m_adProvider.showInterstitial(_placement) == false) {
            this.logInfo("ad provider can't show interstitial ad for placement '%s'", _placement);

            return false;
        }

        m_lastShowInterstitial = MengineUtils.getTimestamp();
        m_countShowInterstitial += 1;

        this.logInfo("show interstitial ad for placement '%s'", _placement);

        adPoint.showAd();

        return true;
    }

    public boolean isShowingInterstitial() {
        if (m_adProvider == null) {
            return false;
        }

        boolean showing = m_adProvider.isShowingInterstitial();

        return showing;
    }

    @Override
    public boolean hasRewarded() {
        if (m_adProvider == null) {
            return false;
        }

        if (m_adProvider.hasRewarded() == false) {
            return false;
        }

        return true;
    }

    @Override
    public boolean canOfferRewarded(String _placement) {
        if (m_adProvider == null) {
            return false;
        }

        if (this.canShowFullscreenAd() == false) {
            return false;
        }

        MengineAdPointRewarded adPoint = this.getAdRewardedPoint(_placement);

        if (adPoint == null) {
            this.logError("ad rewarded point '%s' not found", _placement);

            return false;
        }

        MengineApplication application = MengineApplication.INSTANCE;

        if (adPoint.canOfferAd(application) == false) {
            this.logInfo("ad rewarded point '%s' can't offer ad", _placement);

            return false;
        }

        if (m_adProvider.canOfferRewarded(_placement) == false) {
            this.logInfo("ad provider can't offer rewarded ad for placement '%s'", _placement);

            return false;
        }

        this.logInfo("can offer rewarded ad for placement '%s'", _placement);

        return true;
    }

    @Override
    public boolean canYouShowRewarded(String _placement) {
        if (m_adProvider == null) {
            return false;
        }

        if (this.canShowFullscreenAd() == false) {
            return false;
        }

        MengineAdPointRewarded adPoint = this.getAdRewardedPoint(_placement);

        if (adPoint == null) {
            this.logError("ad rewarded point '%s' not found", _placement);

            return false;
        }

        MengineApplication application = MengineApplication.INSTANCE;

        if (adPoint.canYouShowAd(application) == false) {
            this.logInfo("ad rewarded point '%s' can't show ad", _placement);

            return false;
        }

        if (m_adProvider.canYouShowRewarded(_placement) == false) {
            this.logInfo("ad provider can't show rewarded ad for placement '%s'", _placement);

            return false;
        }

        this.logInfo("can show rewarded ad for placement '%s'", _placement);

        return true;
    }

    @Override
    public boolean showRewarded(String _placement) {
        if (m_adProvider == null) {
            return false;
        }

        if (this.canShowFullscreenAd() == false) {
            return false;
        }

        MengineAdPointRewarded adPoint = this.getAdRewardedPoint(_placement);

        if (adPoint == null) {
            this.logError("ad rewarded point '%s' not found", _placement);

            return false;
        }

        MengineApplication application = this.getMengineApplication();

        if (adPoint.canOfferAd(application) == false) {
            return false;
        }

        if (m_adProvider.showRewarded(_placement) == false) {
            this.logInfo("ad provider can't show rewarded ad for placement '%s'", _placement);

            return false;
        }

        m_lastShowRewarded = MengineUtils.getTimestamp();
        m_countShowRewarded += 1;

        this.logInfo("show rewarded ad for placement '%s'", _placement);

        adPoint.showAd();

        return true;
    }

    public boolean isShowingRewarded() {
        if (m_adProvider == null) {
            return false;
        }

        if (m_adProvider.isShowingRewarded() == true) {
            return true;
        }

        if (m_adProvider.isShowingRewardedInterstitial() == true) {
            return true;
        }

        return false;
    }

    @Override
    public boolean hasRewardedInterstitial() {
        if (m_adProvider == null) {
            return false;
        }

        if (m_adProvider.hasRewardedInterstitial() == false) {
            return false;
        }

        return true;
    }

    @Override
    public boolean canYouShowRewardedInterstitial(String _placement) {
        if (m_adProvider == null) {
            return false;
        }

        if (this.canShowFullscreenAd() == false) {
            return false;
        }

        MengineAdPointRewarded adPoint = this.getAdRewardedPoint(_placement);

        if (adPoint == null) {
            this.logError("ad rewarded point '%s' not found", _placement);

            return false;
        }

        MengineApplication application = MengineApplication.INSTANCE;

        if (adPoint.canYouShowAd(application) == false) {
            this.logInfo("ad rewarded point '%s' can't show ad", _placement);

            return false;
        }

        if (m_adProvider.canYouShowRewardedInterstitial(_placement) == false) {
            this.logInfo("ad provider can't show rewarded ad for placement '%s'", _placement);

            return false;
        }

        this.logInfo("can show rewarded ad for placement '%s'", _placement);

        return true;
    }

    @Override
    public boolean showRewardedInterstitial(String _placement) {
        if (m_adProvider == null) {
            return false;
        }

        if (this.canShowFullscreenAd() == false) {
            return false;
        }

        MengineAdPointRewarded adPoint = this.getAdRewardedPoint(_placement);

        if (adPoint == null) {
            this.logError("ad rewarded point '%s' not found", _placement);

            return false;
        }

        MengineApplication application = this.getMengineApplication();

        if (adPoint.canOfferAd(application) == false) {
            return false;
        }

        if (m_adProvider.showRewardedInterstitial(_placement) == false) {
            this.logInfo("ad provider can't show rewarded ad for placement '%s'", _placement);

            return false;
        }

        m_lastShowRewarded = MengineUtils.getTimestamp();
        m_countShowRewarded += 1;

        this.logInfo("show rewarded ad for placement '%s'", _placement);

        adPoint.showAd();

        return true;
    }

    @Override
    public boolean isShowingRewardedInterstitial() {
        if (m_adProvider == null) {
            return false;
        }

        boolean showing = m_adProvider.isShowingRewardedInterstitial();

        return showing;
    }

    private boolean canShowFullscreenAd() {
        MengineApplication application = this.getMengineApplication();
        MengineParamTransparencyConsent consent = application.getTransparencyConsent();

        if (consent.canRequestAds() == false) {
            return false;
        }

        if (this.isShowingInterstitial() == true) {
            return false;
        }

        if (this.isShowingRewarded() == true) {
            return false;
        }

        return true;
    }

    @Override
    public boolean hasAppOpen() {
        if (m_adProvider == null) {
            return false;
        }

        return m_adProvider.hasAppOpen();
    }

    @Override
    public boolean canYouShowAppOpen(String _placement, long _timeStop) {
        if (m_adProvider == null) {
            return false;
        }

        boolean noAds = this.getNoAds();

        if (noAds == true) {
            return false;
        }

        if (this.canShowFullscreenAd() == false) {
            return false;
        }

        MengineAdPointAppOpen adPoint = this.getAdAppOpenPoint(_placement);

        if (adPoint == null) {
            this.logError("ad appopen point '%s' not found", _placement);

            return false;
        }

        MengineApplication application = MengineApplication.INSTANCE;

        if (adPoint.canYouShowAd(application, _timeStop) == false) {
            this.logInfo("ad appopen point '%s' can't show ad", _placement);

            return false;
        }

        if (m_adProvider.canYouShowAppOpen(_placement, _timeStop) == false) {
            this.logInfo("ad provider can't show appopen ad for placement '%s'", _placement);

            return false;
        }

        this.logInfo("can show appopen ad for placement '%s'", _placement);

        return true;
    }

    @Override
    public boolean showAppOpen(String _placement) {
        if (m_adProvider == null) {
            return false;
        }

        boolean noAds = this.getNoAds();

        if (noAds == true) {
            return false;
        }

        if (this.canShowFullscreenAd() == false) {
            return false;
        }

        MengineAdPointAppOpen adPoint = this.getAdAppOpenPoint(_placement);

        if (adPoint == null) {
            this.logError("ad appopen point '%s' not found", _placement);

            return false;
        }

        if (m_adProvider.showAppOpen(_placement) == false) {
            this.logInfo("ad provider can't show appopen ad for placement '%s'", _placement);

            return false;
        }

        m_lastShowAppOpen = MengineUtils.getTimestamp();
        m_countShowAppOpen += 1;

        this.logInfo("show appopen ad for placement '%s'", _placement);

        adPoint.showAd();

        return true;
    }

    @Override
    public boolean hasMREC() {
        if (m_adProvider == null) {
            return false;
        }

        return m_adProvider.hasMREC();
    }

    @Override
    public boolean canYouShowMREC() {
        if (m_adProvider == null) {
            return false;
        }

        boolean noAds = this.getNoAds();

        if (noAds == true) {
            return false;
        }

        if (m_adProvider.canYouShowMREC() == false) {
            this.logInfo("ad provider can't show MREC ad");

            return false;
        }

        this.logInfo("can show MREC ad");

        return true;
    }

    @Override
    public void showMREC(int _leftMargin, int _topMargin) {
        if (m_adProvider == null) {
            return;
        }

        boolean noAds = this.getNoAds();

        if (noAds == true) {
            return;
        }

        this.logInfo("show MREC ad");

        m_adProvider.showMREC(_leftMargin, _topMargin);
    }

    @Override
    public void hideMREC() {
        if (m_adProvider == null) {
            return;
        }

        boolean noAds = this.getNoAds();

        if (noAds == true) {
            return;
        }

        this.logInfo("hide MREC ad");

        m_adProvider.hideMREC();
    }

    @Override
    public int getMRECLeftMargin() {
        if (m_adProvider == null) {
            return 0;
        }

        int leftMargin = m_adProvider.getMRECLeftMargin();

        return leftMargin;
    }

    @Override
    public int getMRECTopMargin() {
        if (m_adProvider == null) {
            return 0;
        }

        int topMargin = m_adProvider.getMRECTopMargin();

        return topMargin;
    }

    @Override
    public int getMRECWidth() {
        if (m_adProvider == null) {
            return 0;
        }

        int width = m_adProvider.getMRECWidth();

        return width;
    }

    @Override
    public int getMRECHeight() {
        if (m_adProvider == null) {
            return 0;
        }

        int height = m_adProvider.getMRECHeight();

        return height;
    }

    @Override
    public boolean hasNative() {
        if (m_adProvider == null) {
            return false;
        }

        return m_adProvider.hasNative();
    }

    @Override
    public boolean canYouShowNative() {
        if (m_adProvider == null) {
            return false;
        }

        boolean noAds = this.getNoAds();

        if (noAds == true) {
            return false;
        }

        if (m_adProvider.canYouShowNative() == false) {
            this.logInfo("ad provider can't show Native ad");

            return false;
        }

        this.logInfo("can show Native ad");

        return true;
    }

    @Override
    public void showNative() {
        if (m_adProvider == null) {
            return;
        }

        boolean noAds = this.getNoAds();

        if (noAds == true) {
            return;
        }

        this.logInfo("show Native ad");

        m_adProvider.showNative();
    }

    @Override
    public void hideNative() {
        if (m_adProvider == null) {
            return;
        }

        boolean noAds = this.getNoAds();

        if (noAds == true) {
            return;
        }

        this.logInfo("hide Native ad");

        m_adProvider.hideNative();
    }

    @Override
    public int getNativeLeftMargin() {
        if (m_adProvider == null) {
            return 0;
        }

        int leftMargin = m_adProvider.getNativeLeftMargin();

        return leftMargin;
    }

    @Override
    public int getNativeTopMargin() {
        if (m_adProvider == null) {
            return 0;
        }

        int topMargin = m_adProvider.getNativeTopMargin();

        return topMargin;
    }

    @Override
    public int getNativeWidth() {
        if (m_adProvider == null) {
            return 0;
        }

        int width = m_adProvider.getNativeWidth();

        return width;
    }

    @Override
    public int getNativeHeight() {
        if (m_adProvider == null) {
            return 0;
        }

        int height = m_adProvider.getNativeHeight();

        return height;
    }

    @Override
    public void onAdRevenuePaid(@NonNull MengineAdMediation _mediation, @NonNull MengineAdFormat _format, @NonNull String _placement, double _revenue) {
        _placement = Objects.requireNonNullElse(_placement, "");

        Map<String, Object> params = Map.of("placement", _placement, "revenue", _revenue);

        this.increaseStatisticDouble("ad.total.revenue", _revenue);
        this.increaseStatisticDouble("ad.total.revenue." + _placement, _revenue);

        if (_format == MengineAdFormat.ADFORMAT_BANNER) {
            this.increaseStatisticDouble("ad.banner.revenue", _revenue);
            this.increaseStatisticDouble("ad.banner.revenue." + _placement, _revenue);

            this.nativeCall("onAndroidAdServiceBannerRevenuePaid", params);
        } else if (_format == MengineAdFormat.ADFORMAT_INTERSTITIAL) {
            this.increaseStatisticDouble("ad.interstitial.revenue", _revenue);
            this.increaseStatisticDouble("ad.interstitial.revenue." + _placement, _revenue);

            this.nativeCall("onAndroidAdServiceInterstitialRevenuePaid", params);
        } else if (_format == MengineAdFormat.ADFORMAT_REWARDED) {
            this.increaseStatisticDouble("ad.rewarded.revenue", _revenue);
            this.increaseStatisticDouble("ad.rewarded.revenue." + _placement, _revenue);

            this.nativeCall("onAndroidAdServiceRewardedRevenuePaid", params);
        } else if (_format == MengineAdFormat.ADFORMAT_REWARDED_INTERSTITIAL) {
            this.increaseStatisticDouble("ad.rewarded.revenue", _revenue);
            this.increaseStatisticDouble("ad.rewarded.revenue." + _placement, _revenue);

            this.nativeCall("onAndroidAdServiceRewardedRevenuePaid", params);
        } else if (_format == MengineAdFormat.ADFORMAT_APPOPEN) {
            this.increaseStatisticDouble("ad.appopen.revenue", _revenue);
            this.increaseStatisticDouble("ad.appopen.revenue." + _placement, _revenue);

            this.nativeCall("onAndroidAdServiceAppOpenRevenuePaid", params);
        } else if (_format == MengineAdFormat.ADFORMAT_MREC) {
            this.increaseStatisticDouble("ad.mrec.revenue", _revenue);
            this.increaseStatisticDouble("ad.mrec.revenue." + _placement, _revenue);

            this.nativeCall("onAndroidAdServiceMRECRevenuePaid", params);
        }
    }

    @Override
    public void onAdShowSuccess(@NonNull MengineAdMediation _mediation, @NonNull MengineAdFormat _format, @NonNull String _placement) {
        _placement = Objects.requireNonNullElse(_placement, "");

        Map<String, Object> params = Map.of("placement", _placement);

        if (_format == MengineAdFormat.ADFORMAT_INTERSTITIAL) {
            this.increaseStatisticInteger("ad.interstitial.show", 1);
            this.increaseStatisticInteger("ad.interstitial.show." + _placement, 1);

            this.nativeCall("onAndroidAdServiceInterstitialShowSuccess", params);
        } else if (_format == MengineAdFormat.ADFORMAT_REWARDED) {
            this.increaseStatisticInteger("ad.rewarded.show", 1);
            this.increaseStatisticInteger("ad.rewarded.show." + _placement, 1);

            this.nativeCall("onAndroidAdServiceRewardedShowSuccess", params);
        } else if (_format == MengineAdFormat.ADFORMAT_REWARDED_INTERSTITIAL) {
            this.increaseStatisticInteger("ad.rewarded.show", 1);
            this.increaseStatisticInteger("ad.rewarded.show." + _placement, 1);

            this.nativeCall("onAndroidAdServiceRewardedShowSuccess", params);
        } else if (_format == MengineAdFormat.ADFORMAT_APPOPEN) {
            this.increaseStatisticInteger("ad.appopen.show", 1);
            this.increaseStatisticInteger("ad.appopen.show." + _placement, 1);

            this.nativeCall("onAndroidAdServiceAppOpenShowSuccess", params);
        } else if (_format == MengineAdFormat.ADFORMAT_MREC) {
            this.increaseStatisticInteger("ad.mrec.show", 1);
            this.increaseStatisticInteger("ad.mrec.show." + _placement, 1);

            this.nativeCall("onAndroidAdServiceMRECShowSuccess", params);
        }
    }

    @Override
    public void onAdShowFailed(@NonNull MengineAdMediation _mediation, @NonNull MengineAdFormat _format, @NonNull String _placement, int _errorCode) {
        _placement = Objects.requireNonNullElse(_placement, "");

        Map<String, Object> params = Map.of("placement", _placement, "error_code", _errorCode);

        if (_format == MengineAdFormat.ADFORMAT_INTERSTITIAL) {
            this.nativeCall("onAndroidAdServiceInterstitialShowFailed", params);
        } else if (_format == MengineAdFormat.ADFORMAT_REWARDED) {
            this.nativeCall("onAndroidAdServiceRewardedShowFailed", params);
        } else if (_format == MengineAdFormat.ADFORMAT_REWARDED_INTERSTITIAL) {
            this.nativeCall("onAndroidAdServiceRewardedShowFailed", params);
        } else if (_format == MengineAdFormat.ADFORMAT_APPOPEN) {
            this.nativeCall("onAndroidAdServiceAppOpenShowFailed", params);
        } else if (_format == MengineAdFormat.ADFORMAT_MREC) {
            this.nativeCall("onAndroidAdServiceMRECShowFailed", params);
        }
    }

    @Override
    public void onAdUserRewarded(@NonNull MengineAdMediation _mediation, @NonNull MengineAdFormat _format, @NonNull String _placement, String _label, int _amount) {
        _placement = Objects.requireNonNullElse(_placement, "");
        _label = Objects.requireNonNullElse(_label, "");

        Map<String, Object> params = Map.of("placement", _placement, "label", _label, "amount", _amount);

        if (_format == MengineAdFormat.ADFORMAT_REWARDED || _format == MengineAdFormat.ADFORMAT_REWARDED_INTERSTITIAL) {
            MengineAdPointRewarded adPoint = this.getAdRewardedPoint(_placement);

            if (adPoint != null) {
                adPoint.recordShown();
            }

            this.increaseStatisticInteger("ad.rewarded.user_rewarded", 1);
            this.increaseStatisticInteger("ad.rewarded.user_rewarded." + _placement, 1);

            this.nativeCall("onAndroidAdServiceRewardedUserRewarded", params);
        }
    }

    @Override
    public void onMenginePurchaseInAppProduct(@NonNull MengineApplication _application, @NonNull MengineParamInAppPurchase _purchase) {
        for (String product : _purchase.INAPPPURCHASE_PRODUCTS) {
            if (Objects.equals(product, INAPPURCHASE_DISABLE_ADS) == false) {
                continue;
            }

            this.logInfo("purchase in app product '%s' for disable ads", product);

            this.setNoAds(true);
        }
    }

    public void onMengineOwnedInAppProducts(@NonNull MengineApplication _application, @NonNull Set<String> _products) {
        boolean noAds = _products.contains(INAPPURCHASE_DISABLE_ADS);

        this.setNoAds(noAds);
    }
}