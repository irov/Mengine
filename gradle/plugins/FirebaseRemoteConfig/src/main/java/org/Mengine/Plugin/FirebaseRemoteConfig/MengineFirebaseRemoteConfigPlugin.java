package org.Mengine.Plugin.FirebaseRemoteConfig;

import android.os.Bundle;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.FirebaseApp;
import com.google.firebase.remoteconfig.CustomSignals;
import com.google.firebase.remoteconfig.FirebaseRemoteConfig;
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings;
import com.google.firebase.remoteconfig.FirebaseRemoteConfigValue;
import com.google.firebase.remoteconfig.RemoteConfigComponent;
import com.google.firebase.remoteconfig.internal.DefaultsXmlParser;
import com.google.firebase.remoteconfig.interop.rollouts.RolloutsState;

import org.Mengine.Base.MengineParamAcquisition;
import org.Mengine.Base.MengineParamTransparencyConsent;
import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineFragmentRemoteConfig;
import org.Mengine.Base.MengineListenerAcquisition;
import org.Mengine.Base.MengineNetwork;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineListenerActivity;
import org.Mengine.Base.MengineListenerApplication;
import org.Mengine.Base.MengineListenerTransparencyConsent;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineUtils;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

public class MengineFirebaseRemoteConfigPlugin extends MengineService implements MengineListenerApplication, MengineListenerActivity, MengineListenerAcquisition, MengineListenerTransparencyConsent {
    public static final String SERVICE_NAME = "FBRemoteConfig";
    public static final boolean SERVICE_EMBEDDING = true;

    private Map<String, String> m_defaults = new HashMap<>();

    private volatile boolean m_prefetching = false;

    @Override
    public void onAppCreate(@NonNull MengineApplication _application) throws MengineServiceInvalidInitializeException {
        FirebaseRemoteConfig remoteConfig = FirebaseRemoteConfig.getInstance();

        FirebaseRemoteConfigSettings.Builder configSettingsBuilder = new FirebaseRemoteConfigSettings.Builder();

        if (BuildConfig.DEBUG == true) {
            configSettingsBuilder.setMinimumFetchIntervalInSeconds(0);
        }

        FirebaseRemoteConfigSettings configSettings = configSettingsBuilder.build();
        remoteConfig.setConfigSettingsAsync(configSettings);

        FirebaseApp app = FirebaseApp.getInstance();
        RemoteConfigComponent component = app.get(RemoteConfigComponent.class);

        component.registerRolloutsStateSubscriber("firebase", (@NonNull RolloutsState _state) -> {
            this.logInfo("remote config rollouts state changed: %s", _state);
        });

        Map<String, String> defaults = DefaultsXmlParser.getDefaultsFromXml(_application, R.xml.remote_config_defaults);
        this.setRemoteConfigDefaults(defaults);

        remoteConfig.setDefaultsAsync(R.xml.remote_config_defaults)
            .addOnCompleteListener(_task -> {
                boolean successful = _task.isSuccessful();

                if (successful == false) {
                    Exception e = _task.getException();

                    this.logWarning("[WARNING] remote config invalid set defaults params: %s"
                        , e != null ? e.getMessage() : "unknown exception"
                    );
                } else {
                    this.logInfo("remote config defaults set successfully");
                }
            });

        this.fetchRemoteConfigValues(remoteConfig);
    }

    @Override
    public void onAppPost(@NonNull MengineApplication _application) throws MengineServiceInvalidInitializeException {
        this.propagateRemoteConfigValues(false);
    }

    @Override
    public void onCreate(@NonNull MengineActivity _activity, Bundle _savedInstanceState) throws MengineServiceInvalidInitializeException {
        this.fetchAndActivate();
    }

    protected void setRemoteConfigDefaults(Map<String, String> _defaults) {
        if (BuildConfig.DEBUG == true) {
            for (Map.Entry<String, String> entry : _defaults.entrySet()) {
                String key = entry.getKey();
                String value = entry.getValue();

                try {
                    new JSONObject(value);
                } catch (final JSONException e) {
                    this.assertionError("remote config default invalid json key: %s value: %s exception: %s"
                        , key
                        , value
                        , e.getMessage()
                    );
                }
            }
        }

        m_defaults = _defaults;
    }

    protected void fetchRemoteConfigValues(@NonNull FirebaseRemoteConfig _remoteConfig) {
        Map<String, FirebaseRemoteConfigValue> remoteValues = _remoteConfig.getAll();

        Map<String, JSONObject> configs = new HashMap<>();
        Map<String, Integer> ids = new HashMap<>();

        for (Map.Entry<String, String> entry : m_defaults.entrySet()) {
            String key = entry.getKey();

            FirebaseRemoteConfigValue value = remoteValues.get(key);

            String value_string;

            if (value == null) {
                String default_value = m_defaults.get(key);

                this.logDebug("remote config invalid key: %s not found in configs: %s setting default value: %s"
                    , key
                    , remoteValues.keySet()
                    , default_value
                );

                value_string = default_value;
            } else {
                value_string = value.asString();
            }

            JSONObject value_json;

            try {
                value_json = new JSONObject(value_string);
            } catch (final JSONException e) {
                this.logException(e, Map.of(
                    "key", key,
                    "value", value_string
                ));

                continue;
            }

            configs.put(key, value_json);

            int id = value_json.optInt("id", 0);

            ids.put(key, id);
        }

        this.logInfo("remote config values: %s"
            , configs
        );

        JSONObject extraKeys = new JSONObject();
        for (Map.Entry<String, FirebaseRemoteConfigValue> entry : remoteValues.entrySet()) {
            String key = entry.getKey();

            if (m_defaults.containsKey(key) == false) {
                FirebaseRemoteConfigValue value = entry.getValue();
                String value_string = value.asString();

                try {
                    extraKeys.put(key, value_string);
                } catch (final JSONException e) {
                    this.logException(e, Map.of(
                        "key", key,
                        "value", value_string
                    ));
                }
            }
        }

        if (extraKeys.length() > 0) {
            this.logWarning("remote config extra keys (not in defaults): %s"
                , extraKeys
            );
        }

        MengineFragmentRemoteConfig.INSTANCE.remoteConfigFetch(configs, ids);
    }

    @Nullable
    public JSONObject getRemoteConfigValue(@NonNull String _name) {
        JSONObject value = MengineFragmentRemoteConfig.INSTANCE.getRemoteConfig(_name);

        return value;
    }

    protected void propagateRemoteConfigValues(boolean _updated) {
        MengineFragmentRemoteConfig.INSTANCE.remoteConfigPropagate(_updated);
    }

    @Nullable
    private static String getUserIdSignal(@NonNull MengineApplication _application, @NonNull MengineParamTransparencyConsent _tcParam) {
        if (_tcParam.getConsentAnalyticsWithTCF() == false) {
            return null;
        }

        String userId = _application.getUserId();

        if (TextUtils.isEmpty(userId) == true) {
            return null;
        }

        return userId;
    }

    private CustomSignals makeCustomSignals(@NonNull MengineApplication _application) {
        long installTimestamp = _application.getInstallTimestamp();
        long sessionTimestamp = _application.getSessionTimestamp();
        long installAgeSeconds = MengineUtils.getTimestampOffsetSeconds(sessionTimestamp, installTimestamp);

        long sessionDateYear = _application.getSessionDateYear();
        long sessionDateMonth = _application.getSessionDateMonth();
        long sessionDateDay = _application.getSessionDateDay();
        long sessionDateHour = _application.getSessionDateHour();
        long sessionDateWeekday = _application.getSessionDateWeekday();
        long sessionRND = _application.getSessionRND();
        long sessionGap = _application.getSessionGap();

        CustomSignals.Builder builder = new CustomSignals.Builder()
            .put("session_dateyear", sessionDateYear)
            .put("session_datemonth", sessionDateMonth)
            .put("session_dateday", sessionDateDay)
            .put("session_datehour", sessionDateHour)
            .put("session_dateweekday", sessionDateWeekday)
            .put("session_timestamp", sessionTimestamp)
            .put("session_rnd", sessionRND)
            .put("session_gap", sessionGap)
            .put("install_age", installAgeSeconds);

        MengineParamTransparencyConsent tcParam = _application.getTransparencyConsent();

        String userId = MengineFirebaseRemoteConfigPlugin.getUserIdSignal(_application, tcParam);

        builder.put("user_id", userId);

        CustomSignals signals = builder.build();

        return signals;
    }

    protected void fetchAndActivate() {
        if (MengineNetwork.isNetworkAvailable() == false) {
            this.logInfo("remote config invalid network not available");

            return;
        }

        if (m_prefetching == true) {
            return;
        }

        MengineApplication application = this.getMengineApplication();

        if (application == null) {
            return;
        }

        FirebaseRemoteConfig remoteConfig = FirebaseRemoteConfig.getInstance();
        CustomSignals signals = this.makeCustomSignals(application);

        this.buildEvent("mng_fb_rc_fetch")
            .log();

        m_prefetching = true;

        remoteConfig.setCustomSignals(signals)
            .continueWithTask(_task -> {
                if (_task.isSuccessful() == false) {
                    this.logError("[ERROR] remote config invalid set custom signals: %s"
                        , _task.getException()
                    );
                }

                return remoteConfig.fetchAndActivate();
            })
            .addOnSuccessListener(_updated -> {
                m_prefetching = false;

                this.buildEvent("mng_fb_rc_fetch_success")
                    .addParameterBoolean("updated", _updated)
                    .log();

                this.logInfo("remote config success fetch and activate updated: %b"
                    , _updated
                );

                if (_updated == false) {
                    return;
                }

                this.fetchRemoteConfigValues(remoteConfig);

                this.propagateRemoteConfigValues(true);
            }).addOnFailureListener(_e -> {
                m_prefetching = false;

                this.buildEvent("mng_fb_rc_fetch_error")
                    .addParameterException("exception", _e)
                    .log();

                this.logWarning("[WARNING] remote config invalid fetch and activate params: %s"
                    , _e.getMessage()
                );
            }).addOnCanceledListener(() -> {
                m_prefetching = false;

                this.buildEvent("mng_fb_rc_fetch_cancel")
                    .log();

                this.logWarning("[WARNING] remote config invalid fetch and activate canceled");
            });
    }

    @Override
    public void onMengineTransparencyConsent(@NonNull MengineApplication _application, @NonNull MengineParamTransparencyConsent _tcParam) {
        String userId = MengineFirebaseRemoteConfigPlugin.getUserIdSignal(_application, _tcParam);

        CustomSignals signals = new CustomSignals.Builder()
            .put("user_id", userId)
            .build();

        FirebaseRemoteConfig.getInstance().setCustomSignals(signals)
            .addOnFailureListener(_e -> {
                this.logError("[ERROR] remote config invalid set user id signal: %s"
                    , _e.getMessage()
                );
            });
    }

    @Override
    public void onADIDChange(@NonNull MengineApplication _application, @NonNull String _adid) {
        //Empty
    }

    @Override
    public void onAcquisitionChange(@NonNull MengineApplication _application, @NonNull MengineParamAcquisition _acquisition) {
        this.fetchAndActivate();
    }
}
