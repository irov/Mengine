package org.Mengine.Plugin.GoogleInAppReviews;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.play.core.review.ReviewInfo;
import com.google.android.play.core.review.ReviewManager;
import com.google.android.play.core.review.ReviewManagerFactory;

import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineFragmentRemoteConfig;
import org.Mengine.Base.MengineListenerActivity;
import org.Mengine.Base.MengineNetwork;
import org.Mengine.Base.MenginePreferences;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineUtils;
import org.json.JSONObject;

import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

public class MengineGoogleInAppReviewsPlugin extends MengineService implements MengineListenerActivity {
    public static final String SERVICE_NAME = "GInAppReviews";
    public static final boolean SERVICE_EMBEDDING = true;

    private static final String LAST_REQUEST = "in_app_review.last_request";
    private static final long DEFAULT_COOLDOWN_SECONDS = 10368000L;

    private ReviewManager m_manager;
    private boolean m_reviewInProgress;

    @Override
    public void onCreate(@NonNull MengineActivity _activity, Bundle _savedInstanceState) throws MengineServiceInvalidInitializeException {
        m_manager = ReviewManagerFactory.create(_activity);
        this.activateSemaphore("GoogleInAppReviewsReady");
    }

    @Override
    public void onDestroy(@NonNull MengineActivity _activity) {
        m_manager = null;
        m_reviewInProgress = false;
    }

    public void launchTheInAppReview(boolean _eligibility) {
        MengineUtils.performOnMainThread(() -> {
            if (_eligibility == false) {
                this.requestReviewFlow(null, this::notifyReviewSuccess);

                return;
            }

            if (this.isEligibleForReview() == false) {
                return;
            }

            this.requestReviewFlow(this::isEligibleForReview, this::saveReviewTimestamp);
        });
    }

    private static long getReviewThreshold(@NonNull JSONObject _config, @NonNull String _key, long _defaultValue) {
        Object value = _config.opt(_key);

        if (value == null) {
            return _defaultValue;
        }

        if (value instanceof Integer integerValue) {
            return integerValue;
        }

        if (value instanceof Long longValue) {
            return longValue;
        }

        return -1L;
    }

    private boolean isEligibleForReview() {
        MengineActivity activity = this.getMengineActivity();

        if (MengineUtils.isActivityAvailable(activity) == false) {
            return false;
        }

        if (activity.hasWindowFocus() == false) {
            return false;
        }

        JSONObject config = MengineFragmentRemoteConfig.INSTANCE.getRemoteConfig("in_app_review");

        if (config == null) {
            return false;
        }

        Object enable = config.opt("enable");

        if (Boolean.TRUE.equals(enable) == false) {
            return false;
        }

        long minSession = MengineGoogleInAppReviewsPlugin.getReviewThreshold(config, "offset_session", -1L);

        if (minSession < 1) {
            return false;
        }

        long minSeconds = MengineGoogleInAppReviewsPlugin.getReviewThreshold(config, "offset_time", -1L);

        if (minSeconds < 0) {
            return false;
        }

        long cooldownSeconds = MengineGoogleInAppReviewsPlugin.getReviewThreshold(config, "cooldown", MengineGoogleInAppReviewsPlugin.DEFAULT_COOLDOWN_SECONDS);

        if (cooldownSeconds < 1) {
            return false;
        }

        MengineApplication application = this.getMengineApplication();

        long launchCount = application.getSessionIndex() + 1;

        if (launchCount < minSession) {
            return false;
        }

        long playTime = application.getPlayTime();

        long playedSeconds = TimeUnit.MILLISECONDS.toSeconds(playTime);

        if (playedSeconds < minSeconds) {
            return false;
        }

        long lastRequest = MenginePreferences.getPreferenceLong(MengineGoogleInAppReviewsPlugin.LAST_REQUEST, 0L);

        if (lastRequest > 0L) {
            long elapsedMillis = MengineUtils.getDurationTimestamp(lastRequest);

            long elapsedSeconds = TimeUnit.MILLISECONDS.toSeconds(elapsedMillis);

            if (elapsedSeconds < cooldownSeconds) {
                return false;
            }
        }

        return true;
    }

    private void requestReviewFlow(@Nullable BooleanSupplier _canLaunch, @NonNull Runnable _onSuccess) {
        if (m_reviewInProgress == true) {
            return;
        }

        if (MengineNetwork.isNetworkAvailable() == false) {
            this.logInfo("in-app review unavailable while offline");

            this.nativeCall("onGoogleInAppReviewsRequestReviewError", new IllegalStateException("network is not available"));

            return;
        }

        MengineActivity activity = this.getMengineActivity();

        if (MengineUtils.isActivityAvailable(activity) == false) {
            this.nativeCall("onGoogleInAppReviewsRequestReviewError", new IllegalStateException("review activity is not available"));

            return;
        }

        ReviewManager manager = m_manager;

        if (manager == null) {
            this.nativeCall("onGoogleInAppReviewsRequestReviewError", new IllegalStateException("review manager is not available"));

            return;
        }

        m_reviewInProgress = true;

        manager.requestReviewFlow().addOnCompleteListener(_task -> {
            if (m_manager != manager) {
                return;
            }

            if (_task.isSuccessful() == false) {
                m_reviewInProgress = false;
                Exception exception = _task.getException();

                this.logWarning("requestReviewFlow failed: %s"
                    , exception
                );

                this.nativeCall("onGoogleInAppReviewsRequestReviewError", exception);

                return;
            }

            MengineActivity currentActivity = this.getMengineActivity();

            if (MengineUtils.isCurrentActivity(activity, currentActivity) == false) {
                m_reviewInProgress = false;

                return;
            }

            if (_canLaunch != null) {
                if (_canLaunch.getAsBoolean() == false) {
                    m_reviewInProgress = false;

                    return;
                }
            }

            ReviewInfo reviewInfo = _task.getResult();

            this.launchReviewFlow(activity, manager, reviewInfo, _onSuccess);
        });
    }

    private void launchReviewFlow(@NonNull MengineActivity _activity, @NonNull ReviewManager _manager, @NonNull ReviewInfo _reviewInfo, @NonNull Runnable _onSuccess) {
        this.logInfo("launchTheInAppReview");

        this.buildEvent("mng_inapp_review")
            .log();

        _manager.launchReviewFlow(_activity, _reviewInfo).addOnCompleteListener(_task -> {
            if (m_manager != _manager) {
                return;
            }

            m_reviewInProgress = false;

            if (_task.isSuccessful() == false) {
                Exception exception = _task.getException();

                if (exception != null) {
                    this.logWarning("launchReviewFlow error message: %s trace: %s"
                        , exception.getMessage()
                        , exception
                    );
                } else {
                    this.logWarning("launchReviewFlow unknown error");
                }

                this.buildEvent("mng_inapp_review_error")
                    .addParameterException("exception", exception)
                    .log();

                this.nativeCall("onGoogleInAppReviewsLaunchingTheReviewError", exception);

                return;
            }

            this.logInfo("launching the review success");

            this.buildEvent("mng_inapp_review_success")
                .log();

            _onSuccess.run();
        });
    }

    private void notifyReviewSuccess() {
        this.nativeCall("onGoogleInAppReviewsLaunchingTheReviewSuccess");
    }

    private void saveReviewTimestamp() {
        // Play reports completion even when the dialog was suppressed or dismissed.
        long now = MengineUtils.getTimestamp();

        MenginePreferences.setPreferenceLong(MengineGoogleInAppReviewsPlugin.LAST_REQUEST, now);
    }
}
