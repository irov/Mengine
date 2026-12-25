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

    private void startSentry_(@NonNull MengineApplication application) {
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

        Context context = application.getApplicationContext();

        SentryAndroid.init(context, options -> {
            options.setDsn(MengineSentryPlugin_DSN);

            if (application.isBuildPublish() == true) {
                options.setEnvironment("prod");
            } else {
                options.setEnvironment("debug");
            }

            String versionName = application.getVersionName();
            options.setRelease(versionName);

            String applicationId = application.getApplicationId();
            options.setTag("app", applicationId);

            options.setAttachStacktrace(false);
            options.setAttachThreads(false);
            options.getDataCollection().setUserInfo(false);
            options.setEnableAutoSessionTracking(false);

            options.setEnableUncaughtExceptionHandler(MengineSentryPlugin_EnableUncaughtExceptionHandler);
        });
    }

    private void setupSentryScope_(@NonNull MengineApplication application) {
        Sentry.configureScope(scope -> {
            boolean isMasterRelease = application.isMasterRelease();
            boolean isBuildPublish = application.isBuildPublish();
            String engineGITSHA1 = application.getEngineGITSHA1();
            String buildDate = application.getBuildDate();
            String buildUsername = application.getBuildUsername();

            scope.setExtra("Master", String.valueOf(isMasterRelease));
            scope.setExtra("Publish", String.valueOf(isBuildPublish));
            scope.setExtra("Engine Commit", engineGITSHA1);
            scope.setExtra("Build Date", buildDate);
            scope.setExtra("Build Username", buildUsername);
        });
    }

    @Override
    public void onAppPrepare(@NonNull MengineApplication application) throws MengineServiceInvalidInitializeException {
        MengineParamTransparencyConsent consent = application.getTransparencyConsent();

        this.startSentry_(application);
        this.setupSentryScope_(application);
        this.onMengineTransparencyConsent(application, consent);
        ProcessLifecycleOwner.get().getLifecycle().addObserver(this);
    }

    private void cancelSessionEnd_() {
        if (m_sessionEndHandler == null) {
            return;
        }

        m_sessionEndHandler.removeCallbacksAndMessages(null);
        m_sessionEndHandler = null;
    }

    private void endSession_() {
        if (m_sessionActive == false) {
            return;
        }

        this.cancelSessionEnd_();
        m_sessionActive = false;
        Sentry.endSession();
    }

    private void resumeSession_() {
        if (m_sessionEndHandler != null) {
            // Handler delays pause during deep sleep.
            if (MengineUtils.getBootTimestamp() < m_sessionEndTimestamp) {
                this.cancelSessionEnd_();

                return;
            }

            this.endSession_();
        }

        if (m_sessionActive == true) {
            return;
        }

        m_sessionActive = true;
        Sentry.startSession();
    }

    @Override
    public void onStart(@NonNull LifecycleOwner owner) {
        if (Sentry.isEnabled() == false) {
            return;
        }

        MengineApplication application = this.getMengineApplication();
        MengineParamTransparencyConsent consent = application.getTransparencyConsent();
        if (consent.getConsentDiagnostics() == false) {
            this.endSession_();

            return;
        }

        this.resumeSession_();
    }

    @Override
    public void onStop(@NonNull LifecycleOwner owner) {
        if (m_sessionActive == false) {
            return;
        }

        if (m_sessionEndHandler != null) {
            return;
        }

        m_sessionEndTimestamp = MengineUtils.getBootTimestamp() + SESSION_TIMEOUT_MS;
        m_sessionEndHandler = MengineUtils.performOnMainThreadDelayed(this::endSession_, SESSION_TIMEOUT_MS);

        if (m_sessionEndHandler == null) {
            this.endSession_();
        }
    }

    @Override
    public void onAppTerminate(@NonNull MengineApplication application) {
        ProcessLifecycleOwner.get().getLifecycle().removeObserver(this);
        this.endSession_();

        if (Sentry.isEnabled() == false) {
            return;
        }

        Sentry.close();
    }

    @Override
    public void onMengineChangeUserId(@NonNull MengineApplication application, String oldUserId, String newUserId) {
        if (Sentry.isEnabled() == false) {
            return;
        }

        MengineParamTransparencyConsent consent = application.getTransparencyConsent();
        if (consent.getConsentDiagnostics() == false) {
            return;
        }

        this.setUser_(newUserId);
    }

    private void setUser_(String userId) {
        User user = new User();
        user.setId(userId);

        Sentry.setUser(user);
    }

    @Override
    public void onMengineTransparencyConsent(@NonNull MengineApplication application, @NonNull MengineParamTransparencyConsent consent) {
        if (Sentry.isEnabled() == false) {
            return;
        }

        if (consent.getConsentDiagnostics() == false) {
            this.endSession_();
            Sentry.setUser(null);
            Sentry.removeExtra("states");

            return;
        }

        String userId = application.getUserId();
        this.setUser_(userId);

        Map<String, Object> states = application.getStates();
        this.setStates_(application, states);

        Lifecycle.State state = ProcessLifecycleOwner.get().getLifecycle().getCurrentState();
        if (state.isAtLeast(Lifecycle.State.STARTED) == true) {
            this.resumeSession_();
        }
    }

    @Override
    public void onMengineRemoveUserData(@NonNull MengineApplication application) {
        this.endSession_();
        Sentry.setUser(null);
        Sentry.removeExtra("states");
    }

    @Override
    public void onMengineCaughtException(@NonNull MengineApplication application, Throwable throwable) {
        this.recordException(throwable);
    }

    @Override
    public void onMengineAbort(@NonNull MengineApplication application, @NonNull String message) {
        if (Sentry.isEnabled() == false) {
            return;
        }

        this.recordIssue("abort", message, SentryLevel.FATAL);

        Sentry.flush(ABORT_FLUSH_TIMEOUT);
    }

    @Override
    public void onAppState(@NonNull MengineApplication application, @NonNull Map<String, Object> states, String name, Object value) {
        this.setStates_(application, states);
    }

    private void setStates_(@NonNull MengineApplication application, @NonNull Map<String, Object> states) {
        if (Sentry.isEnabled() == false) {
            return;
        }

        MengineParamTransparencyConsent consent = application.getTransparencyConsent();
        if (consent.getConsentDiagnostics() == false) {
            return;
        }

        String statesValue = MengineUtils.jsonStringFromMap(states);

        if (statesValue == null) {
            return;
        }

        Sentry.setExtra("states", statesValue);
    }

    static private SentryLogLevel getSentryLogLevel(@NonNull MengineParamLoggerMessage message) {
        switch (message.MESSAGE_LEVEL) {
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

    static private boolean isIssueMessage(@NonNull MengineParamLoggerMessage message) {
        if (message.MESSAGE_LEVEL == MengineLog.LM_FATAL) {
            return true;
        }

        if (message.MESSAGE_LEVEL != MengineLog.LM_ERROR) {
            return false;
        }

        if (MengineLog.isFilter(message.MESSAGE_FILTER, MengineLog.LFILTER_EXCEPTION) == false) {
            return false;
        }

        return true;
    }

    @Override
    public void onMengineLog(@NonNull MengineApplication application, @NonNull MengineParamLoggerMessage message) {
        if (MengineLog.isFilter(message.MESSAGE_FILTER, MengineLog.LFILTER_PROTECTED) == true) {
            return;
        }

        if (BuildConfig.DEBUG == false) {
            if (message.MESSAGE_LEVEL != MengineLog.LM_WARNING && message.MESSAGE_LEVEL != MengineLog.LM_ERROR && message.MESSAGE_LEVEL != MengineLog.LM_FATAL) {
                return;
            }
        }

        if (Sentry.isEnabled() == false) {
            return;
        }

        SentryLogLevel level = MengineSentryPlugin.getSentryLogLevel(message);

        SentryAttributes attributes = SentryAttributes.of();
        attributes.add(SentryAttribute.stringAttribute("log.category", message.MESSAGE_CATEGORY.toString()));
        attributes.add(SentryAttribute.stringAttribute("log.thread", message.MESSAGE_THREAD));

        if (message.MESSAGE_FILE != null) {
            attributes.add(SentryAttribute.stringAttribute("log.file", message.MESSAGE_FILE));
            attributes.add(SentryAttribute.integerAttribute("log.line", message.MESSAGE_LINE));
        }

        if (message.MESSAGE_FUNCTION != null) {
            attributes.add(SentryAttribute.stringAttribute("log.function", message.MESSAGE_FUNCTION));
        }

        Sentry.logger().log(level, SentryLogParameters.create(attributes), message.MESSAGE_DATA);

        if (MengineSentryPlugin.isIssueMessage(message) == true) {
            String category = message.MESSAGE_CATEGORY.toString();
            SentryLevel issueLevel = message.MESSAGE_LEVEL == MengineLog.LM_FATAL ? SentryLevel.FATAL : SentryLevel.ERROR;

            this.recordIssue(category, message.MESSAGE_DATA, issueLevel);
        }
    }

    @Override
    public void onMengineException(@NonNull MengineApplication application, @NonNull MengineParamLoggerException exception) {
        this.recordException(exception.EXCEPTION_THROWABLE);
    }

    public void setCustomKey(String key, Object value) {
        if (Sentry.isEnabled() == false) {
            return;
        }

        if (value == null) {
            Sentry.setExtra(key, "null");
        } else {
            Sentry.setExtra(key, String.valueOf(value));
        }
    }

    public void recordException(Throwable throwable) {
        if (Sentry.isEnabled() == false) {
            return;
        }

        this.logInfo("recordException throwable: %s"
            , throwable.getMessage()
        );

        Sentry.captureException(throwable);
    }

    private void recordIssue(@NonNull String type, @NonNull String value, @NonNull SentryLevel level) {
        SentryException exception = new SentryException();
        exception.setType(type);
        exception.setValue(value);

        List<SentryException> exceptions = Collections.singletonList(exception);

        SentryEvent event = new SentryEvent();
        event.setExceptions(exceptions);
        event.setLevel(level);

        Sentry.captureEvent(event);
    }

    public void testCrash() {
        this.logMessage("testCrash");

        this.setCustomKey("test.crash", true);

        throw new RuntimeException("Sentry Test Crash");
    }
}
