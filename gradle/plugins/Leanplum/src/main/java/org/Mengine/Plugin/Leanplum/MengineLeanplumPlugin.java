package org.Mengine.Plugin.Leanplum;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.leanplum.Leanplum;
import com.leanplum.LeanplumActivityHelper;
import com.leanplum.annotations.Parser;
import com.leanplum.internal.Log;

import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineListenerApplication;
import org.Mengine.Base.MengineListenerTransparencyConsent;
import org.Mengine.Base.MengineListenerUser;
import org.Mengine.Base.MengineParamTransparencyConsent;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineUtils;

public class MengineLeanplumPlugin extends MengineService implements MengineListenerApplication, MengineListenerUser, MengineListenerTransparencyConsent {
    public static final String SERVICE_NAME = "Leanplum";

    public static final @StringRes int METADATA_APP_ID = R.string.mengine_leanplum_app_id;
    public static final @StringRes int METADATA_DEV_KEY = R.string.mengine_leanplum_dev_key;
    public static final @StringRes int METADATA_PROD_KEY = R.string.mengine_leanplum_prod_key;
    public static final @StringRes int METADATA_ENVIRONMENT = R.string.mengine_leanplum_environment;

    private boolean m_started = false;

    @Override
    public void onAppCreate(MengineApplication application) throws MengineServiceInvalidInitializeException {
        String AppId = this.getResourceString(METADATA_APP_ID);
        String DevKey = this.getResourceString(METADATA_DEV_KEY);
        String ProdKey = this.getResourceString(METADATA_PROD_KEY);
        String Environment = this.getResourceString(METADATA_ENVIRONMENT);

        this.logInfo("%s: %s"
            , this.getResourceName(METADATA_APP_ID)
            , MengineUtils.getRedactedValue(AppId)
        );

        if (BuildConfig.DEBUG == true) {
            this.logInfo("%s: %s"
                , this.getResourceName(METADATA_DEV_KEY)
                , MengineUtils.getRedactedValue(DevKey)
            );
        } else {
            this.logInfo("%s: %s"
                , this.getResourceName(METADATA_PROD_KEY)
                , MengineUtils.getRedactedValue(ProdKey)
            );
        }

        this.logInfo("%s: %s"
            , this.getResourceName(METADATA_ENVIRONMENT)
            , Environment
        );

        Leanplum.setApplicationContext(application);
        Parser.parseVariables(application);

        LeanplumActivityHelper.enableLifecycleCallbacks(application);

        if (BuildConfig.DEBUG == true) {
            Leanplum.setLogLevel(Log.Level.DEBUG);
            Leanplum.setAppIdForDevelopmentMode(AppId, DevKey);
        } else {
            Leanplum.setAppIdForProductionMode(AppId, ProdKey);
        }

        MengineParamTransparencyConsent tcParam = application.getTransparencyConsent();

        if (tcParam.isPending() == true) {
            this.logInfo("start postponed: transparency consent pending");

            return;
        }

        this.onMengineTransparencyConsent(application, tcParam);
    }

    @Override
    public void onMengineTransparencyConsent(@NonNull MengineApplication application, @NonNull MengineParamTransparencyConsent tcParam) {
        boolean ANALYTICS_STORAGE = tcParam.getConsentAnalyticsWithTCF();

        this.logInfo("consent ANALYTICS_STORAGE: %s"
            , ANALYTICS_STORAGE
        );

        if (m_started == true) {
            // The SDK has no other switch, this one keeps it away from the server.
            Leanplum.setIsTestModeEnabled(ANALYTICS_STORAGE == false);

            return;
        }

        if (ANALYTICS_STORAGE == false) {
            return;
        }

        m_started = true;

        // The SDK ignores setUserId before the start.
        String userId = application.getUserId();
        Leanplum.start(application, userId);
    }

    @Override
    public void onMengineChangeUserId(MengineApplication application, String oldUserId, String newUserId) {
        if (m_started == false) {
            return;
        }

        Leanplum.setUserId(newUserId);
    }

    @Override
    public void onMengineRemoveUserData(MengineApplication application) {
        if (m_started == false) {
            return;
        }

        Leanplum.setUserId(null);
        Leanplum.clearUserContent();
    }
}
