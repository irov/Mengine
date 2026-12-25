package org.Mengine.Plugin.DataDog;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.datadog.android.Datadog;
import com.datadog.android.DatadogSite;
import com.datadog.android.core.configuration.Configuration;
import com.datadog.android.log.Logger;
import com.datadog.android.log.Logs;
import com.datadog.android.log.LogsConfiguration;
import com.datadog.android.privacy.TrackingConsent;

import org.Mengine.Base.BuildConfig;
import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineFragmentRemoteConfig;
import org.Mengine.Base.MengineListenerActivity;
import org.Mengine.Base.MengineListenerApplication;
import org.Mengine.Base.MengineListenerLogger;
import org.Mengine.Base.MengineListenerRemoteConfig;
import org.Mengine.Base.MengineListenerUser;
import org.Mengine.Base.MengineListenerTransparencyConsent;
import org.Mengine.Base.MengineLog;
import org.Mengine.Base.MengineParamLoggerException;
import org.Mengine.Base.MengineParamLoggerMessage;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineParamTransparencyConsent;
import org.Mengine.Base.MengineUtils;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Map;
import java.util.Objects;

public class MengineDataDogPlugin extends MengineService implements MengineListenerLogger, MengineListenerApplication, MengineListenerActivity, MengineListenerUser, MengineListenerRemoteConfig, MengineListenerTransparencyConsent {
    public static final String SERVICE_NAME = "DataDog";
    public static final boolean SERVICE_EMBEDDING = true;

    public static final @StringRes int METADATA_SITE = R.string.mengine_datadog_site;
    public static final @StringRes int METADATA_CLIENT_TOKEN = R.string.mengine_datadog_client_token;

    private volatile boolean m_enableDebugMessage = false;
    private volatile boolean m_enableInfoMessage = false;

    private Logger m_loggerDataDog;

    protected boolean getEnableDebugMessage() {
        return m_enableDebugMessage;
    }

    protected boolean getEnableInfoMessage() {
        return m_enableInfoMessage;
    }

    protected TrackingConsent getTrackingConsent(@NonNull MengineParamTransparencyConsent _consentParam) {
        if (_consentParam.isPending() == true) {
            return TrackingConsent.PENDING;
        }

        if (_consentParam.getConsentDiagnostics() == true) {
            return TrackingConsent.GRANTED;
        }

        return TrackingConsent.NOT_GRANTED;
    }

    @Override
    public void onAppPrepare(@NonNull MengineApplication _application) throws MengineServiceInvalidInitializeException {
        String MengineDataDogPlugin_Site = this.getResourceString(METADATA_SITE);

        this.logInfo("%s: %s"
            , this.getResourceName(METADATA_SITE)
            , MengineUtils.getRedactedValue(MengineDataDogPlugin_Site)
        );

        DatadogSite site;

        if (Objects.equals(MengineDataDogPlugin_Site, "us1") == true) {
            site = DatadogSite.US1;
        } else if (Objects.equals(MengineDataDogPlugin_Site, "us3") == true) {
            site = DatadogSite.US3;
        } else if (Objects.equals(MengineDataDogPlugin_Site, "us5") == true) {
            site = DatadogSite.US5;
        } else if (Objects.equals(MengineDataDogPlugin_Site, "us1_fed") == true) {
            site = DatadogSite.US1_FED;
        } else if (Objects.equals(MengineDataDogPlugin_Site, "eu1") == true) {
            site = DatadogSite.EU1;
        } else {
            this.invalidInitialize("initialize unknown site: %s"
                , MengineDataDogPlugin_Site
            );

            return;
        }

        String MengineDataDogPlugin_ClientToken = this.getResourceString(METADATA_CLIENT_TOKEN);

        this.logInfo("%s: %s"
            , this.getResourceName(METADATA_CLIENT_TOKEN)
            , MengineUtils.getRedactedValue(MengineDataDogPlugin_ClientToken)
        );

        boolean crashReportsEnabled = false;

        boolean is_publish = _application.isBuildPublish();

        String clientToken = MengineDataDogPlugin_ClientToken;
        String envName = (is_publish == true) ? "prod" : "dev";
        String variant = "";

        Configuration config = new Configuration.Builder(clientToken, envName, variant)
            .useSite(site)
            .setCrashReportsEnabled(crashReportsEnabled)
            .build();

        Context context = _application.getApplicationContext();

        MengineParamTransparencyConsent consentParam = _application.getTransparencyConsent();

        TrackingConsent consent = this.getTrackingConsent(consentParam);

        this.logInfo("Initializing Datadog SDK");

        if (Datadog.initialize(context, config, consent) == null) {
            this.logError("Datadog initialize failed");

            return;
        }

        if (BuildConfig.DEBUG == true) {
            Datadog.setVerbosity(Log.INFO);
        }

        String userId = _application.getUserId();
        this.updateUser(_application, consent, userId);

        LogsConfiguration logsConfig = new LogsConfiguration.Builder()
            .build();
        Logs.enable(logsConfig);

        String packageName = context.getPackageName();
        
        Logger logger = new Logger.Builder()
            .setService(packageName)
            .setNetworkInfoEnabled(false)
            .setLogcatLogsEnabled(false)
            .build();

        try {
            JSONObject attributes = new JSONObject();

            int versionCode = _application.getVersionCode();
            attributes.put("version.code", versionCode);

            String versionName = _application.getVersionName();
            attributes.put("version.name", versionName);

            long installTimestamp = _application.getInstallTimestamp();
            attributes.put("install.timestamp", installTimestamp);

            String installVersion = _application.getInstallVersion();
            attributes.put("install.version", installVersion);

            long installRND = _application.getInstallRND();
            attributes.put("install.rnd", installRND);

            String sessionId = _application.getSessionId();
            attributes.put("session.id", sessionId);

            long sessionIndex = _application.getSessionIndex();
            attributes.put("session.index", sessionIndex);

            long sessionTimestamp = _application.getSessionTimestamp();
            attributes.put("session.timestamp", sessionTimestamp);

            long sessionRND = _application.getSessionRND();
            attributes.put("session.rnd", sessionRND);

            String osVersion = _application.getOSVersion();
            attributes.put("os.version", osVersion);

            int sdkVersion = _application.getSDKVersion();
            attributes.put("os.sdk", sdkVersion);

            String deviceManufacturer = _application.getDeviceManufacturer();
            attributes.put("device.manufacturer", deviceManufacturer);

            String deviceBrand = _application.getDeviceBrand();
            attributes.put("device.brand", deviceBrand);

            String deviceModel = _application.getDeviceModel();
            attributes.put("device.model", deviceModel);

            logger.addAttribute("mng_base", attributes);
        } catch (JSONException e) {
            this.logException(e, Map.of());
        }

        if (BuildConfig.DEBUG == true) {
            logger.addTag("debug");
        } else {
            logger.addTag("release");
        }

        m_loggerDataDog = logger;
    }

    @Override
    public void onDestroy(@NonNull MengineActivity _activity) {
        m_loggerDataDog = null;
    }

    @Override
    public void onMengineChangeUserId(@NonNull MengineApplication _application, String _oldUserId, String _newUserId) {
        MengineParamTransparencyConsent consentParam = _application.getTransparencyConsent();

        TrackingConsent consent = this.getTrackingConsent(consentParam);

        this.updateUser(_application, consent, _newUserId);
    }

    private void updateUser(@NonNull MengineApplication _application, TrackingConsent _consent, String _userId) {
        if (_consent != TrackingConsent.GRANTED || _userId == null) {
            Datadog.clearUserInfo();

            return;
        }

        String installId = _application.getInstallId();

        Datadog.setUserInfo(_userId, null, null, Map.of("install_id", installId));
    }

    @Override
    public void onMengineRemoveUserData(@NonNull MengineApplication _application) {
        Datadog.clearUserInfo();
        Datadog.clearAllData();
    }

    @Override
    public void onMengineLog(@NonNull MengineApplication _application, @NonNull MengineParamLoggerMessage _message) {
        if (m_loggerDataDog == null) {
            return;
        }

        if (MengineLog.isFilter(_message.MESSAGE_FILTER, MengineLog.LFILTER_PROTECTED) == true) {
            return;
        }

        if (_message.MESSAGE_LEVEL == MengineLog.LM_VERBOSE || _message.MESSAGE_LEVEL == MengineLog.LM_DEBUG) {
            return;
        }

        Map<String, Object> attributes = BuildConfig.DEBUG == true ? Map.of("mng_record", Map.of(
            "code.category", _message.MESSAGE_CATEGORY,
            "code.thread", _message.MESSAGE_THREAD,
            "code.file", _message.MESSAGE_FILE != null ? _message.MESSAGE_FILE : "empty",
            "code.line", _message.MESSAGE_LINE,
            "code.function", _message.MESSAGE_FUNCTION != null ? _message.MESSAGE_FUNCTION : "empty"
            )
        ) : Map.of("mng_record", Map.of(
            "code.category", _message.MESSAGE_CATEGORY,
            "code.thread", _message.MESSAGE_THREAD
            )
        );

        switch (_message.MESSAGE_LEVEL) {
            case MengineLog.LM_INFO:
                boolean enableInfoMessage = this.getEnableInfoMessage();

                if (enableInfoMessage == true) {
                    m_loggerDataDog.i(_message.MESSAGE_DATA, null, attributes);
                }
                return;
            case MengineLog.LM_MESSAGE:
            case MengineLog.LM_MESSAGE_RELEASE:
                boolean enableDebugMessage = this.getEnableDebugMessage();

                if (enableDebugMessage == true || BuildConfig.DEBUG == true) {
                    m_loggerDataDog.i(_message.MESSAGE_DATA, null, attributes);
                }
                break;
            case MengineLog.LM_WARNING:
                m_loggerDataDog.w(_message.MESSAGE_DATA, null, attributes);
                break;
            case MengineLog.LM_ERROR:
                m_loggerDataDog.e(_message.MESSAGE_DATA, null, attributes);
                break;
            case MengineLog.LM_FATAL:
                m_loggerDataDog.wtf(_message.MESSAGE_DATA, null, attributes);
                break;
        }
    }

    @Override
    public void onMengineException(@NonNull MengineApplication _application, @NonNull MengineParamLoggerException _exception) {
        if (m_loggerDataDog == null) {
            return;
        }

        m_loggerDataDog.wtf("MengineException", _exception.EXCEPTION_THROWABLE, _exception.EXCEPTION_ATTRIBUTES);
    }

    @Override
    public void onMengineRemoteConfigFetch(@NonNull MengineApplication _application, boolean _updated, @NonNull Map<String, JSONObject> _configs, @NonNull Map<String, Integer> _ids) {
        JSONObject datadog_debug_message = _configs.getOrDefault("datadog_debug_message", null);

        if (datadog_debug_message != null) {
            m_enableDebugMessage = datadog_debug_message.optBoolean("enable", false);
        }

        JSONObject datadog_info_message = _configs.getOrDefault("datadog_info_message", null);

        if (datadog_info_message != null) {
            m_enableInfoMessage = datadog_info_message.optBoolean("enable", false);
        }

        if (m_loggerDataDog != null) {
            m_loggerDataDog.addAttribute("mng_ids", _ids);
        }
    }

    @Override
    public void onMengineTransparencyConsent(@NonNull MengineApplication _application, @NonNull MengineParamTransparencyConsent _tcParam) {
        TrackingConsent consent = this.getTrackingConsent(_tcParam);

        Datadog.setTrackingConsent(consent);

        String userId = _application.getUserId();
        this.updateUser(_application, consent, userId);
    }
}
