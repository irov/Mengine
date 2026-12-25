package org.Mengine.Plugin.FirebaseCrashlytics;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Size;

import com.google.firebase.crashlytics.CustomKeysAndValues;
import com.google.firebase.crashlytics.FirebaseCrashlytics;

import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineFatalErrorException;
import org.Mengine.Base.MengineLog;
import org.Mengine.Base.MengineParamLoggerException;
import org.Mengine.Base.MengineParamLoggerMessage;
import org.Mengine.Base.MengineParamTransparencyConsent;
import org.Mengine.Base.MengineNative;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineListenerActivity;
import org.Mengine.Base.MengineListenerApplication;
import org.Mengine.Base.MengineListenerEngine;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineListenerLogger;
import org.Mengine.Base.MengineListenerTransparencyConsent;
import org.Mengine.Base.MengineListenerUser;
import org.Mengine.Base.MengineUI;
import org.Mengine.Base.MengineUtils;
import org.json.JSONArray;

import java.util.List;
import java.util.Map;

public class MengineFirebaseCrashlyticsPlugin extends MengineService implements MengineListenerLogger, MengineListenerApplication, MengineListenerActivity, MengineListenerEngine, MengineListenerUser, MengineListenerTransparencyConsent {
    public static final String SERVICE_NAME = "FBCrashlytics";
    public static final boolean SERVICE_EMBEDDING = true;

    private boolean m_previousExecutionExpectedExit;
    private volatile boolean m_playerIdentificationAllowed = false;

    @Override
    public void onAppInit(@NonNull MengineApplication application, boolean isMainProcess) throws MengineServiceInvalidInitializeException {
        if (isMainProcess == true) {
            m_previousExecutionExpectedExit = application.consumeExpectedProcessExit();
        }

        boolean is_publish = application.isBuildPublish();
        FirebaseCrashlytics.getInstance().setCustomKey("is_publish", is_publish);
        FirebaseCrashlytics.getInstance().setCustomKey("is_debug", BuildConfig.DEBUG);

        boolean isDebuggerConnected = MengineUtils.isDebuggerConnected();

        if (is_publish == false && isDebuggerConnected == false) {
            FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(false);
        }
    }

    @Override
    public void onAppPrepare(@NonNull MengineApplication application) throws MengineServiceInvalidInitializeException {
        MengineParamTransparencyConsent tcParam = application.getTransparencyConsent();
        this.onMengineTransparencyConsent(application, tcParam);

        long installTimestamp = application.getInstallTimestamp();
        String installVersion = application.getInstallVersion();
        long sessionIndex = application.getSessionIndex();
        long sessionTimestamp = application.getSessionTimestamp();
        long sessionRND = application.getSessionRND();

        FirebaseCrashlytics.getInstance().setCustomKey("install_timestamp", installTimestamp);
        FirebaseCrashlytics.getInstance().setCustomKey("install_version", installVersion);
        FirebaseCrashlytics.getInstance().setCustomKey("session_index", sessionIndex);
        FirebaseCrashlytics.getInstance().setCustomKey("session_timestamp", sessionTimestamp);
        FirebaseCrashlytics.getInstance().setCustomKey("session_rnd", sessionRND);
    }

    // Crashes are reported in any case, but whose they are only with the consent of the player.
    @Override
    public void onMengineTransparencyConsent(@NonNull MengineApplication application, @NonNull MengineParamTransparencyConsent tcParam) {
        boolean ANALYTICS_STORAGE = tcParam.getConsentAnalyticsWithTCF();

        m_playerIdentificationAllowed = ANALYTICS_STORAGE;

        boolean attributionAllowed = ANALYTICS_STORAGE && tcParam.getConsentAttribution();
        String acquisitionNetwork = attributionAllowed ? application.getAcquisitionNetwork() : "";
        String acquisitionCampaign = attributionAllowed ? application.getAcquisitionCampaign() : "";

        FirebaseCrashlytics.getInstance().setCustomKey("acquisition_network", acquisitionNetwork);
        FirebaseCrashlytics.getInstance().setCustomKey("acquisition_campaign", acquisitionCampaign);

        if (ANALYTICS_STORAGE == false) {
            FirebaseCrashlytics.getInstance().setUserId("");
            FirebaseCrashlytics.getInstance().setCustomKey("install_id", "");
            FirebaseCrashlytics.getInstance().setCustomKey("install_rnd", "");

            return;
        }

        String userId = application.getUserId();

        if (userId != null) {
            FirebaseCrashlytics.getInstance().setUserId(userId);
        }

        String installId = application.getInstallId();
        long installRND = application.getInstallRND();

        FirebaseCrashlytics.getInstance().setCustomKey("install_id", installId);
        FirebaseCrashlytics.getInstance().setCustomKey("install_rnd", installRND);
    }

    @Override
    public void onCreate(@NonNull MengineActivity activity, Bundle savedInstanceState) throws MengineServiceInvalidInitializeException {
        if (BuildConfig.DEBUG == true) {
            boolean didCrashOnPreviousExecution = FirebaseCrashlytics.getInstance().didCrashOnPreviousExecution();

            if (m_previousExecutionExpectedExit == true && didCrashOnPreviousExecution == true) {
                this.logInfo("skip previous crash notification after expected process exit");
            } else if (didCrashOnPreviousExecution == true) {
                MengineUtils.performOnMainThreadDelayed(() -> {
                    MengineUI.showToast(activity, "Last launch ended in a crash");
                }, 10000L);
            }
        }

        boolean isCrashlyticsForceCrash = this.hasOption("firebase.crashlytics.force_crash");

        if (isCrashlyticsForceCrash == true) {
            long firebaseCrashlyticsForceCrashDelay = this.getOptionValueLong("firebase.crashlytics.force_crash.delay", 5000);

            MengineUtils.performOnMainThreadDelayed(() -> {
                this.testCrash();
            }, firebaseCrashlyticsForceCrashDelay);
        }
    }

    @Override
    public void onResume(@NonNull MengineActivity activity) {
        if (BuildConfig.MENGINE_APP_PLUGIN_FIREBASE_CRASHLYTICS_ANRMONITOR == true) {
            MengineFirebaseCrashlyticsANRMonitor.start();
        }
    }

    @Override
    public void onPause(@NonNull MengineActivity activity) {
        if (BuildConfig.MENGINE_APP_PLUGIN_FIREBASE_CRASHLYTICS_ANRMONITOR == true) {
            MengineFirebaseCrashlyticsANRMonitor.stop();
        }
    }

    @Override
    public void onMengineCaughtException(@NonNull MengineApplication application, Throwable throwable) {
        throwable.printStackTrace(System.err);

        this.recordException(throwable);
    }

    @Override
    public void onAppState(@NonNull MengineApplication application, @NonNull Map<String, Object> states, @NonNull String name, Object value) {
        String statesValue = MengineUtils.jsonStringFromMap(states);

        if (statesValue == null) {
            return;
        }

        FirebaseCrashlytics.getInstance().setCustomKey("states", statesValue);
    }

    @Override
    public void onMengineChangeUserId(@NonNull MengineApplication application, String oldUserId, String newUserId) {
        if (m_playerIdentificationAllowed == false) {
            return;
        }

        FirebaseCrashlytics.getInstance().setUserId(newUserId);
    }

    @Override
    public void onMengineRemoveUserData(@NonNull MengineApplication application) {
        FirebaseCrashlytics.getInstance().setUserId("");
    }

    public void recordException(Throwable throwable) {
        this.logInfo("recordException throwable: %s"
            , throwable.getMessage()
        );

        FirebaseCrashlytics.getInstance().recordException(throwable);
    }

    public void setCustomKey(@NonNull @Size(min = 1L, max = 1024L) String key, Object value) {
        if (value == null) {
            FirebaseCrashlytics.getInstance().setCustomKey(key, "null");
        } else if (value instanceof Boolean booleanValue) {
            FirebaseCrashlytics.getInstance().setCustomKey(key, booleanValue);
        } else if (value instanceof Integer integerValue) {
            FirebaseCrashlytics.getInstance().setCustomKey(key, integerValue);
        } else if (value instanceof Long longValue) {
            FirebaseCrashlytics.getInstance().setCustomKey(key, longValue);
        } else if (value instanceof Float floatValue) {
            FirebaseCrashlytics.getInstance().setCustomKey(key, floatValue);
        } else if (value instanceof Double doubleValue) {
            FirebaseCrashlytics.getInstance().setCustomKey(key, doubleValue);
        } else if (value instanceof String stringValue) {
            if (stringValue.length() > 1024) {
                String stringValue1024 = stringValue.substring(0, 1024);

                FirebaseCrashlytics.getInstance().setCustomKey(key, stringValue1024);
            } else {
                FirebaseCrashlytics.getInstance().setCustomKey(key, stringValue);
            }
        } else {
            this.logError("[ERROR] unsupported custom key: %s value: %s class: %s"
                , key
                , value
                , value.getClass()
            );
        }
    }

    public void testCrash() {
        this.logMessage("testCrash");

        this.setCustomKey("test.crash", true);

        MengineNative.AndroidMain_crash("Android test crash");
    }

    @Override
    public void onMengineLog(@NonNull MengineApplication application, @NonNull MengineParamLoggerMessage message) {
        if (BuildConfig.DEBUG == true) {
            return;
        }

        switch (message.MESSAGE_LEVEL) {
            case MengineLog.LM_MESSAGE_RELEASE: {
                FirebaseCrashlytics.getInstance().log("[" + message.MESSAGE_CATEGORY + "] R " + message.MESSAGE_DATA);
            }break;
            case MengineLog.LM_ERROR: {
                String text = "[" + message.MESSAGE_CATEGORY + "] E " + message.MESSAGE_DATA;

                if (MengineLog.isFilter(message.MESSAGE_FILTER, MengineLog.LFILTER_EXCEPTION) == true) {
                    FirebaseCrashlytics.getInstance().recordException(new MengineFatalErrorException(text));
                } else {
                    FirebaseCrashlytics.getInstance().log(text);
                }
            }break;
            case MengineLog.LM_FATAL: {
                FirebaseCrashlytics.getInstance().recordException(new MengineFatalErrorException(message.MESSAGE_DATA));
            }break;
        }
    }

    @Override
    public void onMengineException(@NonNull MengineApplication application, @NonNull MengineParamLoggerException exception) {
        CustomKeysAndValues.Builder builder = new CustomKeysAndValues.Builder();
        builder.putString("category", exception.EXCEPTION_CATEGORY.toString());

        for (Map.Entry<String, Object> entry : exception.EXCEPTION_ATTRIBUTES.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();

            if (value == null) {
                builder.putString(key, "null");
            } else if (value instanceof Boolean booleanValue) {
                builder.putBoolean(key, booleanValue);
            } else if (value instanceof Integer integerValue) {
                builder.putInt(key, integerValue);
            } else if (value instanceof Long longValue) {
                builder.putLong(key, longValue);
            } else if (value instanceof Float floatValue) {
                builder.putFloat(key, floatValue);
            } else if (value instanceof Double doubleValue) {
                builder.putDouble(key, doubleValue);
            } else if (value instanceof String stringValue) {
                builder.putString(key, stringValue);
            } else if (value instanceof List<?> listValue) {
                JSONArray json = MengineUtils.jsonArrayFromArrayList(listValue);
                String jsonString = MengineUtils.jsonStringFromJSONArray(json);

                if (jsonString == null) {
                    continue;
                }

                builder.putString(key, jsonString);
            } else {
                this.logError("[ERROR] unsupported custom key: %s value: %s class: %s"
                    , key
                    , value
                    , value.getClass()
                );
            }
        }

        CustomKeysAndValues values = builder.build();

        FirebaseCrashlytics.getInstance().recordException(exception.EXCEPTION_THROWABLE, values);
    }
}
