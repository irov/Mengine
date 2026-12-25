package org.Mengine.Plugin.Amplitude;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.amplitude.android.Amplitude;
import com.amplitude.android.AutocaptureOption;
import com.amplitude.android.Configuration;
import com.amplitude.android.ConfigurationBuilder;
import com.amplitude.android.network.NetworkTrackingPlugin;
import com.amplitude.core.events.Revenue;
import com.amplitude.core.events.Identify;

import org.Mengine.Base.MengineAnalyticsEventCategory;
import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineListenerAdRevenue;
import org.Mengine.Base.MengineListenerAnalytics;
import org.Mengine.Base.MengineListenerApplication;
import org.Mengine.Base.MengineListenerTransparencyConsent;
import org.Mengine.Base.MengineListenerUser;
import org.Mengine.Base.MengineParamAdRevenue;
import org.Mengine.Base.MengineParamAnalyticsEvent;
import org.Mengine.Base.MengineParamTransparencyConsent;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineUtils;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import okhttp3.OkHttpClient;

public class MengineAmplitudePlugin extends MengineService implements MengineListenerApplication, MengineListenerUser, MengineListenerAnalytics, MengineListenerAdRevenue, MengineListenerTransparencyConsent {
    public static final String SERVICE_NAME = "Amplitude";
    public static final boolean SERVICE_EMBEDDING = true;
    public static final int SAVE_VERSION = 1;

    protected static final @StringRes int METADATA_API_KEY = R.string.mengine_amplitude_api_key;

    protected volatile Amplitude m_amplitude;

    private volatile boolean m_analyticsAllowed;

    @Override
    public void onAppPrepare(@NonNull MengineApplication application) throws MengineServiceInvalidInitializeException {
        MengineParamTransparencyConsent tcParam = application.getTransparencyConsent();

        if (tcParam.isPending() == true) {
            this.logInfo("start postponed: transparency consent pending");

            return;
        }

        this.onMengineTransparencyConsent(application, tcParam);
    }

    private void startAmplitude(@NonNull MengineApplication application) {
        String MengineAmplitudePlugin_ApiKey = this.getResourceString(METADATA_API_KEY);

        ConfigurationBuilder configurationBuilder = new ConfigurationBuilder(MengineAmplitudePlugin_ApiKey, application);
        Set<AutocaptureOption> autocaptureOptions = configurationBuilder.getAutocapture();
        autocaptureOptions.add(AutocaptureOption.SESSIONS);
        autocaptureOptions.add(AutocaptureOption.APP_LIFECYCLES);
        autocaptureOptions.add(AutocaptureOption.SCREEN_VIEWS);
        configurationBuilder.setFlushEventsOnClose(true);

        Configuration configuration = configurationBuilder.build();
        Amplitude amplitude = new Amplitude(configuration);

        Identify identify = new Identify();

        String installId = application.getInstallId();
        long installTimestamp = application.getInstallTimestamp();
        String installVersion = application.getInstallVersion();
        long installRND = application.getInstallRND();
        long sessionIndex = application.getSessionIndex();
        long sessionTimestamp = application.getSessionTimestamp();

        boolean is_publish = application.isBuildPublish();

        identify.set("is_publish", is_publish);
        identify.set("is_debug", BuildConfig.DEBUG);
        identify.set("install_id", installId);
        identify.set("install_timestamp", installTimestamp);
        identify.set("install_version", installVersion);
        identify.set("install_rnd", installRND);
        identify.set("session_index", sessionIndex);
        identify.set("session_timestamp", sessionTimestamp);

        String acquisitionNetwork = application.getAcquisitionNetwork();
        String acquisitionCampaign = application.getAcquisitionCampaign();

        identify.set("acquisition_network", acquisitionNetwork);
        identify.set("acquisition_campaign", acquisitionCampaign);

        long currentTimestamp = MengineUtils.getTimestamp();
        long lifeTime = currentTimestamp - installTimestamp;

        identify.set("life_time", lifeTime);

        amplitude.identify(identify);

        String userId = application.getUserId();

        if (userId != null) {
            amplitude.setUserId(userId);
        }

        amplitude.setDeviceId(installId);

        NetworkTrackingPlugin networkTrackingPlugin = new NetworkTrackingPlugin();

        OkHttpClient okHttpClient = new OkHttpClient.Builder()
            .addInterceptor(networkTrackingPlugin)
            .build();

        amplitude.add(networkTrackingPlugin);

        m_amplitude = amplitude;
    }

    @Nullable
    private Amplitude getAmplitudeForAnalytics() {
        if (m_analyticsAllowed == false) {
            return null;
        }

        return m_amplitude;
    }

    @Override
    public void onMengineTransparencyConsent(@NonNull MengineApplication application, @NonNull MengineParamTransparencyConsent tcParam) {
        boolean analyticsAllowed = tcParam.getConsentAnalyticsWithTCF();

        this.logInfo("consent ANALYTICS_STORAGE: %s"
            , analyticsAllowed
        );

        Amplitude amplitude = m_amplitude;

        if (analyticsAllowed == false) {
            m_analyticsAllowed = false;

            if (amplitude != null) {
                amplitude.setOptOut(true);
            }

            return;
        }

        if (amplitude == null) {
            this.startAmplitude(application);
        } else {
            amplitude.setOptOut(false);
        }

        m_analyticsAllowed = true;
    }

    @Override
    public void onAppTerminate(@NonNull MengineApplication application) {
        Amplitude amplitude = this.getAmplitudeForAnalytics();

        m_analyticsAllowed = false;
        m_amplitude = null;

        if (amplitude == null) {
            return;
        }

        amplitude.flush();
    }

    @Override
    public void onMengineChangeUserId(@NonNull MengineApplication application, String oldUserId, String newUserId) {
        if (m_amplitude == null) {
            return;
        }

        m_amplitude.setUserId(newUserId);
    }

    @Override
    public void onMengineRemoveUserData(@NonNull MengineApplication application) {
        if (m_amplitude == null) {
            return;
        }

        m_amplitude.reset();
    }

    @Override
    public void onMengineAnalyticsEvent(@NonNull MengineApplication application, @NonNull MengineParamAnalyticsEvent param) {
        Amplitude amplitude = this.getAmplitudeForAnalytics();

        if (amplitude == null) {
            return;
        }

        if (param.ANALYTICS_CATEGORY == MengineAnalyticsEventCategory.MengineAnalyticsEventCategory_System) {
            return;
        }

        Map<String, Object> total = new HashMap<>();
        total.putAll(param.ANALYTICS_BASES);
        total.putAll(param.ANALYTICS_PARAMETERS);

        amplitude.track(param.ANALYTICS_NAME, total);
    }

    @Override
    public void onMengineAnalyticsScreenView(@NonNull MengineApplication application, @NonNull String screenType, @NonNull String screenName) {
        Amplitude amplitude = this.getAmplitudeForAnalytics();

        if (amplitude == null) {
            return;
        }

        Map<String, Object> eventProperties = new HashMap<>();
        eventProperties.put("screen_type", screenType);
        eventProperties.put("screen_name", screenName);

        amplitude.track("screen_view", eventProperties);
    }

    @Override
    public void onMengineAnalyticsFlush(@NonNull MengineApplication application) {
        Amplitude amplitude = this.getAmplitudeForAnalytics();

        if (amplitude == null) {
            return;
        }

        amplitude.flush();
    }

    @Override
    public void onMengineAdRevenue(@NonNull MengineApplication application, @NonNull MengineParamAdRevenue revenue) {
        Amplitude amplitude = this.getAmplitudeForAnalytics();

        if (amplitude == null) {
            return;
        }

        Revenue r = new Revenue();
        r.setCurrency(revenue.ADREVENUE_REVENUE_CURRENCY);
        r.setPrice(revenue.ADREVENUE_REVENUE_VALUE);
        r.setRevenueType(revenue.ADREVENUE_FORMAT.getName());

        Map<String, Object> properties = new HashMap<>();
        properties.put("ad_mediation", revenue.ADREVENUE_MEDIATION.getName());
        properties.put("ad_unit_id", revenue.ADREVENUE_ADUNITID);
        properties.put("placement", revenue.ADREVENUE_PLACEMENT);
        properties.put("network", revenue.ADREVENUE_NETWORK);

        r.setProperties(properties);

        amplitude.revenue(r);
    }
}