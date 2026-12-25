package org.Mengine.Plugin.FirebaseAnalytics;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.Size;

import com.google.firebase.analytics.FirebaseAnalytics;

import org.Mengine.Base.MengineParamAcquisition;
import org.Mengine.Base.MengineAdFormat;
import org.Mengine.Base.MengineAdMediation;
import org.Mengine.Base.MengineParamAdRevenue;
import org.Mengine.Base.MengineParamAnalyticsEvent;
import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineListenerAcquisition;
import org.Mengine.Base.MengineListenerGame;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineListenerAdRevenue;
import org.Mengine.Base.MengineListenerAnalytics;
import org.Mengine.Base.MengineListenerApplication;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineListenerUser;
import org.Mengine.Base.MengineListenerTransparencyConsent;
import org.Mengine.Base.MengineParamTransparencyConsent;
import org.Mengine.Base.MengineParamTransparencyConsent.EConsentDecision;
import org.Mengine.Base.MengineParamTransparencyConsent.EConsentPurpose;
import org.Mengine.Base.MengineUtils;

import java.util.EnumMap;
import java.util.Map;
import org.Mengine.Base.MengineListenerAttribution;

public class MengineFirebaseAnalyticsPlugin extends MengineService implements MengineListenerAttribution, MengineListenerAnalytics, MengineListenerAdRevenue, MengineListenerTransparencyConsent, MengineListenerApplication, MengineListenerUser, MengineListenerGame, MengineListenerAcquisition {
    public static final String SERVICE_NAME = "FBAnalytics";
    public static final boolean SERVICE_EMBEDDING = true;

    FirebaseAnalytics m_firebaseAnalytics;

    private volatile boolean m_analyticsEnabled;
    private volatile boolean m_attributionEnabled;

    private void logEvent(@NonNull String _name, @NonNull Bundle _params) {
        if (m_analyticsEnabled == false) {
            return;
        }

        m_firebaseAnalytics.logEvent(_name, _params);
    }

    @Override
    public void onMengineAttribution(@NonNull MengineApplication _application, @NonNull @Size(min = 1L, max = 22L) String _name, @Nullable Object _value) {
        if (m_analyticsEnabled == false) {
            return;
        }

        String propertyName = "p_" + _name;
        @Size(max = 36L) String text = _value == null ? null : String.valueOf(_value);

        m_firebaseAnalytics.setUserProperty(propertyName, text);
    }

    @Override
    public void onAppPrepare(@NonNull MengineApplication _application) throws MengineServiceInvalidInitializeException {
        FirebaseAnalytics firebaseAnalytics = FirebaseAnalytics.getInstance(_application);

        m_firebaseAnalytics = firebaseAnalytics;

        MengineParamTransparencyConsent tcParam = _application.getTransparencyConsent();

        this.onMengineTransparencyConsent(_application, tcParam);
    }

    private void setupUserProperties(@NonNull MengineApplication _application) {
        FirebaseAnalytics firebaseAnalytics = m_firebaseAnalytics;

        String userId = _application.getUserId();
        if (userId != null) {
            firebaseAnalytics.setUserId(userId);
        }

        String installId = _application.getInstallId();
        long installTimestamp = _application.getInstallTimestamp();
        String installVersion = _application.getInstallVersion();
        long installRND = _application.getInstallRND();
        long sessionIndex = _application.getSessionIndex();

        boolean is_publish = _application.isBuildPublish();

        firebaseAnalytics.setUserProperty("is_publish", String.valueOf(is_publish));
        firebaseAnalytics.setUserProperty("is_debug", String.valueOf(BuildConfig.DEBUG));
        firebaseAnalytics.setUserProperty("install_id", installId);
        firebaseAnalytics.setUserProperty("install_timestamp", String.valueOf(installTimestamp));
        firebaseAnalytics.setUserProperty("install_version", installVersion);
        firebaseAnalytics.setUserProperty("install_rnd", String.valueOf(installRND));
        firebaseAnalytics.setUserProperty("session_index", String.valueOf(sessionIndex));

        firebaseAnalytics.setUserProperty("session_timestamp", null);

        String acquisitionNetwork = m_attributionEnabled ? _application.getAcquisitionNetwork() : null;
        String acquisitionCampaign = m_attributionEnabled ? _application.getAcquisitionCampaign() : null;

        firebaseAnalytics.setUserProperty("acquisition_network", acquisitionNetwork);
        firebaseAnalytics.setUserProperty("acquisition_campaign", acquisitionCampaign);

        long currentTimestamp = MengineUtils.getTimestamp();
        long lifeTime = currentTimestamp - installTimestamp;

        firebaseAnalytics.setUserProperty("life_time", String.valueOf(lifeTime));
    }

    @Override
    public synchronized void onAppTerminate(@NonNull MengineApplication _application) {
        m_analyticsEnabled = false;
        m_attributionEnabled = false;
        m_firebaseAnalytics = null;
    }

    @Override
    public void onMengineChangeUserId(@NonNull MengineApplication _application, String _oldUserId, String _newUserId) {
        if (m_analyticsEnabled == false) {
            return;
        }

        m_firebaseAnalytics.setUserId(_newUserId);
    }

    @Override
    public void onMengineRemoveUserData(@NonNull MengineApplication _application) {
        m_firebaseAnalytics.resetAnalyticsData();
        m_firebaseAnalytics.setUserId(null);
    }

    private void updateBundle(@NonNull Bundle _bundle, @NonNull Map<String, Object> _parameters) {
        for (Map.Entry<String, Object> entry : _parameters.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();

            if (value == null) {
                _bundle.putString(key, null);
            } else if (value instanceof Boolean boolValue) {
                _bundle.putBoolean(key, boolValue);
            } else if (value instanceof Integer intValue) {
                _bundle.putInt(key, intValue);
            } else if (value instanceof Long longValue) {
                _bundle.putLong(key, longValue);
            } else if (value instanceof Double doubleValue) {
                _bundle.putDouble(key, doubleValue);
            } else if (value instanceof String stringValue) {
                if (stringValue.length() > 100) {
                    String stringValue100 = stringValue.substring(0, 100);

                    _bundle.putString(key, stringValue100);
                } else {
                    _bundle.putString(key, stringValue);
                }
            } else {
                this.logError("[ERROR] unsupported parameter: %s value: %s class: %s"
                    , key
                    , value
                    , value.getClass()
                );
            }
        }
    }

    @Override
    public void onMengineAnalyticsEvent(@NonNull MengineApplication _application, @NonNull MengineParamAnalyticsEvent _param) {
        Bundle bundle = new Bundle();

        this.updateBundle(bundle, _param.ANALYTICS_BASES);
        this.updateBundle(bundle, _param.ANALYTICS_PARAMETERS);

        this.logEvent(_param.ANALYTICS_NAME, bundle);
    }

    @Override
    public void onMengineAnalyticsScreenView(@NonNull MengineApplication _application, @NonNull String _screenType, @NonNull String _screenName) {
        Bundle params = new Bundle();

        params.putString(FirebaseAnalytics.Param.SCREEN_CLASS, _screenType);
        params.putString(FirebaseAnalytics.Param.SCREEN_NAME, _screenName);

        this.logEvent(FirebaseAnalytics.Event.SCREEN_VIEW, params);
    }

    private static String getAdFormat(MengineAdFormat _adType) {
        if (_adType == MengineAdFormat.ADFORMAT_BANNER) {
            return "BANNER";
        } else if (_adType == MengineAdFormat.ADFORMAT_MREC) {
            return "MREC";
        } else if (_adType == MengineAdFormat.ADFORMAT_LEADER) {
            return "LEADER";
        } else if (_adType == MengineAdFormat.ADFORMAT_INTERSTITIAL) {
            return "INTERSTITIAL";
        } else if (_adType == MengineAdFormat.ADFORMAT_APPOPEN) {
            return "APPOPEN";
        } else if (_adType == MengineAdFormat.ADFORMAT_REWARDED) {
            return "REWARDED";
        } else if (_adType == MengineAdFormat.ADFORMAT_REWARDED_INTERSTITIAL) {
            return "REWARDED_INTERSTITIAL";
        } else if (_adType == MengineAdFormat.ADFORMAT_NATIVE) {
            return "NATIVE";
        }

        return "UNKNOWN";
    }

    private static String getAdMediation(MengineAdMediation _adMediation) {
        if (_adMediation == MengineAdMediation.ADMEDIATION_APPLOVINMAX) {
            return "appLovin";
        }

        if (_adMediation == MengineAdMediation.ADMEDIATION_ADMOB) {
            return "adMob";
        }

        return "unknown";
    }

    @Override
    public void onMengineAdRevenue(@NonNull MengineApplication _application, @NonNull MengineParamAdRevenue _revenue) {
        MengineAdMediation adMediation = _revenue.ADREVENUE_MEDIATION;
        String adFirebaseMediation = MengineFirebaseAnalyticsPlugin.getAdMediation(adMediation);
        String networkName = _revenue.ADREVENUE_NETWORK;
        MengineAdFormat adFormat = _revenue.ADREVENUE_FORMAT;
        String format = MengineFirebaseAnalyticsPlugin.getAdFormat(adFormat);
        String adUnitId = _revenue.ADREVENUE_ADUNITID;
        double revenueValue = _revenue.ADREVENUE_REVENUE_VALUE;
        String revenueCurrency = _revenue.ADREVENUE_REVENUE_CURRENCY;

        Bundle params = new Bundle();
        params.putString(FirebaseAnalytics.Param.AD_PLATFORM, adFirebaseMediation);
        params.putString(FirebaseAnalytics.Param.AD_SOURCE, networkName);
        params.putString(FirebaseAnalytics.Param.AD_FORMAT, format);
        params.putString(FirebaseAnalytics.Param.AD_UNIT_NAME, adUnitId);
        params.putDouble(FirebaseAnalytics.Param.VALUE, revenueValue);
        params.putString(FirebaseAnalytics.Param.CURRENCY, revenueCurrency);

        this.logEvent(FirebaseAnalytics.Event.AD_IMPRESSION, params);
    }

    @Override
    public synchronized void onMengineTransparencyConsent(@NonNull MengineApplication _application, @NonNull MengineParamTransparencyConsent _tcParam) {
        this.applyConsent(_application, _tcParam);
    }

    private static void putConsent(@NonNull Map<FirebaseAnalytics.ConsentType, FirebaseAnalytics.ConsentStatus> _values, @NonNull FirebaseAnalytics.ConsentType _type, @NonNull EConsentDecision _decision) {
        if (_decision == EConsentDecision.GRANTED) {
            _values.put(_type, FirebaseAnalytics.ConsentStatus.GRANTED);
        } else if (_decision == EConsentDecision.DENIED) {
            _values.put(_type, FirebaseAnalytics.ConsentStatus.DENIED);
        }
    }

    private void applyConsent(@NonNull MengineApplication _application, @NonNull MengineParamTransparencyConsent _tcParam) {
        m_analyticsEnabled = false;
        m_attributionEnabled = false;

        EConsentDecision analyticsStorage = _tcParam.getConsentDecision(EConsentPurpose.ANALYTICS_STORAGE);

        if (analyticsStorage != EConsentDecision.GRANTED) {
            m_firebaseAnalytics.setAnalyticsCollectionEnabled(false);
        }

        EConsentDecision adStorage = _tcParam.getConsentDecision(EConsentPurpose.AD_STORAGE);
        EConsentDecision adUserData = _tcParam.getConsentDecision(EConsentPurpose.AD_USER_DATA);
        EConsentDecision adPersonalization = _tcParam.getConsentDecision(EConsentPurpose.AD_PERSONALIZATION);

        // Firebase persists each supplied choice independently of the collection switch.
        Map<FirebaseAnalytics.ConsentType, FirebaseAnalytics.ConsentStatus> values = new EnumMap<>(FirebaseAnalytics.ConsentType.class);
        MengineFirebaseAnalyticsPlugin.putConsent(values, FirebaseAnalytics.ConsentType.ANALYTICS_STORAGE, analyticsStorage);
        MengineFirebaseAnalyticsPlugin.putConsent(values, FirebaseAnalytics.ConsentType.AD_STORAGE, adStorage);
        MengineFirebaseAnalyticsPlugin.putConsent(values, FirebaseAnalytics.ConsentType.AD_USER_DATA, adUserData);
        MengineFirebaseAnalyticsPlugin.putConsent(values, FirebaseAnalytics.ConsentType.AD_PERSONALIZATION, adPersonalization);

        if (values.isEmpty() == false) {
            m_firebaseAnalytics.setConsent(values);
        }

        this.logInfo("analytics_storage: %s ad_storage: %s ad_user_data: %s ad_personalization: %s"
            , analyticsStorage
            , adStorage
            , adUserData
            , adPersonalization
        );

        if (analyticsStorage != EConsentDecision.GRANTED) {
            return;
        }

        m_firebaseAnalytics.setAnalyticsCollectionEnabled(true);
        m_attributionEnabled = _tcParam.getConsentAttribution();
        this.setupUserProperties(_application);
        m_analyticsEnabled = true;
    }

    @Override
    public void onMengineUnlockAchievement(@NonNull MengineApplication _application, String _achievementId) {
        Bundle params = new Bundle();
        params.putString(FirebaseAnalytics.Param.ACHIEVEMENT_ID, _achievementId);

        this.logEvent(FirebaseAnalytics.Event.UNLOCK_ACHIEVEMENT, params);
    }

    @Override
    public void onMengineIncrementAchievement(@NonNull MengineApplication _application, String _achievementId, int _numSteps) {
        //Todo: implement increment achievement
    }

    @Override
    public void onMengineRevealAchievement(@NonNull MengineApplication _application, String _achievementId) {
        //Todo: implement reveal achievement
    }

    @Override
    public void onMengineSubmitLeaderboardScore(@NonNull MengineApplication _application, String _leaderboardId, long _score) {
        Bundle params = new Bundle();
        params.putLong(FirebaseAnalytics.Param.SCORE, _score);
        params.putString(FirebaseAnalytics.Param.CHARACTER, "LEADERBOARD_" + _leaderboardId);

        this.logEvent(FirebaseAnalytics.Event.POST_SCORE, params);
    }

    @Override
    public void onADIDChange(@NonNull MengineApplication _application, @NonNull String _adid) {
        //Empty
    }

    @Override
    public void onAcquisitionChange(@NonNull MengineApplication _application, @NonNull MengineParamAcquisition _acquisition) {
        if (m_attributionEnabled == false) {
            return;
        }

        m_firebaseAnalytics.setUserProperty("acquisition_network", _acquisition.ACQUISITION_NETWORK);
        m_firebaseAnalytics.setUserProperty("acquisition_campaign", _acquisition.ACQUISITION_CAMPAIGN);
    }
}
