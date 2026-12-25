package org.Mengine.Plugin.AppMetrica;

import android.content.Context;

import androidx.annotation.BoolRes;
import androidx.annotation.IntegerRes;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import org.Mengine.Base.BuildConfig;
import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineAdFormat;
import org.Mengine.Base.MengineAdMediation;
import org.Mengine.Base.MengineParamAdRevenue;
import org.Mengine.Base.MengineAnalyticsEventCategory;
import org.Mengine.Base.MengineParamAnalyticsEvent;
import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineListenerAdRevenue;
import org.Mengine.Base.MengineListenerAnalytics;
import org.Mengine.Base.MengineListenerApplication;
import org.Mengine.Base.MengineListenerEngine;
import org.Mengine.Base.MengineListenerLogger;
import org.Mengine.Base.MengineListenerTransparencyConsent;
import org.Mengine.Base.MengineListenerUser;
import org.Mengine.Base.MengineLog;
import org.Mengine.Base.MengineParamLoggerException;
import org.Mengine.Base.MengineParamLoggerMessage;
import org.Mengine.Base.MengineParamTransparencyConsent;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineUtils;

import java.util.Currency;
import java.util.HashMap;
import java.util.Map;

import io.appmetrica.analytics.AdRevenue;
import io.appmetrica.analytics.AdType;
import io.appmetrica.analytics.AppMetrica;
import io.appmetrica.analytics.AppMetricaConfig;

public class MengineAppMetricaPlugin extends MengineService implements MengineListenerLogger, MengineListenerAnalytics, MengineListenerAdRevenue, MengineListenerApplication, MengineListenerEngine, MengineListenerUser, MengineListenerTransparencyConsent {
    public static final String SERVICE_NAME = "AppMetrica";
    public static final boolean SERVICE_EMBEDDING = true;

    public static final @StringRes int METADATA_API_KEY = R.string.mengine_appmetrica_api_key;
    public static final @BoolRes int METADATA_CRASH_REPORTING = R.bool.mengine_appmetrica_crash_reporting;
    public static final @BoolRes int METADATA_NATIVE_CRASH_REPORTING = R.bool.mengine_appmetrica_native_crash_reporting;
    public static final @BoolRes int METADATA_LOCATION_TRACKING = R.bool.mengine_appmetrica_location_tracking;
    public static final @IntegerRes int METADATA_SESSION_TIMEOUT = R.integer.mengine_appmetrica_session_timeout;
    public static final @BoolRes int METADATA_LOGS = R.bool.mengine_appmetrica_logs;
    public static final @BoolRes int METADATA_HANDLE_FIRST_ACTIVATION_AS_UPDATE = R.bool.mengine_appmetrica_handle_first_activation_as_update;

    private volatile boolean m_analyticsAllowed;

    private boolean m_activated = false;

    @Override
    public void onAppInit(@NonNull MengineApplication _application, boolean _isMainProcess) throws MengineServiceInvalidInitializeException {
        MengineParamTransparencyConsent tcParam = _application.getTransparencyConsent();

        if (tcParam.isPending() == true) {
            this.logInfo("activation postponed: transparency consent pending");

            return;
        }

        this.onMengineTransparencyConsent(_application, tcParam);
    }

    private void activateAppMetrica(@NonNull MengineApplication _application) {
        String MengineAppMetricaPlugin_ApiKey = this.getResourceString(METADATA_API_KEY);

        this.logInfo("%s: %s"
            , this.getResourceName(METADATA_API_KEY)
            , MengineUtils.getRedactedValue(MengineAppMetricaPlugin_ApiKey)
        );

        String AppVersion = _application.getVersionName();

        boolean MengineAppMetricaPlugin_CrashReporting = this.getResourceBoolean(METADATA_CRASH_REPORTING);
        boolean MengineAppMetricaPlugin_NativeCrashReporting = this.getResourceBoolean(METADATA_NATIVE_CRASH_REPORTING);
        int MengineAppMetricaPlugin_SessionTimeout = this.getResourceInteger(METADATA_SESSION_TIMEOUT);
        boolean MengineAppMetricaPlugin_LocationTracking = this.getResourceBoolean(METADATA_LOCATION_TRACKING);
        boolean MengineAppMetricaPlugin_Logs = this.getResourceBoolean(METADATA_LOGS);
        boolean MengineAppMetricaPlugin_HandleFirstActivationAsUpdate = this.getResourceBoolean(METADATA_HANDLE_FIRST_ACTIVATION_AS_UPDATE);

        AppMetricaConfig.Builder builder = AppMetricaConfig
            .newConfigBuilder(MengineAppMetricaPlugin_ApiKey)
                .withAppVersion(AppVersion)
                .withCrashReporting(MengineAppMetricaPlugin_CrashReporting)
                .withNativeCrashReporting(MengineAppMetricaPlugin_NativeCrashReporting)
                .withSessionTimeout(MengineAppMetricaPlugin_SessionTimeout)
                .withLocationTracking(MengineAppMetricaPlugin_LocationTracking)
                .handleFirstActivationAsUpdate(MengineAppMetricaPlugin_HandleFirstActivationAsUpdate)
                .withRevenueAutoTrackingEnabled(false)
                // The SDK keeps the switch of the last launch, and the player may have refused then.
                .withDataSendingEnabled(true)
                ;

        if (MengineAppMetricaPlugin_Logs == true) {
            builder.withLogs();
        }

        AppMetricaConfig config = builder.build();

        Context context = _application.getApplicationContext();

        AppMetrica.activate(context, config);
        AppMetrica.enableActivityAutoTracking(_application);

        m_activated = true;
    }

    @Override
    public void onMengineTransparencyConsent(@NonNull MengineApplication _application, @NonNull MengineParamTransparencyConsent _tcParam) {
        boolean analyticsAllowed = _tcParam.getConsentAnalyticsWithTCF();

        this.logInfo("consent ANALYTICS_STORAGE: %s"
            , analyticsAllowed
        );

        if (analyticsAllowed == false) {
            m_analyticsAllowed = false;

            if (m_activated == true) {
                AppMetrica.setDataSendingEnabled(false);
            }

            return;
        }

        if (m_activated == true) {
            AppMetrica.setDataSendingEnabled(true);
        } else {
            this.activateAppMetrica(_application);

            // The activity is resumed before the player answers, the SDK has missed it.
            MengineActivity activity = MengineActivity.INSTANCE;

            if (activity != null) {
                AppMetrica.resumeSession(activity);
            }
        }

        String userId = _application.getUserId();
        AppMetrica.setUserProfileID(userId);

        m_analyticsAllowed = true;
    }

    @Override
    public void onAppPrepare(@NonNull MengineApplication _application) throws MengineServiceInvalidInitializeException {
        if (m_analyticsAllowed == false) {
            return;
        }

        String userId = _application.getUserId();
        AppMetrica.setUserProfileID(userId);
    }

    @Override
    public void onMengineChangeUserId(@NonNull MengineApplication _application, String _oldUserId, String _newUserId) {
        if (m_analyticsAllowed == false) {
            return;
        }

        AppMetrica.setUserProfileID(_newUserId);
    }

    @Override
    public void onMengineRemoveUserData(@NonNull MengineApplication _application) {
        if (m_activated == false) {
            return;
        }

        AppMetrica.setUserProfileID(null);
        AppMetrica.clearAppEnvironment();
    }

    @Override
    public void onMengineAnalyticsEvent(@NonNull MengineApplication _application, @NonNull MengineParamAnalyticsEvent _param) {
        if (m_analyticsAllowed == false) {
            return;
        }

        if (_param.ANALYTICS_CATEGORY == MengineAnalyticsEventCategory.MengineAnalyticsEventCategory_System) {
            return;
        }

        Map<String, Object> params = new HashMap<>();

        params.putAll(_param.ANALYTICS_BASES);
        params.putAll(_param.ANALYTICS_PARAMETERS);

        AppMetrica.reportEvent(_param.ANALYTICS_NAME, params);
    }

    @Override
    public void onMengineAnalyticsFlush(@NonNull MengineApplication _application) {
        if (m_analyticsAllowed == false) {
            return;
        }

        AppMetrica.sendEventsBuffer();
    }

    private static AdType getYandexAdType(MengineAdFormat _adType) {
        if (_adType == MengineAdFormat.ADFORMAT_BANNER) {
            return AdType.BANNER;
        } else if (_adType == MengineAdFormat.ADFORMAT_LEADER) {
            return AdType.BANNER;
        } else if (_adType == MengineAdFormat.ADFORMAT_INTERSTITIAL) {
            return AdType.INTERSTITIAL;
        } else if (_adType == MengineAdFormat.ADFORMAT_REWARDED) {
            return AdType.REWARDED;
        } else if (_adType == MengineAdFormat.ADFORMAT_REWARDED_INTERSTITIAL) {
            return AdType.REWARDED;
        } else if (_adType == MengineAdFormat.ADFORMAT_MREC) {
            return AdType.MREC;
        } else if (_adType == MengineAdFormat.ADFORMAT_NATIVE) {
            return AdType.NATIVE;
        }

        return AdType.OTHER;
    }

    @Override
    public void onMengineAdRevenue(@NonNull MengineApplication _application, @NonNull MengineParamAdRevenue _revenue) {
        if (m_analyticsAllowed == false) {
            return;
        }

        MengineAdMediation mediation = _revenue.ADREVENUE_MEDIATION;
        String networkName = _revenue.ADREVENUE_NETWORK;
        MengineAdFormat adFormat = _revenue.ADREVENUE_FORMAT;
        AdType YandexAdType = MengineAppMetricaPlugin.getYandexAdType(adFormat);
        String adUnitId = _revenue.ADREVENUE_ADUNITID;
        String placement = _revenue.ADREVENUE_PLACEMENT;
        double revenueValue = _revenue.ADREVENUE_REVENUE_VALUE;
        String revenuePrecision = _revenue.ADREVENUE_REVENUE_PRECISION;
        String revenueCurrency = _revenue.ADREVENUE_REVENUE_CURRENCY;

        Currency currency = Currency.getInstance(revenueCurrency);

        AdRevenue adRevenue = AdRevenue.newBuilder(revenueValue, currency)
            .withAdNetwork(networkName)
            .withAdPlacementId(placement)
            .withAdType(YandexAdType)
            .withAdUnitId(adUnitId)
            .withPrecision(revenuePrecision)
            .build();

        AppMetrica.reportAdRevenue(adRevenue);
    }

    @Override
    public void onMengineCaughtException(@NonNull MengineApplication _application, Throwable _throwable) {
        if (BuildConfig.DEBUG == true) {
            return;
        }

        if (m_analyticsAllowed == false) {
            return;
        }

        AppMetrica.reportError("Exception", _throwable);
    }

    @Override
    public void onMengineLog(@NonNull MengineApplication _application, @NonNull MengineParamLoggerMessage _message) {
        if (BuildConfig.DEBUG == true) {
            return;
        }

        if (m_analyticsAllowed == false) {
            return;
        }

        switch (_message.MESSAGE_LEVEL) {
            case MengineLog.LM_ERROR:
            case MengineLog.LM_FATAL:
                AppMetrica.reportError(_message.MESSAGE_CATEGORY.toString(), _message.MESSAGE_DATA);
                break;
        }
    }

    @Override
    public void onMengineException(@NonNull MengineApplication _application, @NonNull MengineParamLoggerException _exception) {
        if (BuildConfig.DEBUG == true) {
            return;
        }

        if (m_analyticsAllowed == false) {
            return;
        }

        AppMetrica.reportUnhandledException(_exception.EXCEPTION_THROWABLE);
    }
}
