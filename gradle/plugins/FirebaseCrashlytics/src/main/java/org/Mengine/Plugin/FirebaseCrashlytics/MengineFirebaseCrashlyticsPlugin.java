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
    public void onAppInit(@NonNull MengineApplication _application, boolean _isMainProcess) throws MengineServiceInvalidInitializeException {
        if (_isMainProcess == true) {
            m_previousExecutionExpectedExit = _application.consumeExpectedProcessExit();
        }

        boolean is_publish = _application.isBuildPublish();
        FirebaseCrashlytics.getInstance().setCustomKey("is_publish", is_publish);
        FirebaseCrashlytics.getInstance().setCustomKey("is_debug", BuildConfig.DEBUG);

        boolean isDebuggerConnected = MengineUtils.isDebuggerConnected();

        if (is_publish == false && isDebuggerConnected == false) {
            FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(false);
        }
    }

    @Override
    public void onAppPrepare(@NonNull MengineApplication _application) throws MengineServiceInvalidInitializeException {
        MengineParamTransparencyConsent tcParam = _application.getTransparencyConsent();
        this.onMengineTransparencyConsent(_application, tcParam);

        long installTimestamp = _application.getInstallTimestamp();
        String installVersion = _application.getInstallVersion();
        long sessionIndex = _application.getSessionIndex();
        long sessionTimestamp = _application.getSessionTimestamp();
        long sessionRND = _application.getSessionRND();

        FirebaseCrashlytics.getInstance().setCustomKey("install_timestamp", installTimestamp);
        FirebaseCrashlytics.getInstance().setCustomKey("install_version", installVersion);
        FirebaseCrashlytics.getInstance().setCustomKey("session_index", sessionIndex);
        FirebaseCrashlytics.getInstance().setCustomKey("session_timestamp", sessionTimestamp);
        FirebaseCrashlytics.getInstance().setCustomKey("session_rnd", sessionRND);
    }

    // Crashes are reported in any case, but whose they are only with the consent of the player.
    @Override
    public void onMengineTransparencyConsent(@NonNull MengineApplication _application, @NonNull MengineParamTransparencyConsent _tcParam) {
        boolean ANALYTICS_STORAGE = _tcParam.getConsentAnalyticsWithTCF();

        m_playerIdentificationAllowed = ANALYTICS_STORAGE;

        boolean attributionAllowed = ANALYTICS_STORAGE && _tcParam.getConsentAttribution();
        String acquisitionNetwork = attributionAllowed ? _application.getAcquisitionNetwork() : "";
        String acquisitionCampaign = attributionAllowed ? _application.getAcquisitionCampaign() : "";

        FirebaseCrashlytics.getInstance().setCustomKey("acquisition_network", acquisitionNetwork);
        FirebaseCrashlytics.getInstance().setCustomKey("acquisition_campaign", acquisitionCampaign);

        if (ANALYTICS_STORAGE == false) {
            FirebaseCrashlytics.getInstance().setUserId("");
            FirebaseCrashlytics.getInstance().setCustomKey("install_id", "");
            FirebaseCrashlytics.getInstance().setCustomKey("install_rnd", "");

            return;
        }

        String userId = _application.getUserId();

        if (userId != null) {
            FirebaseCrashlytics.getInstance().setUserId(userId);
        }

        String installId = _application.getInstallId();
        long installRND = _application.getInstallRND();

        FirebaseCrashlytics.getInstance().setCustomKey("install_id", installId);
        FirebaseCrashlytics.getInstance().setCustomKey("install_rnd", installRND);
    }

    @Override
    public void onCreate(@NonNull MengineActivity _activity, Bundle _savedInstanceState) throws MengineServiceInvalidInitializeException {
        if (BuildConfig.DEBUG == true) {
            boolean didCrashOnPreviousExecution = FirebaseCrashlytics.getInstance().didCrashOnPreviousExecution();

            if (m_previousExecutionExpectedExit == true && didCrashOnPreviousExecution == true) {
                this.logInfo("skip previous crash notification after expected process exit");
            } else if (didCrashOnPreviousExecution == true) {
                MengineUtils.performOnMainThreadDelayed(() -> {
                    MengineUI.showToast(_activity, "Last launch ended in a crash");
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
    public void onResume(@NonNull MengineActivity _activity) {
        if (BuildConfig.MENGINE_APP_PLUGIN_FIREBASE_CRASHLYTICS_ANRMONITOR == true) {
            MengineFirebaseCrashlyticsANRMonitor.start();
        }
    }

    @Override
    public void onPause(@NonNull MengineActivity _activity) {
        if (BuildConfig.MENGINE_APP_PLUGIN_FIREBASE_CRASHLYTICS_ANRMONITOR == true) {
            MengineFirebaseCrashlyticsANRMonitor.stop();
        }
    }

    @Override
    public void onMengineCaughtException(@NonNull MengineApplication _application, Throwable _throwable) {
        _throwable.printStackTrace(System.err);

        this.recordException(_throwable);
    }

    @Override
    public void onAppState(@NonNull MengineApplication _application, @NonNull Map<String, Object> _states, @NonNull String _name, Object _value) {
        String statesValue = MengineUtils.jsonStringFromMap(_states);

        if (statesValue == null) {
            return;
        }

        FirebaseCrashlytics.getInstance().setCustomKey("states", statesValue);
    }

    @Override
    public void onMengineChangeUserId(@NonNull MengineApplication _application, String _oldUserId, String _newUserId) {
        if (m_playerIdentificationAllowed == false) {
            return;
        }

        FirebaseCrashlytics.getInstance().setUserId(_newUserId);
    }

    @Override
    public void onMengineRemoveUserData(@NonNull MengineApplication _application) {
        FirebaseCrashlytics.getInstance().setUserId("");
    }

    public void recordException(Throwable _throwable) {
        this.logInfo("recordException throwable: %s"
            , _throwable.getMessage()
        );

        FirebaseCrashlytics.getInstance().recordException(_throwable);
    }

    public void setCustomKey(@NonNull @Size(min = 1L, max = 1024L) String _key, Object _value) {
        if (_value == null) {
            FirebaseCrashlytics.getInstance().setCustomKey(_key, "null");
        } else if (_value instanceof Boolean booleanValue) {
            FirebaseCrashlytics.getInstance().setCustomKey(_key, booleanValue);
        } else if (_value instanceof Integer integerValue) {
            FirebaseCrashlytics.getInstance().setCustomKey(_key, integerValue);
        } else if (_value instanceof Long longValue) {
            FirebaseCrashlytics.getInstance().setCustomKey(_key, longValue);
        } else if (_value instanceof Float floatValue) {
            FirebaseCrashlytics.getInstance().setCustomKey(_key, floatValue);
        } else if (_value instanceof Double doubleValue) {
            FirebaseCrashlytics.getInstance().setCustomKey(_key, doubleValue);
        } else if (_value instanceof String stringValue) {
            if (stringValue.length() > 1024) {
                String stringValue1024 = stringValue.substring(0, 1024);

                FirebaseCrashlytics.getInstance().setCustomKey(_key, stringValue1024);
            } else {
                FirebaseCrashlytics.getInstance().setCustomKey(_key, stringValue);
            }
        } else {
            this.logError("[ERROR] unsupported custom key: %s value: %s class: %s"
                , _key
                , _value
                , _value.getClass()
            );
        }
    }

    public void testCrash() {
        this.logMessage("testCrash");

        this.setCustomKey("test.crash", true);

        MengineNative.AndroidMain_crash("Android test crash");
    }

    @Override
    public void onMengineLog(@NonNull MengineApplication _application, @NonNull MengineParamLoggerMessage _message) {
        if (BuildConfig.DEBUG == true) {
            return;
        }

        switch (_message.MESSAGE_LEVEL) {
            case MengineLog.LM_MESSAGE_RELEASE: {
                FirebaseCrashlytics.getInstance().log("[" + _message.MESSAGE_CATEGORY + "] R " + _message.MESSAGE_DATA);
            }break;
            case MengineLog.LM_ERROR: {
                String text = "[" + _message.MESSAGE_CATEGORY + "] E " + _message.MESSAGE_DATA;

                if (MengineLog.isFilter(_message.MESSAGE_FILTER, MengineLog.LFILTER_EXCEPTION) == true) {
                    FirebaseCrashlytics.getInstance().recordException(new MengineFatalErrorException(text));
                } else {
                    FirebaseCrashlytics.getInstance().log(text);
                }
            }break;
            case MengineLog.LM_FATAL: {
                FirebaseCrashlytics.getInstance().recordException(new MengineFatalErrorException(_message.MESSAGE_DATA));
            }break;
        }
    }

    @Override
    public void onMengineException(@NonNull MengineApplication _application, @NonNull MengineParamLoggerException _exception) {
        CustomKeysAndValues.Builder builder = new CustomKeysAndValues.Builder();
        builder.putString("category", _exception.EXCEPTION_CATEGORY.toString());

        for (Map.Entry<String, Object> entry : _exception.EXCEPTION_ATTRIBUTES.entrySet()) {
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

        FirebaseCrashlytics.getInstance().recordException(_exception.EXCEPTION_THROWABLE, values);
    }
}
