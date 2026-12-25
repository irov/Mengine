package org.Mengine.Plugin.AppsFlyer;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.appsflyer.AppsFlyerLib;
import com.appsflyer.share.AFAdRevenueData;
import com.appsflyer.share.AdRevenueScheme;
import com.appsflyer.share.AppsFlyerConsent;
import com.appsflyer.share.MediationNetwork;
import com.appsflyer.share.attribution.AppsFlyerRequestListener;

import org.Mengine.Base.BuildConfig;
import org.Mengine.Base.MengineAdFormat;
import org.Mengine.Base.MengineAdMediation;
import org.Mengine.Base.MengineParamAdRevenue;
import org.Mengine.Base.MengineAnalyticsEventCategory;
import org.Mengine.Base.MengineParamAnalyticsEvent;
import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineListenerAdRevenue;
import org.Mengine.Base.MengineListenerAnalytics;
import org.Mengine.Base.MengineListenerApplication;
import org.Mengine.Base.MengineListenerTransparencyConsent;
import org.Mengine.Base.MengineListenerUser;
import org.Mengine.Base.MengineParamTransparencyConsent;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineUtils;

import java.util.HashMap;
import java.util.Map;

public class MengineAppsFlyerPlugin extends MengineService implements MengineListenerAnalytics, MengineListenerAdRevenue, MengineListenerApplication, MengineListenerUser, MengineListenerTransparencyConsent {
    public static final String SERVICE_NAME = "AppsFlyer";
    public static final boolean SERVICE_EMBEDDING = true;

    public static final @StringRes int METADATA_API_KEY = R.string.mengine_appsflyer_api_key;

    private boolean m_sessionReady = false;
    private volatile boolean m_sessionAllowed;
    private boolean m_sessionStarted = false;

    @Override
    public void onAppPrepare(@NonNull MengineApplication application) throws MengineServiceInvalidInitializeException {
        String MengineAppsFlyerPlugin_ApiKey = application.getResourceString(METADATA_API_KEY);

        this.logInfo("%s: %s"
            , this.getResourceName(METADATA_API_KEY)
            , MengineUtils.getRedactedValue(MengineAppsFlyerPlugin_ApiKey)
        );

        Context context = application.getApplicationContext();

        AppsFlyerLib appsFlyer = AppsFlyerLib.getInstance();

        if (BuildConfig.DEBUG == true) {
            appsFlyer.setDebugLog(true);
        }

        appsFlyer.init(MengineAppsFlyerPlugin_ApiKey, null, context);
        appsFlyer.registerSessionReadyListener(() -> {
            MengineUtils.performOnMainThread(() -> {
                this.onSessionReady(application);
            });
        });

        MengineParamTransparencyConsent tcParam = application.getTransparencyConsent();

        if (tcParam.isPending() == true) {
            this.logInfo("start postponed: transparency consent pending");

            return;
        }

        this.onMengineTransparencyConsent(application, tcParam);
    }

    private void onSessionReady(@NonNull MengineApplication application) {
        if (m_sessionAllowed == false) {
            m_sessionReady = true;

            return;
        }

        this.startSession(application);
    }

    private void startSession(@NonNull MengineApplication application) {
        m_sessionReady = false;
        m_sessionStarted = true;

        AppsFlyerLib appsFlyer = AppsFlyerLib.getInstance();

        String userId = application.getUserId();
        appsFlyer.setCustomerUserId(userId);

        appsFlyer.start();
    }

    private void setConsentData(@NonNull MengineParamTransparencyConsent tcParam) {
        boolean GDPR = tcParam.isEEA() == true && tcParam.TRANSPARENCYCONSENT_GDPRAPPLIES == 1;
        boolean AD_USER_DATA = tcParam.getConsentAdUserData();
        boolean AD_PERSONALIZATION = tcParam.getConsentAdPersonalization();
        boolean AD_STORAGE = tcParam.getConsentAdStorage();

        AppsFlyerConsent consentData = new AppsFlyerConsent(GDPR, AD_USER_DATA, AD_PERSONALIZATION, AD_STORAGE);

        AppsFlyerLib appsFlyer = AppsFlyerLib.getInstance();
        appsFlyer.setConsentData(consentData);
    }

    private void allowSession(@NonNull MengineApplication application) {
        Context context = application.getApplicationContext();

        AppsFlyerLib appsFlyer = AppsFlyerLib.getInstance();

        boolean stopped = appsFlyer.isStopped();

        if (stopped == true) {
            appsFlyer.stop(false, context);
        }

        m_sessionAllowed = true;

        if (m_sessionReady == true) {
            this.startSession(application);

            return;
        }

        if (stopped == false) {
            return;
        }

        if (m_sessionStarted == false) {
            return;
        }

        this.startSession(application);
    }

    private void refuseSession(@NonNull MengineApplication application) {
        m_sessionAllowed = false;

        if (m_sessionStarted == false) {
            return;
        }

        Context context = application.getApplicationContext();

        AppsFlyerLib appsFlyer = AppsFlyerLib.getInstance();
        appsFlyer.stop(true, context);
    }

    @Override
    public void onMengineTransparencyConsent(@NonNull MengineApplication application, @NonNull MengineParamTransparencyConsent tcParam) {
        MengineUtils.performOnMainThread(() -> {
            this.updateConsent(application, tcParam);
        });
    }

    private void updateConsent(@NonNull MengineApplication application, @NonNull MengineParamTransparencyConsent tcParam) {
        boolean attributionAllowed = tcParam.getConsentAttribution();

        this.logInfo("consent attributionAllowed: %s"
            , attributionAllowed
        );

        this.setConsentData(tcParam);

        if (attributionAllowed == true) {
            this.allowSession(application);
        } else {
            this.refuseSession(application);
        }
    }

    @Override
    public void onAppTerminate(@NonNull MengineApplication application) {
        AppsFlyerLib appsFlyer = AppsFlyerLib.getInstance();
        m_sessionAllowed = false;

        appsFlyer.unregisterSessionReadyListener();
    }

    @Override
    public void onMengineChangeUserId(@NonNull MengineApplication application, String oldUserId, String newUserId) {
        if (m_sessionAllowed == false) {
            return;
        }

        AppsFlyerLib appsFlyer = AppsFlyerLib.getInstance();
        appsFlyer.setCustomerUserId(newUserId);
    }

    @Override
    public void onMengineRemoveUserData(@NonNull MengineApplication application) {
        AppsFlyerLib appsFlyer = AppsFlyerLib.getInstance();
        appsFlyer.setCustomerUserId(null);
    }

    @Override
    public void onMengineAnalyticsEvent(@NonNull MengineApplication application, @NonNull MengineParamAnalyticsEvent param) {
        if (m_sessionAllowed == false) {
            return;
        }

        if (param.ANALYTICS_CATEGORY == MengineAnalyticsEventCategory.MengineAnalyticsEventCategory_System) {
            return;
        }

        Map<String, Object> params = new HashMap<>();

        params.putAll(param.ANALYTICS_BASES);
        params.putAll(param.ANALYTICS_PARAMETERS);

        Context context = application.getApplicationContext();

        AppsFlyerRequestListener listener = new AppsFlyerRequestListener() {
            @Override
            public void onSuccess() {
                //Empty
            }

            @Override
            public void onError(int errorCode, String errorMessage) {
                MengineAppsFlyerPlugin.this.logInfo("logEvent [CUSTOM] eventName: %s params: %s [ERROR] code: %d description: %s"
                    , param.ANALYTICS_NAME
                    , params
                    , errorCode
                    , errorMessage
                );
            }
        };

        AppsFlyerLib appsFlyer = AppsFlyerLib.getInstance();

        appsFlyer.logEvent(context, param.ANALYTICS_NAME, params, listener);
    }

    private static String getAppsFlyerAdType(MengineAdFormat adType) {
        if (adType == MengineAdFormat.ADFORMAT_BANNER) {
            return "BANNER";
        } else if (adType == MengineAdFormat.ADFORMAT_LEADER) {
            return "BANNER";
        } else if (adType == MengineAdFormat.ADFORMAT_INTERSTITIAL) {
            return "INTERSTITIAL";
        } else if (adType == MengineAdFormat.ADFORMAT_REWARDED) {
            return "REWARDED";
        } else if (adType == MengineAdFormat.ADFORMAT_REWARDED_INTERSTITIAL) {
            return "REWARDED";
        } else if (adType == MengineAdFormat.ADFORMAT_APPOPEN) {
            return "APP_OPEN";
        } else if (adType == MengineAdFormat.ADFORMAT_NATIVE) {
            return "NATIVE";
        }

        return "UNKNOWN";
    }

    private static MediationNetwork getMediationNetwork(MengineAdMediation adMediation) {
        if (adMediation == MengineAdMediation.ADMEDIATION_APPLOVINMAX) {
            return MediationNetwork.APPLOVIN_MAX;
        }

        if (adMediation == MengineAdMediation.ADMEDIATION_ADMOB) {
            return MediationNetwork.GOOGLE_ADMOB;
        }

        return MediationNetwork.CUSTOM_MEDIATION;
    }

    @Override
    public void onMengineAdRevenue(@NonNull MengineApplication application, @NonNull MengineParamAdRevenue revenue) {
        if (m_sessionAllowed == false) {
            return;
        }

        MengineAdMediation mediation = revenue.ADREVENUE_MEDIATION;
        MediationNetwork AppsFlyerSource = MengineAppsFlyerPlugin.getMediationNetwork(mediation);
        String network = revenue.ADREVENUE_NETWORK;
        MengineAdFormat adFormat = revenue.ADREVENUE_FORMAT;
        String AppsFlyerAdType = MengineAppsFlyerPlugin.getAppsFlyerAdType(adFormat);
        String adUnitId = revenue.ADREVENUE_ADUNITID;
        String placement = revenue.ADREVENUE_PLACEMENT;
        double revenueValue = revenue.ADREVENUE_REVENUE_VALUE;
        String revenuePrecision = revenue.ADREVENUE_REVENUE_PRECISION;
        String revenueCurrency = revenue.ADREVENUE_REVENUE_CURRENCY;

        Map<String, Object> params = new HashMap<>();
        params.put(AdRevenueScheme.AD_UNIT, adUnitId);
        params.put(AdRevenueScheme.AD_TYPE, AppsFlyerAdType);
        params.put(AdRevenueScheme.PLACEMENT, placement);

        AFAdRevenueData adRevenueData = new AFAdRevenueData(network, AppsFlyerSource, revenueCurrency, revenueValue);

        AppsFlyerLib appsFlyer = AppsFlyerLib.getInstance();

        appsFlyer.logAdRevenue(adRevenueData, params);
    }
}
