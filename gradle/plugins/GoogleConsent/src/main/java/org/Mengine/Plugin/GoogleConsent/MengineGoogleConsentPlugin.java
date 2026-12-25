package org.Mengine.Plugin.GoogleConsent;

import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineOperation;
import org.Mengine.Base.MenginePlatformEventQueue;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineListenerActivity;
import org.Mengine.Base.MengineListenerConnectivity;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineParamTransparencyConsent;
import org.Mengine.Base.MengineTransparencyConsentProviderInterface;
import org.Mengine.Base.MengineUtils;

import android.os.Bundle;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.ump.ConsentDebugSettings;
import com.google.android.ump.ConsentForm;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.ConsentRequestParameters;
import com.google.android.ump.FormError;
import com.google.android.ump.UserMessagingPlatform;

import java.util.function.Consumer;

public class MengineGoogleConsentPlugin extends MengineService implements MengineListenerActivity, MengineListenerConnectivity, MengineTransparencyConsentProviderInterface {
    public static final String SERVICE_NAME = "GConsent";
    public static final boolean SERVICE_EMBEDDING = true;

    private boolean m_consentRequestInProgress;
    private boolean m_consentResolved;
    private MengineOperation<FormError> m_consentForm;

    @Override
    public boolean isTransparencyConsentProvider() {
        return true;
    }

    @Override
    public void onCreate(@NonNull MengineActivity _activity, Bundle _savedInstanceState) throws MengineServiceInvalidInitializeException {
        this.cancelConsentForm();

        this.m_consentRequestInProgress = false;
        this.retryConsent(_activity);
    }

    @Override
    public void onResume(@NonNull MengineActivity _activity) {
        this.retryConsent(_activity);
    }

    @Override
    public void onMengineConnectivityChanged(@NonNull MengineApplication _application, boolean _available) {
        if (_available == false) {
            return;
        }

        MengineUtils.performOnMainThread(() -> {
            MengineActivity activity = this.getMengineActivity();

            if (activity == null) {
                return;
            }

            if (activity.getLifecycleState() != MengineActivity.ELifecycleState.ACTIVITY_RESUME) {
                return;
            }

            this.retryConsent(activity);
        });
    }

    private void retryConsent(@NonNull MengineActivity _activity) {
        if (this.m_consentResolved == true) {
            return;
        }

        if (this.m_consentRequestInProgress == true) {
            return;
        }

        if (m_consentForm != null) {
            return;
        }

        this.requestConsentInfoUpdate(_activity);
    }

    @Override
    public void onDestroy(@NonNull MengineActivity _activity) {
        if (_activity != this.getMengineActivity()) {
            return;
        }

        this.cancelConsentForm();
        this.m_consentRequestInProgress = false;
    }

    @Override
    public void onAppFinalize(@NonNull MengineApplication _application) {
        super.onAppFinalize(_application);

        this.cancelConsentForm();
    }

    private void requestConsentInfoUpdate(@NonNull MengineActivity _activity) {
        if (MengineUtils.isCurrentActivity(_activity, this.getMengineActivity()) == false) {
            return;
        }

        ConsentRequestParameters.Builder builder = new ConsentRequestParameters.Builder();

        if (BuildConfig.DEBUG == true) {
            if (BuildConfig.MENGINE_APP_PLUGIN_GOOGLE_CONSENT_TEST_DEVICE_HASHED_ID.isEmpty() == false) {
                ConsentDebugSettings debugSettings = new ConsentDebugSettings.Builder(_activity)
                    .setDebugGeography(ConsentDebugSettings
                        .DebugGeography
                        .DEBUG_GEOGRAPHY_EEA)
                    .addTestDeviceHashedId(BuildConfig.MENGINE_APP_PLUGIN_GOOGLE_CONSENT_TEST_DEVICE_HASHED_ID)
                    .build();

                builder.setConsentDebugSettings(debugSettings);
            }
        }

        builder.setTagForUnderAgeOfConsent(false);

        ConsentRequestParameters params = builder.build();

        ConsentInformation consentInformation = UserMessagingPlatform.getConsentInformation(_activity);

        MengineApplication application = this.getMengineApplication();

        this.m_consentRequestInProgress = true;

        this.logInfo("Google Consent requestConsentInfoUpdate started");

        consentInformation.requestConsentInfoUpdate(_activity, params
            , () -> {
                if (MengineUtils.isCurrentActivity(_activity, this.getMengineActivity()) == false) {
                    return;
                }

                boolean formAvailable = consentInformation.isConsentFormAvailable();
                int consentStatus = consentInformation.getConsentStatus();
                ConsentInformation.PrivacyOptionsRequirementStatus privacyOptionsRequirementStatus = consentInformation.getPrivacyOptionsRequirementStatus();

                this.logInfo("Google Consent requestConsentInfoUpdate success consentStatus: %d formAvailable: %b privacyOptionsRequirementStatus: %s"
                    , consentStatus
                    , formAvailable
                    , privacyOptionsRequirementStatus.toString()
                );

                this.loadForm(application, _activity, consentInformation);
            }
            , (_formError) -> {
                if (MengineUtils.isCurrentActivity(_activity, this.getMengineActivity()) == false) {
                    return;
                }

                this.logError("consent info update failure: %s [%d]"
                    , _formError.getMessage()
                    , _formError.getErrorCode()
                );

                this.m_consentRequestInProgress = false;
                this.notifyTransparencyConsent(application, consentInformation, _formError);
            });
    }

    private boolean notifyTransparencyConsent(@NonNull MengineApplication _application, @NonNull ConsentInformation _consentInformation, @Nullable FormError _error) {
        boolean canRequestAds = _consentInformation.canRequestAds();
        int status = _consentInformation.getConsentStatus();

        this.logInfo("Google Consent canRequestAds: %b status: %d", canRequestAds, status);

        if (canRequestAds == false) {
            _application.updateTransparencyConsent(MengineParamTransparencyConsent.EConsentState.PENDING);

            return false;
        }

        MengineParamTransparencyConsent.EConsentState state = switch (status) {
            case ConsentInformation.ConsentStatus.NOT_REQUIRED -> MengineParamTransparencyConsent.EConsentState.NOT_REQUIRED;
            case ConsentInformation.ConsentStatus.OBTAINED -> MengineParamTransparencyConsent.EConsentState.OBTAINED;
            default -> _error != null ? MengineParamTransparencyConsent.EConsentState.ADS_ONLY : MengineParamTransparencyConsent.EConsentState.PENDING;
        };

        if (_error != null) {
            _application.updateCachedTransparencyConsent(state);

            return false;
        }

        _application.updateTransparencyConsent(state);

        return state == MengineParamTransparencyConsent.EConsentState.NOT_REQUIRED || state == MengineParamTransparencyConsent.EConsentState.OBTAINED;
    }

    private boolean isCurrentConsentActivity(@NonNull MengineApplication _application, @NonNull MengineActivity _activity) {
        if (_application != this.getMengineApplication()) {
            return false;
        }

        if (_application.isQuitRequested() == true) {
            return false;
        }

        if (_activity.getLifecycleState() == MengineActivity.ELifecycleState.ACTIVITY_DESTROY) {
            return false;
        }

        MengineActivity currentActivity = this.getMengineActivity();

        if (MengineUtils.isCurrentActivity(_activity, currentActivity) == false) {
            return false;
        }

        return true;
    }

    public void loadForm(@NonNull MengineApplication _application, @NonNull MengineActivity _activity, @NonNull ConsentInformation _consentInformation) {
        ConsentForm.OnConsentFormDismissedListener onDismissed = _formError -> {
            if (this.isCurrentConsentActivity(_application, _activity) == false) {
                return;
            }

            if (_formError != null) {
                this.logError("consent form load and show failure: %s [%d]"
                    , _formError.getMessage()
                    , _formError.getErrorCode()
                );
            } else {
                this.logInfo("consent form load and show success");
            }

            this.m_consentRequestInProgress = false;
            boolean canRequestAds = this.notifyTransparencyConsent(_application, _consentInformation, _formError);

            if (_formError != null) {
                return;
            }

            this.m_consentResolved = canRequestAds;
        };

        if (_consentInformation.canRequestAds() == true) {
            onDismissed.onConsentFormDismissed(null);

            return;
        }

        _application.updateTransparencyConsent(MengineParamTransparencyConsent.EConsentState.PENDING);

        UserMessagingPlatform.loadConsentForm(_activity
            , _consentForm -> {
                this.showForm(_activity, _listener -> {
                    _consentForm.show(_activity, _listener);
                }, onDismissed);
            }
            , _formError -> {
                onDismissed.onConsentFormDismissed(_formError);
            });
    }

    @MainThread
    private void cancelConsentForm() {
        if (m_consentForm == null) {
            return;
        }

        m_consentForm.complete(new FormError(FormError.ErrorCode.INVALID_OPERATION, "consent form canceled"));
    }

    @MainThread
    private void showForm(@NonNull MengineActivity _activity, @NonNull Consumer<ConsentForm.OnConsentFormDismissedListener> _show, @NonNull ConsentForm.OnConsentFormDismissedListener _onDismissed) {
        if (MengineUtils.isCurrentActivity(_activity, this.getMengineActivity()) == false) {
            _onDismissed.onConsentFormDismissed(new FormError(FormError.ErrorCode.INVALID_OPERATION, "invalid activity"));

            return;
        }

        if (m_consentForm != null) {
            _onDismissed.onConsentFormDismissed(new FormError(FormError.ErrorCode.INVALID_OPERATION, "consent form already in progress"));

            return;
        }

        MengineApplication application = this.getMengineApplication();

        if (application == null) {
            _onDismissed.onConsentFormDismissed(new FormError(FormError.ErrorCode.INVALID_OPERATION, "consent application finalized"));

            return;
        }

        MengineOperation<FormError> operation = new MengineOperation<>("show consent form") {
            @Override
            protected void onComplete(FormError _formError) {
                if (m_consentForm == this) {
                    m_consentForm = null;

                    // The queue applies unfreeze after freeze even if the acknowledgement is pending.
                    MenginePlatformEventQueue.pushUnfreezeEvent(MenginePlatformEventQueue.FREEZE_RENDER);
                }

                if (MengineGoogleConsentPlugin.this.isCurrentConsentActivity(application, _activity) == false) {
                    return;
                }

                _onDismissed.onConsentFormDismissed(_formError);
            }
        };

        Consumer<Boolean> onRenderFreeze = _applied -> {
            if (operation.isCompleted() == true) {
                return;
            }

            if (_applied == false) {
                operation.complete(new FormError(FormError.ErrorCode.INTERNAL_ERROR, "failed to pause rendering for consent form"));

                return;
            }

            if (this.isCurrentConsentActivity(application, _activity) == false) {
                operation.complete(new FormError(FormError.ErrorCode.INVALID_OPERATION, "invalid activity"));

                return;
            }

            try {
                _show.accept(_formError -> {
                    if (operation.isCompleted() == true) {
                        return;
                    }

                    operation.complete(_formError);
                });
            } catch (final RuntimeException e) {
                if (operation.isCompleted() == true) {
                    throw e;
                }

                operation.complete(new FormError(FormError.ErrorCode.INTERNAL_ERROR, e.toString()));
            }
        };

        if (MenginePlatformEventQueue.pushFreezeEvent(MenginePlatformEventQueue.FREEZE_RENDER, onRenderFreeze) == false) {
            onRenderFreeze.accept(false);

            return;
        }

        m_consentForm = operation;
    }

    public void resetConsentInformation() {
        if (BuildConfig.DEBUG == false) {
            return;
        }

        MengineUtils.performOnMainThread(() -> {
            if (this.m_consentRequestInProgress == true) {
                return;
            }

            if (m_consentForm != null) {
                return;
            }

            MengineActivity activity = this.getMengineActivity();

            if (activity == null) {
                this.logWarning("reset consent information invalid activity");

                return;
            }

            ConsentInformation consentInformation = UserMessagingPlatform.getConsentInformation(activity);
            consentInformation.reset();
            this.m_consentResolved = false;

            MengineApplication application = this.getMengineApplication();
            application.updateTransparencyConsent(MengineParamTransparencyConsent.EConsentState.PENDING);

            if (activity.getLifecycleState() == MengineActivity.ELifecycleState.ACTIVITY_RESUME) {
                this.retryConsent(activity);
            }
        });
    }

    public void showConsentFlow() {
        MengineUtils.performOnMainThread(() -> {
            MengineActivity activity = this.getMengineActivity();

            if (MengineUtils.isActivityAvailable(activity) == false) {
                this.logError("[ERROR] showConsentFlow invalid activity");

                RuntimeException exception = new RuntimeException("invalid activity");
                this.nativeCall("onAndroidGoogleConsentFlowError", exception);

                return;
            }

            this.showForm(activity, _listener -> {
                UserMessagingPlatform.showPrivacyOptionsForm(activity, _listener);
            }, _formError -> {
                if (_formError != null) {
                    String message = _formError.getMessage();

                    this.logError("Failed to show consent dialog error: %s [%d]"
                        , message
                        , _formError.getErrorCode()
                    );

                    RuntimeException exception = new RuntimeException(message);
                    this.nativeCall("onAndroidGoogleConsentFlowError", exception);

                    return;
                }

                this.logInfo("Consent dialog was shown");

                MengineApplication application = this.getMengineApplication();
                ConsentInformation consentInformation = UserMessagingPlatform.getConsentInformation(activity);

                this.m_consentResolved = this.notifyTransparencyConsent(application, consentInformation, null);

                this.nativeCall("onAndroidGoogleConsentFlowCompleted");
            });
        });
    }

    public boolean isConsentFlowUserGeographyGDPR() {
        MengineApplication application = this.getMengineApplication();
        MengineParamTransparencyConsent tcParam = application.getTransparencyConsent();

        if (tcParam.isEEA() == false) {
            return false;
        }

        return true;
    }

    public boolean isPrivacyOptionsRequired() {
        MengineActivity activity = this.getMengineActivity();

        if (activity == null) {
            return false;
        }

        ConsentInformation consentInformation = UserMessagingPlatform.getConsentInformation(activity);
        ConsentInformation.PrivacyOptionsRequirementStatus privacyOptionsRequirementStatus = consentInformation.getPrivacyOptionsRequirementStatus();

        return privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED;
    }
}
