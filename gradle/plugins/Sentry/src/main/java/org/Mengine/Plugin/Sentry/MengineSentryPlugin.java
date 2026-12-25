package org.Mengine.Plugin.Sentry;

import android.content.Context;
import android.os.Handler;

import androidx.annotation.BoolRes;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ProcessLifecycleOwner;

import org.Mengine.Base.MengineAnalytics;
import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineListenerApplication;
import org.Mengine.Base.MengineListenerEngine;
import org.Mengine.Base.MengineListenerLogger;
import org.Mengine.Base.MengineListenerTransparencyConsent;
import org.Mengine.Base.MengineListenerUser;
import org.Mengine.Base.MengineLog;
import org.Mengine.Base.MengineParamLoggerException;
import org.Mengine.Base.MengineParamLoggerMessage;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineParamTransparencyConsent;
import org.Mengine.Base.MengineUtils;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import io.sentry.JsonSerializable;
import io.sentry.Sentry;
import io.sentry.SentryAttribute;
import io.sentry.SentryAttributes;
import io.sentry.SentryEvent;
import io.sentry.SentryLevel;
import io.sentry.SentryLogLevel;
import io.sentry.android.core.SentryAndroid;
import io.sentry.logger.SentryLogParameters;
import io.sentry.protocol.SentryException;
import io.sentry.protocol.User;

public class MengineSentryPlugin extends MengineService implements DefaultLifecycleObserver, MengineListenerApplication, MengineListenerEngine, MengineListenerTransparencyConsent, MengineListenerLogger, MengineListenerUser {
    public static final String SERVICE_NAME = "Sentry";
    public static final boolean SERVICE_EMBEDDING = true;

    public static final @StringRes int METADATA_DSN = R.string.mengine_sentry_dsn;
    public static final @BoolRes int METADATA_ENABLE_UNCAUGHT_EXCEPTION_HANDLER = R.bool.mengine_sentry_enable_uncaught_exception_handler;

    public static final long ABORT_FLUSH_TIMEOUT = 2000;
    private static final long SESSION_TIMEOUT_MS = 30_000L;

    private boolean m_sessionActive;
    private Handler m_sessionEndHandler;
    private long m_sessionEndTimestamp;

    private void startSentry(@NonNull MengineApplication _application) {
        String MengineSentryPlugin_DSN = this.getResourceString(METADATA_DSN);

        this.logInfo("%s: %s"
            , this.getResourceName(METADATA_DSN)
            , MengineUtils.getRedactedValue(MengineSentryPlugin_DSN)
        );

        boolean MengineSentryPlugin_EnableUncaughtExceptionHandler = this.getResourceBoolean(METADATA_ENABLE_UNCAUGHT_EXCEPTION_HANDLER);

        this.logInfo("%s: %b"
            , this.getResourceName(METADATA_ENABLE_UNCAUGHT_EXCEPTION_HANDLER)
            , MengineSentryPlugin_EnableUncaughtExceptionHandler
        );

        Context context = _application.getApplicationContext();

        SentryAndroid.init(context, _options -> {
            _options.setDsn(MengineSentryPlugin_DSN);

            if (_application.isBuildPublish() == true) {
                _options.setEnvironment("prod");
            } else {
                _options.setEnvironment("debug");
            }

            String versionName = _application.getVersionName();
            _options.setRelease(versionName);

            String applicationId = _application.getApplicationId();
            _options.setTag("app", applicationId);

            _options.setAttachStacktrace(false);
            _options.setAttachThreads(false);
            _options.getDataCollection().setUserInfo(false);
            _options.setEnableAutoSessionTracking(false);

            _options.setEnableUncaughtExceptionHandler(MengineSentryPlugin_EnableUncaughtExceptionHandler);
        });
    }

    private void setupSentryScope(@NonNull MengineApplication _application) {
        Sentry.configureScope(_scope -> {
            boolean isMasterRelease = _application.isMasterRelease();
            boolean isBuildPublish = _application.isBuildPublish();
            String engineGITSHA1 = _application.getEngineGITSHA1();
            String buildDate = _application.getBuildDate();
            String buildUsername = _application.getBuildUsername();

            _scope.setExtra("Master", String.valueOf(isMasterRelease));
            _scope.setExtra("Publish", String.valueOf(isBuildPublish));
            _scope.setExtra("Engine Commit", engineGITSHA1);
            _scope.setExtra("Build Date", buildDate);
            _scope.setExtra("Build Username", buildUsername);
        });
    }

    @Override
    public void onAppPrepare(@NonNull MengineApplication _application) throws MengineServiceInvalidInitializeException {
        MengineParamTransparencyConsent consent = _application.getTransparencyConsent();

        this.startSentry(_application);
        this.setupSentryScope(_application);
        this.onMengineTransparencyConsent(_application, consent);
        ProcessLifecycleOwner.get().getLifecycle().addObserver(this);
    }

    private void cancelSessionEnd() {
        if (m_sessionEndHandler == null) {
            return;
        }

        m_sessionEndHandler.removeCallbacksAndMessages(null);
        m_sessionEndHandler = null;
    }

    private void endSession() {
        if (m_sessionActive == false) {
            return;
        }

        this.cancelSessionEnd();
        m_sessionActive = false;
        Sentry.endSession();
    }

    private void resumeSession() {
        if (m_sessionEndHandler != null) {
            // Handler delays pause during deep sleep.
            if (MengineUtils.getBootTimestamp() < m_sessionEndTimestamp) {
                this.cancelSessionEnd();

                return;
            }

            this.endSession();
        }

        if (m_sessionActive == true) {
            return;
        }

        m_sessionActive = true;
        Sentry.startSession();
    }

    @Override
    public void onStart(@NonNull LifecycleOwner _owner) {
        if (Sentry.isEnabled() == false) {
            return;
        }

        MengineApplication application = this.getMengineApplication();
        MengineParamTransparencyConsent consent = application.getTransparencyConsent();
        if (consent.getConsentDiagnostics() == false) {
            this.endSession();

            return;
        }

        this.resumeSession();
    }

    @Override
    public void onStop(@NonNull LifecycleOwner _owner) {
        if (m_sessionActive == false) {
            return;
        }

        if (m_sessionEndHandler != null) {
            return;
        }

        m_sessionEndTimestamp = MengineUtils.getBootTimestamp() + SESSION_TIMEOUT_MS;
        m_sessionEndHandler = MengineUtils.performOnMainThreadDelayed(this::endSession, SESSION_TIMEOUT_MS);

        if (m_sessionEndHandler == null) {
            this.endSession();
        }
    }

    @Override
    public void onAppTerminate(@NonNull MengineApplication _application) {
        ProcessLifecycleOwner.get().getLifecycle().removeObserver(this);
        this.endSession();

        if (Sentry.isEnabled() == false) {
            return;
        }

        Sentry.close();
    }

    @Override
    public void onMengineChangeUserId(@NonNull MengineApplication _application, String _oldUserId, String _newUserId) {
        if (Sentry.isEnabled() == false) {
            return;
        }

        MengineParamTransparencyConsent consent = _application.getTransparencyConsent();
        if (consent.getConsentDiagnostics() == false) {
            return;
        }

        this.setUser(_newUserId);
    }

    private void setUser(String _userId) {
        User user = new User();
        user.setId(_userId);

        Sentry.setUser(user);
    }

    @Override
    public void onMengineTransparencyConsent(@NonNull MengineApplication _application, @NonNull MengineParamTransparencyConsent _consent) {
        if (Sentry.isEnabled() == false) {
            return;
        }

        if (_consent.getConsentDiagnostics() == false) {
            this.endSession();
            Sentry.setUser(null);
            Sentry.removeExtra("states");

            return;
        }

        String userId = _application.getUserId();
        this.setUser(userId);

        Map<String, Object> states = _application.getStates();
        this.setStates(_application, states);

        Lifecycle.State state = ProcessLifecycleOwner.get().getLifecycle().getCurrentState();
        if (state.isAtLeast(Lifecycle.State.STARTED) == true) {
            this.resumeSession();
        }
    }

    @Override
    public void onMengineRemoveUserData(@NonNull MengineApplication _application) {
        this.endSession();
        Sentry.setUser(null);
        Sentry.removeExtra("states");
    }

    @Override
    public void onMengineCaughtException(@NonNull MengineApplication _application, Throwable _throwable) {
        this.recordException(_throwable);
    }

    @Override
    public void onMengineAbort(@NonNull MengineApplication _application, @NonNull String _message) {
        if (Sentry.isEnabled() == false) {
            return;
        }

        this.recordIssue("abort", _message, SentryLevel.FATAL);

        Sentry.flush(ABORT_FLUSH_TIMEOUT);
    }

    @Override
    public void onAppState(@NonNull MengineApplication _application, @NonNull Map<String, Object> _states, String _name, Object _value) {
        this.setStates(_application, _states);
    }

    private void setStates(@NonNull MengineApplication _application, @NonNull Map<String, Object> _states) {
        if (Sentry.isEnabled() == false) {
            return;
        }

        MengineParamTransparencyConsent consent = _application.getTransparencyConsent();
        if (consent.getConsentDiagnostics() == false) {
            return;
        }

        String statesValue = MengineUtils.jsonStringFromMap(_states);

        if (statesValue == null) {
            return;
        }

        Sentry.setExtra("states", statesValue);
    }

    static private SentryLogLevel getSentryLogLevel(@NonNull MengineParamLoggerMessage _message) {
        switch (_message.MESSAGE_LEVEL) {
            case MengineLog.LM_DEBUG:
                return SentryLogLevel.DEBUG;
            case MengineLog.LM_INFO:
                return SentryLogLevel.INFO;
            case MengineLog.LM_MESSAGE:
            case MengineLog.LM_MESSAGE_RELEASE:
                return SentryLogLevel.INFO;
            case MengineLog.LM_WARNING:
                return SentryLogLevel.WARN;
            case MengineLog.LM_ERROR:
                return SentryLogLevel.ERROR;
            case MengineLog.LM_FATAL:
                return SentryLogLevel.FATAL;
        }

        return SentryLogLevel.TRACE;
    }

    static private boolean isIssueMessage(@NonNull MengineParamLoggerMessage _message) {
        if (_message.MESSAGE_LEVEL == MengineLog.LM_FATAL) {
            return true;
        }

        if (_message.MESSAGE_LEVEL != MengineLog.LM_ERROR) {
            return false;
        }

        if (MengineLog.isFilter(_message.MESSAGE_FILTER, MengineLog.LFILTER_EXCEPTION) == false) {
            return false;
        }

        return true;
    }

    @Override
    public void onMengineLog(@NonNull MengineApplication _application, @NonNull MengineParamLoggerMessage _message) {
        if (MengineLog.isFilter(_message.MESSAGE_FILTER, MengineLog.LFILTER_PROTECTED) == true) {
            return;
        }

        if (BuildConfig.DEBUG == false) {
            if (_message.MESSAGE_LEVEL != MengineLog.LM_WARNING && _message.MESSAGE_LEVEL != MengineLog.LM_ERROR && _message.MESSAGE_LEVEL != MengineLog.LM_FATAL) {
                return;
            }
        }

        if (Sentry.isEnabled() == false) {
            return;
        }

        SentryLogLevel level = MengineSentryPlugin.getSentryLogLevel(_message);

        SentryAttributes attributes = SentryAttributes.of();
        attributes.add(SentryAttribute.stringAttribute("log.category", _message.MESSAGE_CATEGORY.toString()));
        attributes.add(SentryAttribute.stringAttribute("log.thread", _message.MESSAGE_THREAD));

        if (_message.MESSAGE_FILE != null) {
            attributes.add(SentryAttribute.stringAttribute("log.file", _message.MESSAGE_FILE));
            attributes.add(SentryAttribute.integerAttribute("log.line", _message.MESSAGE_LINE));
        }

        if (_message.MESSAGE_FUNCTION != null) {
            attributes.add(SentryAttribute.stringAttribute("log.function", _message.MESSAGE_FUNCTION));
        }

        Sentry.logger().log(level, SentryLogParameters.create(attributes), _message.MESSAGE_DATA);

        if (MengineSentryPlugin.isIssueMessage(_message) == true) {
            String category = _message.MESSAGE_CATEGORY.toString();
            SentryLevel issueLevel = _message.MESSAGE_LEVEL == MengineLog.LM_FATAL ? SentryLevel.FATAL : SentryLevel.ERROR;

            this.recordIssue(category, _message.MESSAGE_DATA, issueLevel);
        }
    }

    @Override
    public void onMengineException(@NonNull MengineApplication _application, @NonNull MengineParamLoggerException _exception) {
        this.recordException(_exception.EXCEPTION_THROWABLE);
    }

    public void setCustomKey(String _key, Object _value) {
        if (Sentry.isEnabled() == false) {
            return;
        }

        if (_value == null) {
            Sentry.setExtra(_key, "null");
        } else {
            Sentry.setExtra(_key, String.valueOf(_value));
        }
    }

    public void recordException(Throwable _throwable) {
        if (Sentry.isEnabled() == false) {
            return;
        }

        this.logInfo("recordException throwable: %s"
            , _throwable.getMessage()
        );

        Sentry.captureException(_throwable);
    }

    private void recordIssue(@NonNull String _type, @NonNull String _value, @NonNull SentryLevel _level) {
        SentryException exception = new SentryException();
        exception.setType(_type);
        exception.setValue(_value);

        List<SentryException> exceptions = Collections.singletonList(exception);

        SentryEvent event = new SentryEvent();
        event.setExceptions(exceptions);
        event.setLevel(_level);

        Sentry.captureEvent(event);
    }

    public void testCrash() {
        this.logMessage("testCrash");

        this.setCustomKey("test.crash", true);

        throw new RuntimeException("Sentry Test Crash");
    }
}
