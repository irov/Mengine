package org.Mengine.Plugin.Adjust;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.adjust.sdk.Adjust;
import com.adjust.sdk.AdjustAdRevenue;
import com.adjust.sdk.AdjustConfig;
import com.adjust.sdk.AdjustDeeplink;
import com.adjust.sdk.AdjustEvent;
import com.adjust.sdk.AdjustThirdPartySharing;
import com.adjust.sdk.LogLevel;
import com.adjust.sdk.OnDeferredDeeplinkResponseListener;

import org.Mengine.Base.BuildConfig;
import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineAdFormat;
import org.Mengine.Base.MengineAdMediation;
import org.Mengine.Base.MengineParamAdRevenue;
import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineListenerActivity;
import org.Mengine.Base.MengineListenerAdRevenue;
import org.Mengine.Base.MengineListenerApplication;
import org.Mengine.Base.MengineListenerPushToken;
import org.Mengine.Base.MengineListenerRemoteMessage;
import org.Mengine.Base.MengineListenerTransparencyConsent;
import org.Mengine.Base.MengineListenerUser;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineParamTransparencyConsent;
import org.Mengine.Base.MengineUtils;

public class MengineAdjustPlugin extends MengineService implements MengineListenerApplication, MengineListenerActivity, MengineListenerAdRevenue, MengineListenerTransparencyConsent, MengineListenerRemoteMessage, MengineListenerPushToken, MengineListenerUser {
    public static final String SERVICE_NAME = "Adjust";
    public static final boolean SERVICE_EMBEDDING = true;
    public static final int SAVE_VERSION = 1;

    public static final @StringRes int METADATA_APP_TOKEN = R.string.mengine_adjust_app_token;

    private volatile boolean m_attributionAllowed;

    private boolean m_started = false;
    private String m_pushToken;
    private Uri m_pendingDeeplink;

    private static final class AdjustLifecycleCallbacks implements Application.ActivityLifecycleCallbacks {
        @Override
        public void onActivityCreated(@NonNull Activity _activity, Bundle _savedInstanceState) {
            //Empty
        }

        @Override
        public void onActivityStarted(@NonNull Activity _activity) {
            //Empty
        }

        @Override
        public void onActivityResumed(@NonNull Activity _activity) {
            Adjust.onResume();
        }

        @Override
        public void onActivityPaused(@NonNull Activity _activity) {
            Adjust.onPause();
        }

        @Override
        public void onActivityStopped(@NonNull Activity _activity) {
            //Empty
        }

        @Override
        public void onActivitySaveInstanceState(@NonNull Activity _activity, @NonNull Bundle _outState) {
            //Empty
        }

        @Override
        public void onActivityDestroyed(@NonNull Activity _activity) {
            //Empty
        }
    }

    @Override
    public void onAppCreate(@NonNull MengineApplication _application) throws MengineServiceInvalidInitializeException {
        MengineParamTransparencyConsent tcParam = _application.getTransparencyConsent();

        if (tcParam.isPending() == true) {
            this.logInfo("start postponed: transparency consent pending");

            return;
        }

        this.updateConsent(_application, tcParam);
    }

    private void updateConsent(@NonNull MengineApplication _application, @NonNull MengineParamTransparencyConsent _tcParam) {
        boolean attributionAllowed = _tcParam.getConsentAttribution();

        this.logInfo("consent attributionAllowed: %s"
            , attributionAllowed
        );

        if (attributionAllowed == false) {
            m_attributionAllowed = false;

            if (_tcParam.isPending() == false) {
                m_pendingDeeplink = null;
            }

            if (m_started == true) {
                this.trackThirdPartySharing(_tcParam);
                Adjust.disable();
            }

            return;
        }

        // The SDK must receive sharing preferences before the first session.
        this.trackThirdPartySharing(_tcParam);

        // The SDK remembers that it was disabled between the launches.
        Adjust.enable();

        if (m_started == false) {
            m_started = true;

            this.startAdjust(_application);
        }

        m_attributionAllowed = true;

        if (m_pendingDeeplink != null) {
            Uri data = m_pendingDeeplink;
            m_pendingDeeplink = null;

            this.processDeeplink(_application, data);
        }

        if (m_pushToken == null) {
            return;
        }

        Context context = _application.getApplicationContext();
        Adjust.setPushToken(m_pushToken, context);
    }

    @Override
    public void onMengineChangeUserId(@NonNull MengineApplication _application, String _oldUserId, String _newUserId) {
        //Empty
    }

    @Override
    public void onMengineRemoveUserData(@NonNull MengineApplication _application) {
        m_pushToken = null;
        m_pendingDeeplink = null;
    }

    private void startAdjust(@NonNull MengineApplication _application) {
        String environment = (BuildConfig.DEBUG == true) ? AdjustConfig.ENVIRONMENT_SANDBOX : AdjustConfig.ENVIRONMENT_PRODUCTION;

        String MengineAdjustPlugin_AppToken = this.getResourceString(METADATA_APP_TOKEN);

        this.logInfo("%s: %s"
            , this.getResourceName(METADATA_APP_TOKEN)
            , MengineUtils.getRedactedValue(MengineAdjustPlugin_AppToken)
        );

        AdjustConfig config = new AdjustConfig(_application, MengineAdjustPlugin_AppToken, environment);

        if (BuildConfig.DEBUG == true) {
            config.setLogLevel(LogLevel.INFO);
        }

        Adjust.getAdid(_adid -> {
            if (m_attributionAllowed == false) {
                return;
            }

            this.logInfo("Adjust adid: %s"
                , MengineUtils.getRedactedValue(_adid)
            );

            _application.setADID(_adid);
        });

        config.setOnAttributionChangedListener(_attribution -> {
            if (m_attributionAllowed == false) {
                return;
            }

            this.logInfo("Adjust attribution changed: %s"
                , _attribution
            );

            if (_attribution == null) {
                return;
            }

            String network = _attribution.network;
            String campaign = _attribution.campaign;

            _application.setAcquisitionCampaign(network, campaign);
        });

        config.setOnEventTrackingSucceededListener(_eventSuccess -> {
            this.logInfo("Adjust event tracking succeeded: %s"
                , _eventSuccess
            );

            //ToDo
        });

        config.setOnEventTrackingFailedListener(_eventFailure -> {
            this.logInfo("Adjust event tracking failed: %s"
                , _eventFailure
            );

            //ToDo
        });

        config.setOnSessionTrackingSucceededListener(_sessionSuccess -> {
            this.logInfo("Adjust session tracking succeeded: %s"
                , _sessionSuccess
            );

            //ToDo
        });

        config.setOnSessionTrackingFailedListener(_sessionFailure -> {
            this.logInfo("Adjust session tracking failed: %s"
                , _sessionFailure
            );

            //ToDo
        });

        config.setOnDeferredDeeplinkResponseListener(_deeplink -> {
            this.logInfo("Adjust deferred deep link callback called: %s"
                , _deeplink
            );

            return true;
        });

        Adjust.initSdk(config);

        _application.registerActivityLifecycleCallbacks(new MengineAdjustPlugin.AdjustLifecycleCallbacks());
    }

    @Override
    public void onCreate(@NonNull MengineActivity _activity, Bundle _savedInstanceState) throws MengineServiceInvalidInitializeException {
        if (_savedInstanceState != null) {
            return;
        }

        Intent intent = _activity.getIntent();
        if (intent != null) {
            this.onNewIntent(_activity, intent);
        }
    }

    @Override
    public void onNewIntent(@NonNull MengineActivity _activity, Intent _intent) {
        Uri data = _intent.getData();
        if (data == null) {
            return;
        }

        MengineApplication application = this.getMengineApplication();

        if (m_attributionAllowed == false) {
            MengineParamTransparencyConsent consent = application.getTransparencyConsent();

            if (consent.isPending() == true) {
                m_pendingDeeplink = data;
            }

            return;
        }

        this.processDeeplink(application, data);
    }

    private void processDeeplink(@NonNull MengineApplication _application, @NonNull Uri _data) {
        AdjustDeeplink deeplink = new AdjustDeeplink(_data);
        Context context = _application.getApplicationContext();

        Adjust.processDeeplink(deeplink, context);
    }

    private static String getAdjustMediation(@NonNull MengineAdMediation _adMediation) {
        if (_adMediation == MengineAdMediation.ADMEDIATION_APPLOVINMAX) {
            return "applovin_max_sdk";
        }

        return "publisher_sdk";
    }

    // The SDK writes the token to the device even before the start.
    private void updatePushToken(@NonNull MengineApplication _application, String _token) {
        m_pushToken = _token;

        if (m_attributionAllowed == false) {
            return;
        }

        Context context = _application.getApplicationContext();

        Adjust.setPushToken(_token, context);
    }

    @Override
    public void onMengineChangePushToken(@NonNull MengineApplication _application, String _token) {
        this.updatePushToken(_application, _token);
    }

    @Override
    public void onMengineAdRevenue(@NonNull MengineApplication _application, @NonNull MengineParamAdRevenue _revenue) {
        if (m_attributionAllowed == false) {
            return;
        }

        MengineAdMediation mediation = _revenue.ADREVENUE_MEDIATION;
        String AdjustMediation = MengineAdjustPlugin.getAdjustMediation(mediation);
        String network = _revenue.ADREVENUE_NETWORK;
        MengineAdFormat adType = _revenue.ADREVENUE_FORMAT;
        String adUnitId = _revenue.ADREVENUE_ADUNITID;
        String placement = _revenue.ADREVENUE_PLACEMENT;
        double revenueValue = _revenue.ADREVENUE_REVENUE_VALUE;
        String revenuePrecision = _revenue.ADREVENUE_REVENUE_PRECISION;
        String revenueCurrency = _revenue.ADREVENUE_REVENUE_CURRENCY;

        AdjustAdRevenue adjustAdRevenue = new AdjustAdRevenue(AdjustMediation);
        adjustAdRevenue.setRevenue(revenueValue, revenueCurrency);
        adjustAdRevenue.setAdRevenueNetwork(network);
        adjustAdRevenue.setAdRevenueUnit(adUnitId);
        adjustAdRevenue.setAdRevenuePlacement(placement);

        Adjust.trackAdRevenue(adjustAdRevenue);
    }

    @Override
    public void onMengineTransparencyConsent(@NonNull MengineApplication _application, @NonNull MengineParamTransparencyConsent _tcParam) {
        this.updateConsent(_application, _tcParam);
    }

    private void trackThirdPartySharing(@NonNull MengineParamTransparencyConsent _tcParam) {
        // Here it is the region itself, the player may be asked outside of it too.
        boolean EEA = _tcParam.isEEA() == true && _tcParam.TRANSPARENCYCONSENT_GDPRAPPLIES == 1;
        boolean AD_PERSONALIZATION = _tcParam.getConsentAdPersonalization();
        boolean AD_USER_DATA = _tcParam.getConsentAdUserData();

        AdjustThirdPartySharing adjustThirdPartySharing = new AdjustThirdPartySharing(null);
        adjustThirdPartySharing.addGranularOption("google_dma", "eea", EEA ? "1" : "0");
        adjustThirdPartySharing.addGranularOption("google_dma", "ad_personalization", AD_PERSONALIZATION ? "1" : "0");
        adjustThirdPartySharing.addGranularOption("google_dma", "ad_user_data", AD_USER_DATA ? "1" : "0");

        this.logInfo("AdjustThirdPartySharing: %s"
            , adjustThirdPartySharing.getGranularOptions()
        );

        Adjust.trackThirdPartySharing(adjustThirdPartySharing);
    }

    @Override
    public void onMengineRemoteMessageNewToken(@NonNull MengineApplication _application, String _token) {
        this.updatePushToken(_application, _token);
    }

    public void eventTracking(String _token) {
        if (m_attributionAllowed == false) {
            return;
        }

        this.logInfo("eventTracking token: %s"
            , _token
        );

        AdjustEvent adjustEvent = new AdjustEvent(_token);

        Adjust.trackEvent(adjustEvent);
    }

    public void revenueTracking(String _token, double _amount, String _currency) {
        if (m_attributionAllowed == false) {
            return;
        }

        this.logInfo("revenueTracking token: %s amount: %f currency: %s"
            , _token
            , _amount
            , _currency
        );

        AdjustEvent adjustEvent = new AdjustEvent(_token);
        adjustEvent.setRevenue(_amount, _currency);

        Adjust.trackEvent(adjustEvent);
    }
}