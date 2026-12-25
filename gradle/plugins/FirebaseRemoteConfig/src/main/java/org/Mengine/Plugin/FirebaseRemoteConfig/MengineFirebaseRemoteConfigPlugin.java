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
    public void onAppCreate(@NonNull MengineApplication application) throws MengineServiceInvalidInitializeException {
        FirebaseRemoteConfig remoteConfig = FirebaseRemoteConfig.getInstance();

        FirebaseRemoteConfigSettings.Builder configSettingsBuilder = new FirebaseRemoteConfigSettings.Builder();

        if (BuildConfig.DEBUG == true) {
            configSettingsBuilder.setMinimumFetchIntervalInSeconds(0);
        }

        FirebaseRemoteConfigSettings configSettings = configSettingsBuilder.build();
        remoteConfig.setConfigSettingsAsync(configSettings);

        FirebaseApp app = FirebaseApp.getInstance();
        RemoteConfigComponent component = app.get(RemoteConfigComponent.class);

        component.registerRolloutsStateSubscriber("firebase", (@NonNull RolloutsState state) -> {
            this.logInfo("remote config rollouts state changed: %s", state);
        });

        Map<String, String> defaults = DefaultsXmlParser.getDefaultsFromXml(application, R.xml.remote_config_defaults);
        this.setRemoteConfigDefaults(defaults);

        remoteConfig.setDefaultsAsync(R.xml.remote_config_defaults)
            .addOnCompleteListener(task -> {
                boolean successful = task.isSuccessful();

                if (successful == false) {
                    Exception e = task.getException();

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
    public void onAppPost(@NonNull MengineApplication application) throws MengineServiceInvalidInitializeException {
        this.propagateRemoteConfigValues(false);
    }

    @Override
    public void onCreate(@NonNull MengineActivity activity, Bundle savedInstanceState) throws MengineServiceInvalidInitializeException {
        this.fetchAndActivate();
    }

    protected void setRemoteConfigDefaults(Map<String, String> defaults) {
        if (BuildConfig.DEBUG == true) {
            for (Map.Entry<String, String> entry : defaults.entrySet()) {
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

        m_defaults = defaults;
    }

    protected void fetchRemoteConfigValues(@NonNull FirebaseRemoteConfig remoteConfig) {
        Map<String, FirebaseRemoteConfigValue> remoteValues = remoteConfig.getAll();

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
    public JSONObject getRemoteConfigValue(@NonNull String name) {
        JSONObject value = MengineFragmentRemoteConfig.INSTANCE.getRemoteConfig(name);

        return value;
    }

    protected void propagateRemoteConfigValues(boolean updated) {
        MengineFragmentRemoteConfig.INSTANCE.remoteConfigPropagate(updated);
    }

    @Nullable
    private static String getUserIdSignal(@NonNull MengineApplication application, @NonNull MengineParamTransparencyConsent tcParam) {
        if (tcParam.getConsentAnalyticsWithTCF() == false) {
            return null;
        }

        String userId = application.getUserId();

        if (TextUtils.isEmpty(userId) == true) {
            return null;
        }

        return userId;
    }

    private CustomSignals makeCustomSignals(@NonNull MengineApplication application) {
        long installTimestamp = application.getInstallTimestamp();
        long sessionTimestamp = application.getSessionTimestamp();
        long installAgeSeconds = MengineUtils.getTimestampOffsetSeconds(sessionTimestamp, installTimestamp);

        long sessionDateYear = application.getSessionDateYear();
        long sessionDateMonth = application.getSessionDateMonth();
        long sessionDateDay = application.getSessionDateDay();
        long sessionDateHour = application.getSessionDateHour();
        long sessionDateWeekday = application.getSessionDateWeekday();
        long sessionRND = application.getSessionRND();
        long sessionGap = application.getSessionGap();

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

        MengineParamTransparencyConsent tcParam = application.getTransparencyConsent();

        String userId = MengineFirebaseRemoteConfigPlugin.getUserIdSignal(application, tcParam);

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
            .continueWithTask(task -> {
                if (task.isSuccessful() == false) {
                    this.logError("[ERROR] remote config invalid set custom signals: %s"
                        , task.getException()
                    );
                }

                return remoteConfig.fetchAndActivate();
            })
            .addOnSuccessListener(updated -> {
                m_prefetching = false;

                this.buildEvent("mng_fb_rc_fetch_success")
                    .addParameterBoolean("updated", updated)
                    .log();

                this.logInfo("remote config success fetch and activate updated: %b"
                    , updated
                );

                if (updated == false) {
                    return;
                }

                this.fetchRemoteConfigValues(remoteConfig);

                this.propagateRemoteConfigValues(true);
            }).addOnFailureListener(e -> {
                m_prefetching = false;

                this.buildEvent("mng_fb_rc_fetch_error")
                    .addParameterException("exception", e)
                    .log();

                this.logWarning("[WARNING] remote config invalid fetch and activate params: %s"
                    , e.getMessage()
                );
            }).addOnCanceledListener(() -> {
                m_prefetching = false;

                this.buildEvent("mng_fb_rc_fetch_cancel")
                    .log();

                this.logWarning("[WARNING] remote config invalid fetch and activate canceled");
            });
    }

    @Override
    public void onMengineTransparencyConsent(@NonNull MengineApplication application, @NonNull MengineParamTransparencyConsent tcParam) {
        String userId = MengineFirebaseRemoteConfigPlugin.getUserIdSignal(application, tcParam);

        CustomSignals signals = new CustomSignals.Builder()
            .put("user_id", userId)
            .build();

        FirebaseRemoteConfig.getInstance().setCustomSignals(signals)
            .addOnFailureListener(e -> {
                this.logError("[ERROR] remote config invalid set user id signal: %s"
                    , e.getMessage()
                );
            });
    }

    @Override
    public void onADIDChange(@NonNull MengineApplication application, @NonNull String adid) {
        //Empty
    }

    @Override
    public void onAcquisitionChange(@NonNull MengineApplication application, @NonNull MengineParamAcquisition acquisition) {
        this.fetchAndActivate();
    }
}
