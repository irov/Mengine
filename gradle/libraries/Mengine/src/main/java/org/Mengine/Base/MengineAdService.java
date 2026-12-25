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

    public void setAdProvider(MengineAdProviderInterface adProvider) {
        m_adProvider = adProvider;
    }

    public MengineAdProviderInterface getAdProvider() {
        return m_adProvider;
    }

    public MengineAdResponseInterface getAdResponse() {
        return this;
    }

    @Override
    public void onAppCreate(@NonNull MengineApplication application) throws MengineServiceInvalidInitializeException {
        m_optionNoAds = this.hasOption("ad.no_ads");

        m_noAds = MengineFragmentInAppPurchase.INSTANCE.isOwnedInAppProduct(INAPPURCHASE_DISABLE_ADS);
    }

    @Override
    public void onCreate(@NonNull MengineActivity activity, Bundle savedInstanceState) throws MengineServiceInvalidInitializeException {
        if (this.hasAppOpen() == true) {
            ProcessLifecycleOwner.get().getLifecycle().addObserver(this);
        }
    }

    @Override
    public void onDestroy(@NonNull MengineActivity activity) {
        if (this.hasAppOpen() == true) {
            ProcessLifecycleOwner.get().getLifecycle().removeObserver(this);
        }
    }

    public void readyAdProvider(boolean successful) {
        this.activateSemaphore("AdServiceReady", successful);
    }

    private void setupAdBasePointAttemts(MengineAdPointBase adPoint) {
        String adPointName = adPoint.getName();

        if (m_adAttempts.containsKey(adPointName) == false) {
            MengineAdAttempts newAttempts = new MengineAdAttempts();

            m_adAttempts.put(adPointName, newAttempts);
        }

        MengineAdAttempts attempts = m_adAttempts.get(adPointName);

        adPoint.setAttempts(attempts);
    }

    private void setupAdBasePointCooldown(MengineAdPointBase adPoint) {
        String cooldownGroupName = adPoint.getCooldownGroupName();
        String cooldownKey = null;

        if (cooldownGroupName != null) {
            cooldownKey = COOLDOWN_GROUP_PREFIX + cooldownGroupName;
        } else if (adPoint instanceof MengineAdPointInterstitial) {
            cooldownKey = COOLDOWN_INTERSTITIAL_PREFIX + adPoint.getName();
        }

        if (cooldownKey == null) {
            MengineAdCooldown cooldown = new MengineAdCooldown();
            adPoint.setCooldown(cooldown);

            return;
        }

        MengineAdCooldown cooldown = m_adCooldowns.get(cooldownKey);

        if (cooldown == null) {
            cooldown = new MengineAdCooldown();

            m_adCooldowns.put(cooldownKey, cooldown);
        }

        adPoint.setCooldown(cooldown);
    }

    public MengineAdPointInterstitial getAdInterstitialPoint(String adPointName) {
        synchronized (m_syncronizationAdPoints) {
            return m_adInterstitialPoints.getOrDefault(adPointName, null);
        }
    }

    public MengineAdPointRewarded getAdRewardedPoint(String adPointName) {
        synchronized (m_syncronizationAdPoints) {
            return m_adRewardedPoints.getOrDefault(adPointName, null);
        }
    }

    public MengineAdPointAppOpen getAdAppOpenPoint(String adPointName) {
        synchronized (m_syncronizationAdPoints) {
            return m_adAppOpenPoints.getOrDefault(adPointName, null);
        }
    }

    public void forEachAdInterstitialPoint(@NonNull Consumer<? super MengineAdPointInterstitial> consumer) {
        synchronized (m_syncronizationAdPoints) {
            for (MengineAdPointInterstitial point : m_adInterstitialPoints.values()) {
                consumer.accept(point);
            }
        }
    }

    public void forEachAdRewardedPoint(@NonNull Consumer<? super MengineAdPointRewarded> consumer) {
        synchronized (m_syncronizationAdPoints) {
            for (MengineAdPointRewarded point : m_adRewardedPoints.values()) {
                consumer.accept(point);
            }
        }
    }

    public void forEachAdAppOpenPoint(@NonNull Consumer<? super MengineAdPointAppOpen> consumer) {
        synchronized (m_syncronizationAdPoints) {
            for (MengineAdPointAppOpen point : m_adAppOpenPoints.values()) {
                consumer.accept(point);
            }
        }
    }

    private void parseAdInterstitialPoint(String adPointName, JSONObject adPointConfig) {
        if (m_adInterstitialPoints.containsKey(adPointName) == true) {
            this.logError("ad interstitial point '%s' already exists", adPointName);

            return;
        }

        MengineAdPointInterstitial adPoint = new MengineAdPointInterstitial(adPointName, adPointConfig);

        this.setupAdBasePointCooldown(adPoint);
        this.setupAdBasePointAttemts(adPoint);

        m_adInterstitialPoints.put(adPointName, adPoint);
    }

    private void setupAdRewardedPointFrequency_(MengineAdPointRewarded adPoint) {
        String adPointName = adPoint.getName();
        MengineAdFrequency frequency = m_adRewardedFrequencies.get(adPointName);

        if (frequency == null) {
            frequency = new MengineAdFrequency();

            m_adRewardedFrequencies.put(adPointName, frequency);
        }

        adPoint.setFrequency(frequency);
    }

    private void parseAdRewardedPoint(String adPointName, JSONObject adPointConfig) {
        if (m_adRewardedPoints.containsKey(adPointName) == true) {
            this.logError("ad rewarded point '%s' already exists", adPointName);

            return;
        }

        MengineAdPointRewarded adPoint = new MengineAdPointRewarded(adPointName, adPointConfig);

        this.setupAdBasePointCooldown(adPoint);
        this.setupAdBasePointAttemts(adPoint);
        this.setupAdRewardedPointFrequency_(adPoint);

        m_adRewardedPoints.put(adPointName, adPoint);
    }

    private void parseAdAppOpenPoint(String adPointName, JSONObject adPointConfig) {
        if (m_adAppOpenPoints.containsKey(adPointName) == true) {
            this.logError("ad appopen point '%s' already exists", adPointName);

            return;
        }

        MengineAdPointAppOpen adPoint = new MengineAdPointAppOpen(adPointName, adPointConfig);

        this.setupAdBasePointCooldown(adPoint);
        this.setupAdBasePointAttemts(adPoint);

        m_adAppOpenPoints.put(adPointName, adPoint);
    }

    @Override
    public void onMengineRemoteConfigFetch(@NonNull MengineApplication application, boolean updated, @NonNull Map<String, JSONObject> remoteConfig, @NonNull Map<String, Integer> ids) {
        synchronized (m_syncronizationAdPoints) {
            m_adInterstitialPoints.clear();
            m_adRewardedPoints.clear();
            m_adAppOpenPoints.clear();

            String ad_interstitial_prefix = "ad_interstitial_";
            String ad_rewarded_prefix = "ad_rewarded_";
            String ad_appopen_prefix = "ad_appopen_";

            for (Map.Entry<String, JSONObject> entry : remoteConfig.entrySet()) {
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
    public MengineBundle onSave(@NonNull MengineApplication application) {
        MengineBundle bundle = new MengineBundle();

        bundle.putInt("version", SAVE_VERSION);

        synchronized (m_syncronizationAdPoints) {
            MengineBundle attemptsBundle = new MengineBundle();

            for (Map.Entry<String, MengineAdAttempts> entry : m_adAttempts.entrySet()) {
                String attemptsPointName = entry.getKey();
                MengineAdAttempts attempts = entry.getValue();

                MengineBundle attemptsPointBundle = attempts.onSave(application);

                attemptsBundle.putBundle(attemptsPointName, attemptsPointBundle);
            }

            bundle.putBundle("attempts", attemptsBundle);

            MengineBundle cooldownsBundle = new MengineBundle();

            for (Map.Entry<String, MengineAdCooldown> entry : m_adCooldowns.entrySet()) {
                String key = entry.getKey();
                MengineAdCooldown cooldown = entry.getValue();
                MengineBundle cooldownBundle = cooldown.onSave(application);

                cooldownsBundle.putBundle(key, cooldownBundle);
            }

            bundle.putBundle("cooldowns", cooldownsBundle);

            MengineBundle rewardedFrequenciesBundle = new MengineBundle();

            for (Map.Entry<String, MengineAdFrequency> entry : m_adRewardedFrequencies.entrySet()) {
                String adPointName = entry.getKey();
                MengineAdFrequency frequency = entry.getValue();

                MengineBundle frequencyBundle = frequency.onSave(application);

                rewardedFrequenciesBundle.putBundle(adPointName, frequencyBundle);
            }

            bundle.putBundle("rewarded_frequencies", rewardedFrequenciesBundle);
        }

        return bundle;
    }

    @Override
    public void onLoad(@NonNull MengineApplication application, @NonNull MengineBundle bundle) {
        int version = bundle.getInt("version", 0);

        synchronized (m_syncronizationAdPoints) {
            MengineBundle attemptsBundle = bundle.getBundle("attempts");

            if (attemptsBundle != null) {
                for (String key : attemptsBundle.keys()) {
                    MengineAdAttempts attempts = new MengineAdAttempts();

                    MengineBundle attemptsPointBundle = attemptsBundle.getBundle(key);

                    if (attemptsPointBundle != null) {
                        attempts.onLoad(application, attemptsPointBundle);
                    }

                    m_adAttempts.put(key, attempts);
                }
            }

            MengineBundle cooldownsBundle = bundle.getBundle("cooldowns");

            if (cooldownsBundle != null) {
                for (String key : cooldownsBundle.keys()) {
                    MengineBundle cooldownBundle = cooldownsBundle.getBundle(key);

                    if (cooldownBundle == null) {
                        continue;
                    }

                    MengineAdCooldown cooldown = new MengineAdCooldown();
                    cooldown.onLoad(application, cooldownBundle);

                    m_adCooldowns.put(key, cooldown);
                }
            }

            MengineBundle rewardedFrequenciesBundle = bundle.getBundle("rewarded_frequencies");

            if (rewardedFrequenciesBundle != null) {
                for (String key : rewardedFrequenciesBundle.keys()) {
                    MengineAdFrequency frequency = new MengineAdFrequency();

                    MengineBundle frequencyBundle = rewardedFrequenciesBundle.getBundle(key);

                    if (frequencyBundle != null) {
                        frequency.onLoad(application, frequencyBundle);
                    }

                    m_adRewardedFrequencies.put(key, frequency);
                }
            }
        }
    }

    @Override
    public void onStart(@NonNull LifecycleOwner owner) {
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
    public void onStop(@NonNull LifecycleOwner owner) {
        m_timestampStop = MengineUtils.getTimestamp();
    }

    public void setNoAds(boolean noAds) {
        if (m_noAds == noAds) {
            return;
        }

        m_noAds = noAds;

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
    public boolean canYouShowInterstitial(String placement) {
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

        MengineAdPointInterstitial adPoint = this.getAdInterstitialPoint(placement);

        if (adPoint == null) {
            this.logError("ad interstitial point '%s' not found", placement);

            return false;
        }

        MengineApplication application = MengineApplication.INSTANCE;

        if (adPoint.canYouShowAd(application) == false) {
            this.logInfo("ad interstitial point '%s' can't show ad", placement);

            return false;
        }

        if (m_adProvider.canYouShowInterstitial(placement) == false) {
            this.logInfo("ad provider can't show interstitial ad for placement '%s'", placement);

            return false;
        }

        this.logInfo("can show interstitial ad for placement '%s'", placement);

        return true;
    }

    @Override
    public boolean showInterstitial(String placement) {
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

        MengineAdPointInterstitial adPoint = this.getAdInterstitialPoint(placement);

        if (adPoint == null) {
            this.logError("ad interstitial point '%s' not found", placement);

            return false;
        }

        if (m_adProvider.showInterstitial(placement) == false) {
            this.logInfo("ad provider can't show interstitial ad for placement '%s'", placement);

            return false;
        }

        m_lastShowInterstitial = MengineUtils.getTimestamp();
        m_countShowInterstitial += 1;

        this.logInfo("show interstitial ad for placement '%s'", placement);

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
    public boolean canOfferRewarded(String placement) {
        if (m_adProvider == null) {
            return false;
        }

        if (this.canShowFullscreenAd() == false) {
            return false;
        }

        MengineAdPointRewarded adPoint = this.getAdRewardedPoint(placement);

        if (adPoint == null) {
            this.logError("ad rewarded point '%s' not found", placement);

            return false;
        }

        MengineApplication application = MengineApplication.INSTANCE;

        if (adPoint.canOfferAd(application) == false) {
            this.logInfo("ad rewarded point '%s' can't offer ad", placement);

            return false;
        }

        if (m_adProvider.canOfferRewarded(placement) == false) {
            this.logInfo("ad provider can't offer rewarded ad for placement '%s'", placement);

            return false;
        }

        this.logInfo("can offer rewarded ad for placement '%s'", placement);

        return true;
    }

    @Override
    public boolean canYouShowRewarded(String placement) {
        if (m_adProvider == null) {
            return false;
        }

        if (this.canShowFullscreenAd() == false) {
            return false;
        }

        MengineAdPointRewarded adPoint = this.getAdRewardedPoint(placement);

        if (adPoint == null) {
            this.logError("ad rewarded point '%s' not found", placement);

            return false;
        }

        MengineApplication application = MengineApplication.INSTANCE;

        if (adPoint.canYouShowAd(application) == false) {
            this.logInfo("ad rewarded point '%s' can't show ad", placement);

            return false;
        }

        if (m_adProvider.canYouShowRewarded(placement) == false) {
            this.logInfo("ad provider can't show rewarded ad for placement '%s'", placement);

            return false;
        }

        this.logInfo("can show rewarded ad for placement '%s'", placement);

        return true;
    }

    @Override
    public boolean showRewarded(String placement) {
        if (m_adProvider == null) {
            return false;
        }

        if (this.canShowFullscreenAd() == false) {
            return false;
        }

        MengineAdPointRewarded adPoint = this.getAdRewardedPoint(placement);

        if (adPoint == null) {
            this.logError("ad rewarded point '%s' not found", placement);

            return false;
        }

        MengineApplication application = this.getMengineApplication();

        if (adPoint.canOfferAd(application) == false) {
            return false;
        }

        if (m_adProvider.showRewarded(placement) == false) {
            this.logInfo("ad provider can't show rewarded ad for placement '%s'", placement);

            return false;
        }

        m_lastShowRewarded = MengineUtils.getTimestamp();
        m_countShowRewarded += 1;

        this.logInfo("show rewarded ad for placement '%s'", placement);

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
    public boolean canYouShowRewardedInterstitial(String placement) {
        if (m_adProvider == null) {
            return false;
        }

        if (this.canShowFullscreenAd() == false) {
            return false;
        }

        MengineAdPointRewarded adPoint = this.getAdRewardedPoint(placement);

        if (adPoint == null) {
            this.logError("ad rewarded point '%s' not found", placement);

            return false;
        }

        MengineApplication application = MengineApplication.INSTANCE;

        if (adPoint.canYouShowAd(application) == false) {
            this.logInfo("ad rewarded point '%s' can't show ad", placement);

            return false;
        }

        if (m_adProvider.canYouShowRewardedInterstitial(placement) == false) {
            this.logInfo("ad provider can't show rewarded ad for placement '%s'", placement);

            return false;
        }

        this.logInfo("can show rewarded ad for placement '%s'", placement);

        return true;
    }

    @Override
    public boolean showRewardedInterstitial(String placement) {
        if (m_adProvider == null) {
            return false;
        }

        if (this.canShowFullscreenAd() == false) {
            return false;
        }

        MengineAdPointRewarded adPoint = this.getAdRewardedPoint(placement);

        if (adPoint == null) {
            this.logError("ad rewarded point '%s' not found", placement);

            return false;
        }

        MengineApplication application = this.getMengineApplication();

        if (adPoint.canOfferAd(application) == false) {
            return false;
        }

        if (m_adProvider.showRewardedInterstitial(placement) == false) {
            this.logInfo("ad provider can't show rewarded ad for placement '%s'", placement);

            return false;
        }

        m_lastShowRewarded = MengineUtils.getTimestamp();
        m_countShowRewarded += 1;

        this.logInfo("show rewarded ad for placement '%s'", placement);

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
    public boolean canYouShowAppOpen(String placement, long timeStop) {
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

        MengineAdPointAppOpen adPoint = this.getAdAppOpenPoint(placement);

        if (adPoint == null) {
            this.logError("ad appopen point '%s' not found", placement);

            return false;
        }

        MengineApplication application = MengineApplication.INSTANCE;

        if (adPoint.canYouShowAd(application, timeStop) == false) {
            this.logInfo("ad appopen point '%s' can't show ad", placement);

            return false;
        }

        if (m_adProvider.canYouShowAppOpen(placement, timeStop) == false) {
            this.logInfo("ad provider can't show appopen ad for placement '%s'", placement);

            return false;
        }

        this.logInfo("can show appopen ad for placement '%s'", placement);

        return true;
    }

    @Override
    public boolean showAppOpen(String placement) {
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

        MengineAdPointAppOpen adPoint = this.getAdAppOpenPoint(placement);

        if (adPoint == null) {
            this.logError("ad appopen point '%s' not found", placement);

            return false;
        }

        if (m_adProvider.showAppOpen(placement) == false) {
            this.logInfo("ad provider can't show appopen ad for placement '%s'", placement);

            return false;
        }

        m_lastShowAppOpen = MengineUtils.getTimestamp();
        m_countShowAppOpen += 1;

        this.logInfo("show appopen ad for placement '%s'", placement);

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
    public void showMREC(int leftMargin, int topMargin) {
        if (m_adProvider == null) {
            return;
        }

        boolean noAds = this.getNoAds();

        if (noAds == true) {
            return;
        }

        this.logInfo("show MREC ad");

        m_adProvider.showMREC(leftMargin, topMargin);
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
    public void onAdRevenuePaid(@NonNull MengineAdMediation mediation, @NonNull MengineAdFormat format, @NonNull String placement, double revenue) {
        placement = Objects.requireNonNullElse(placement, "");

        Map<String, Object> params = Map.of("placement", placement, "revenue", revenue);

        this.increaseStatisticDouble("ad.total.revenue", revenue);
        this.increaseStatisticDouble("ad.total.revenue." + placement, revenue);

        if (format == MengineAdFormat.ADFORMAT_BANNER) {
            this.increaseStatisticDouble("ad.banner.revenue", revenue);
            this.increaseStatisticDouble("ad.banner.revenue." + placement, revenue);

            this.nativeCall("onAndroidAdServiceBannerRevenuePaid", params);
        } else if (format == MengineAdFormat.ADFORMAT_INTERSTITIAL) {
            this.increaseStatisticDouble("ad.interstitial.revenue", revenue);
            this.increaseStatisticDouble("ad.interstitial.revenue." + placement, revenue);

            this.nativeCall("onAndroidAdServiceInterstitialRevenuePaid", params);
        } else if (format == MengineAdFormat.ADFORMAT_REWARDED) {
            this.increaseStatisticDouble("ad.rewarded.revenue", revenue);
            this.increaseStatisticDouble("ad.rewarded.revenue." + placement, revenue);

            this.nativeCall("onAndroidAdServiceRewardedRevenuePaid", params);
        } else if (format == MengineAdFormat.ADFORMAT_REWARDED_INTERSTITIAL) {
            this.increaseStatisticDouble("ad.rewarded.revenue", revenue);
            this.increaseStatisticDouble("ad.rewarded.revenue." + placement, revenue);

            this.nativeCall("onAndroidAdServiceRewardedRevenuePaid", params);
        } else if (format == MengineAdFormat.ADFORMAT_APPOPEN) {
            this.increaseStatisticDouble("ad.appopen.revenue", revenue);
            this.increaseStatisticDouble("ad.appopen.revenue." + placement, revenue);

            this.nativeCall("onAndroidAdServiceAppOpenRevenuePaid", params);
        } else if (format == MengineAdFormat.ADFORMAT_MREC) {
            this.increaseStatisticDouble("ad.mrec.revenue", revenue);
            this.increaseStatisticDouble("ad.mrec.revenue." + placement, revenue);

            this.nativeCall("onAndroidAdServiceMRECRevenuePaid", params);
        }
    }

    @Override
    public void onAdShowSuccess(@NonNull MengineAdMediation mediation, @NonNull MengineAdFormat format, @NonNull String placement) {
        placement = Objects.requireNonNullElse(placement, "");

        Map<String, Object> params = Map.of("placement", placement);

        if (format == MengineAdFormat.ADFORMAT_INTERSTITIAL) {
            this.increaseStatisticInteger("ad.interstitial.show", 1);
            this.increaseStatisticInteger("ad.interstitial.show." + placement, 1);

            this.nativeCall("onAndroidAdServiceInterstitialShowSuccess", params);
        } else if (format == MengineAdFormat.ADFORMAT_REWARDED) {
            this.increaseStatisticInteger("ad.rewarded.show", 1);
            this.increaseStatisticInteger("ad.rewarded.show." + placement, 1);

            this.nativeCall("onAndroidAdServiceRewardedShowSuccess", params);
        } else if (format == MengineAdFormat.ADFORMAT_REWARDED_INTERSTITIAL) {
            this.increaseStatisticInteger("ad.rewarded.show", 1);
            this.increaseStatisticInteger("ad.rewarded.show." + placement, 1);

            this.nativeCall("onAndroidAdServiceRewardedShowSuccess", params);
        } else if (format == MengineAdFormat.ADFORMAT_APPOPEN) {
            this.increaseStatisticInteger("ad.appopen.show", 1);
            this.increaseStatisticInteger("ad.appopen.show." + placement, 1);

            this.nativeCall("onAndroidAdServiceAppOpenShowSuccess", params);
        } else if (format == MengineAdFormat.ADFORMAT_MREC) {
            this.increaseStatisticInteger("ad.mrec.show", 1);
            this.increaseStatisticInteger("ad.mrec.show." + placement, 1);

            this.nativeCall("onAndroidAdServiceMRECShowSuccess", params);
        }
    }

    @Override
    public void onAdShowFailed(@NonNull MengineAdMediation mediation, @NonNull MengineAdFormat format, @NonNull String placement, int errorCode) {
        placement = Objects.requireNonNullElse(placement, "");

        Map<String, Object> params = Map.of("placement", placement, "error_code", errorCode);

        if (format == MengineAdFormat.ADFORMAT_INTERSTITIAL) {
            this.nativeCall("onAndroidAdServiceInterstitialShowFailed", params);
        } else if (format == MengineAdFormat.ADFORMAT_REWARDED) {
            this.nativeCall("onAndroidAdServiceRewardedShowFailed", params);
        } else if (format == MengineAdFormat.ADFORMAT_REWARDED_INTERSTITIAL) {
            this.nativeCall("onAndroidAdServiceRewardedShowFailed", params);
        } else if (format == MengineAdFormat.ADFORMAT_APPOPEN) {
            this.nativeCall("onAndroidAdServiceAppOpenShowFailed", params);
        } else if (format == MengineAdFormat.ADFORMAT_MREC) {
            this.nativeCall("onAndroidAdServiceMRECShowFailed", params);
        }
    }

    @Override
    public void onAdUserRewarded(@NonNull MengineAdMediation mediation, @NonNull MengineAdFormat format, @NonNull String placement, String label, int amount) {
        placement = Objects.requireNonNullElse(placement, "");
        label = Objects.requireNonNullElse(label, "");

        Map<String, Object> params = Map.of("placement", placement, "label", label, "amount", amount);

        if (format == MengineAdFormat.ADFORMAT_REWARDED || format == MengineAdFormat.ADFORMAT_REWARDED_INTERSTITIAL) {
            MengineAdPointRewarded adPoint = this.getAdRewardedPoint(placement);

            if (adPoint != null) {
                adPoint.recordShown();
            }

            this.increaseStatisticInteger("ad.rewarded.user_rewarded", 1);
            this.increaseStatisticInteger("ad.rewarded.user_rewarded." + placement, 1);

            this.nativeCall("onAndroidAdServiceRewardedUserRewarded", params);
        }
    }

    @Override
    public void onMenginePurchaseInAppProduct(@NonNull MengineApplication application, @NonNull MengineParamInAppPurchase purchase) {
        for (String product : purchase.INAPPPURCHASE_PRODUCTS) {
            if (Objects.equals(product, INAPPURCHASE_DISABLE_ADS) == false) {
                continue;
            }

            this.logInfo("purchase in app product '%s' for disable ads", product);

            this.setNoAds(true);
        }
    }

    public void onMengineOwnedInAppProducts(@NonNull MengineApplication application, @NonNull Set<String> products) {
        boolean noAds = products.contains(INAPPURCHASE_DISABLE_ADS);

        this.setNoAds(noAds);
    }
}