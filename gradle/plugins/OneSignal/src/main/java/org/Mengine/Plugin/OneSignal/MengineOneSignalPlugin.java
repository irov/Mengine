package org.Mengine.Plugin.OneSignal;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.onesignal.OneSignal;
import com.onesignal.debug.LogLevel;

import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineListenerActivity;
import org.Mengine.Base.MengineListenerApplication;
import org.Mengine.Base.MengineListenerTransparencyConsent;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineParamTransparencyConsent;
import org.Mengine.Base.MengineUtils;

import java.util.List;

public class MengineOneSignalPlugin extends MengineService implements MengineListenerApplication, MengineListenerActivity, MengineListenerTransparencyConsent {
    public static final String SERVICE_NAME = "OneSignal";

    public static final @StringRes int METADATA_APP_ID = R.string.mengine_onesignal_app_id;

    @Override
    public void onAppCreate(@NonNull MengineApplication _application) throws MengineServiceInvalidInitializeException {
        String MengineOneSignalPlugin_AppId = this.getResourceString(METADATA_APP_ID);

        this.logInfo("%s: %s"
            , this.getResourceName(METADATA_APP_ID)
            , MengineUtils.getRedactedValue(MengineOneSignalPlugin_AppId)
        );

        if (BuildConfig.DEBUG == true) {
            OneSignal.getDebug().setLogLevel(LogLevel.WARN);
        } else {
            OneSignal.getDebug().setLogLevel(LogLevel.ERROR);
        }

        OneSignal.setConsentRequired(true);
        OneSignal.initWithContext(_application, MengineOneSignalPlugin_AppId);

        MengineParamTransparencyConsent consent = _application.getTransparencyConsent();
        this.onMengineTransparencyConsent(_application, consent);
    }

    @Override
    public void onCreate(@NonNull MengineActivity _activity, Bundle _savedInstanceState) throws MengineServiceInvalidInitializeException {
        _activity.checkPermissionPostNotifications();
    }

    @Override
    public void onMengineTransparencyConsent(@NonNull MengineApplication _application, @NonNull MengineParamTransparencyConsent _consent) {
        boolean consentGiven = _consent.getPurposeConsentArguments(List.of(0, 3, 4));
        OneSignal.setConsentGiven(consentGiven);

        if (consentGiven == false) {
            return;
        }

        String userId = _application.getUserId();
        OneSignal.login(userId);
    }
}
