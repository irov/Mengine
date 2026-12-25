package org.Mengine.Plugin.Facebook;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import androidx.annotation.NonNull;

import com.facebook.AccessToken;
import com.facebook.AccessTokenTracker;
import com.facebook.CallbackManager;
import com.facebook.FacebookCallback;
import com.facebook.FacebookException;
import com.facebook.FacebookRequestError;
import com.facebook.FacebookSdk;
import com.facebook.GraphRequest;
import com.facebook.HttpMethod;
import com.facebook.LoggingBehavior;
import com.facebook.LoginStatusCallback;
import com.facebook.Profile;
import com.facebook.ProfileTracker;
import com.facebook.appevents.AppEventsConstants;
import com.facebook.appevents.AppEventsLogger;
import com.facebook.login.LoginManager;
import com.facebook.login.LoginResult;
import com.facebook.share.Sharer;
import com.facebook.share.model.ShareHashtag;
import com.facebook.share.model.ShareLinkContent;
import com.facebook.share.widget.ShareDialog;

import org.Mengine.Base.BuildConfig;
import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineListenerActivity;
import org.Mengine.Base.MengineParamAdRevenue;
import org.Mengine.Base.MengineAnalyticsEventCategory;
import org.Mengine.Base.MengineParamAnalyticsEvent;
import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineListenerAdRevenue;
import org.Mengine.Base.MengineListenerTransparencyConsent;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineListenerAnalytics;
import org.Mengine.Base.MengineListenerApplication;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineListenerPushToken;
import org.Mengine.Base.MengineListenerRemoteMessage;
import org.Mengine.Base.MengineListenerUser;
import org.Mengine.Base.MengineParamTransparencyConsent;
import org.Mengine.Base.MengineUtils;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;
import java.util.Map;

public class MengineFacebookPlugin extends MengineService implements MengineListenerAnalytics, MengineListenerApplication, MengineListenerActivity, MengineListenerRemoteMessage, MengineListenerPushToken, MengineListenerUser, MengineListenerAdRevenue, MengineListenerTransparencyConsent {
    public static final String SERVICE_NAME = "Facebook";
    public static final boolean SERVICE_EMBEDDING = true;

    private static final int ERROR_CODE_UNKNOWN = 0;
    private static final int ERROR_CODE_LOGGED_OUT = 1;
    private static final int ERROR_CODE_EXPIRED = 2;
    private static final int ERROR_CODE_INVALID_PARAMETER = 3;

    private CallbackManager m_facebookCallbackManager;
    private AccessTokenTracker m_accessTokenTracker;
    private ProfileTracker m_profileTracker;
    private volatile AppEventsLogger m_logger;
    private boolean m_appEventsActivated = false;
    private String m_pushToken;

    private volatile boolean m_attributionAllowed;

    private void activateAppEvents(@NonNull MengineApplication _application) {
        if (m_appEventsActivated == true) {
            return;
        }

        try {
            AppEventsLogger.activateApp(_application);
            m_appEventsActivated = true;
        } catch (final Exception e) {
            this.logException(e, Map.of());
        }
    }

    private void updateTransparencyConsent(@NonNull MengineApplication _application, @NonNull MengineParamTransparencyConsent _tcParam) {
        boolean attributionAllowed = _tcParam.getConsentAttribution();

        FacebookSdk.setAdvertiserIDCollectionEnabled(attributionAllowed);
        FacebookSdk.setAutoLogAppEventsEnabled(attributionAllowed);

        boolean CCPADoNotSell = _tcParam.isCCPADoNotSell();

        if (CCPADoNotSell == true) {
            FacebookSdk.setDataProcessingOptions(new String[] { "LDU" }, 0, 0);
        } else {
            FacebookSdk.setDataProcessingOptions(new String[] {});
        }

        if (attributionAllowed == false) {
            m_attributionAllowed = false;
            AppEventsLogger.clearUserID();

            return;
        }

        String userId = _application.getUserId();
        if (userId != null) {
            AppEventsLogger.setUserID(userId);
        }

        this.activateAppEvents(_application);

        if (m_pushToken != null) {
            AppEventsLogger.setPushNotificationsRegistrationId(m_pushToken);
        }

        m_attributionAllowed = true;
    }

    private void updatePushToken(String _token) {
        m_pushToken = _token;

        if (m_attributionAllowed == false) {
            return;
        }

        AppEventsLogger.setPushNotificationsRegistrationId(_token);
    }

    @Override
    public void onAppCreate(@NonNull MengineApplication _application) throws MengineServiceInvalidInitializeException {
        this.logInfo("Facebook SDK version: %s", FacebookSdk.getSdkVersion());

        MengineParamTransparencyConsent tcParam = _application.getTransparencyConsent();

        this.updateTransparencyConsent(_application, tcParam);

        if (BuildConfig.DEBUG == true) {
            FacebookSdk.setIsDebugEnabled(true);

            //FacebookSdk.addLoggingBehavior(LoggingBehavior.APP_EVENTS);
            FacebookSdk.addLoggingBehavior(LoggingBehavior.DEVELOPER_ERRORS);
        }

        AppEventsLogger logger = AppEventsLogger.newLogger(_application);
        m_logger = logger;
    }

    @Override
    public void onAppTerminate(@NonNull MengineApplication _application) {
        if (m_logger != null) {
            if (m_attributionAllowed == true) {
                m_logger.flush();
            }

            m_logger = null;
        }

        m_attributionAllowed = false;
        m_appEventsActivated = false;
    }

    @Override
    public void onCreate(@NonNull MengineActivity _activity, Bundle _savedInstanceState) throws MengineServiceInvalidInitializeException {
        LoginManager.getInstance().retrieveLoginStatus(_activity, new LoginStatusCallback() {
            @Override
            public void onCompleted(@NonNull AccessToken _accessToken) {
                MengineFacebookPlugin.this.logInfo("retrieve login [onCompleted] application: %s user: %s token: %s"
                    , _accessToken.getApplicationId()
                    , _accessToken.getUserId()
                    , MengineUtils.getRedactedValue(_accessToken.getToken())
                );

                MengineFacebookPlugin.this.activateSemaphore("FacebookRetrieveLoginCompleted");
            }

            @Override
            public void onFailure() {
                MengineFacebookPlugin.this.logInfo("retrieve login [onFailure]");
            }

            @Override
            public void onError(@NonNull Exception _e) {
                MengineFacebookPlugin.this.logException(_e, Map.of());
            }
        });

        m_accessTokenTracker = new AccessTokenTracker() {
            @Override
            protected void onCurrentAccessTokenChanged(AccessToken _oldToken, AccessToken _newToken) {
                MengineFacebookPlugin.this.logInfo("onCurrentAccessTokenChanged old token: %s new token: %s"
                    , _oldToken != null ? MengineUtils.getRedactedValue(_oldToken.getToken()) : "[null]"
                    , _newToken != null ? MengineUtils.getRedactedValue(_newToken.getToken()) : "[null]"
                );

                String oldTokenString = _oldToken != null ? _oldToken.getToken() : "";
                String newTokenString = _newToken != null ? _newToken.getToken() : "";

                MengineFacebookPlugin.this.nativeCall("onFacebookCurrentAccessTokenChanged", oldTokenString, newTokenString);
            }
        };

        m_accessTokenTracker.startTracking();

        m_profileTracker = new ProfileTracker() {
            @Override
            protected void onCurrentProfileChanged(Profile _oldProfile, Profile _newProfile) {
                MengineFacebookPlugin.this.logInfo("onCurrentProfileChanged old profile: %s new profile: %s"
                    , _oldProfile != null ? _oldProfile.getId() : "null"
                    , _newProfile != null ? _newProfile.getId() : "null"
                );

                MengineFacebookPlugin.this.nativeCall("onFacebookCurrentProfileChanged");
            }
        };

        m_profileTracker.startTracking();

        m_facebookCallbackManager = CallbackManager.Factory.create();

        LoginManager.getInstance().registerCallback(m_facebookCallbackManager, new FacebookCallback<>() {
            @Override
            public void onSuccess(LoginResult _loginResult) {
                Profile.fetchProfileForCurrentAccessToken();

                AccessToken accessToken = _loginResult.getAccessToken();

                MengineFacebookPlugin.this.logInfo("login [onSuccess] application: %s user: %s token: %s"
                    , accessToken.getApplicationId()
                    , accessToken.getUserId()
                    , MengineUtils.getRedactedValue(accessToken.getToken())
                );

                MengineFacebookPlugin.this.nativeCall("onFacebookLoginSuccess");
            }

            @Override
            public void onCancel() {
                MengineFacebookPlugin.this.logInfo("login [onCancel]");

                AccessToken.setCurrentAccessToken(null);

                MengineFacebookPlugin.this.nativeCall("onFacebookLoginCancel");
            }

            @Override
            public void onError(@NonNull FacebookException _e) {
                MengineFacebookPlugin.this.logException(_e, Map.of());

                AccessToken.setCurrentAccessToken(null);

                MengineFacebookPlugin.this.nativeCall("onFacebookLoginError", ERROR_CODE_UNKNOWN, _e);
            }
        });
    }

    @Override
    public void onDestroy(@NonNull MengineActivity _activity) {
        if (m_accessTokenTracker != null) {
            m_accessTokenTracker.stopTracking();
            m_accessTokenTracker = null;
        }

        if (m_profileTracker != null) {
            m_profileTracker.stopTracking();
            m_profileTracker = null;
        }

        if (m_facebookCallbackManager != null) {
            LoginManager.getInstance().unregisterCallback(m_facebookCallbackManager);
            m_facebookCallbackManager = null;
        }
    }

    @Override
    public void onActivityResultBefore(@NonNull MengineActivity _activity, int _requestCode, int _resultCode, Intent _data) {
        if (m_facebookCallbackManager != null) {
            m_facebookCallbackManager.onActivityResult(_requestCode, _resultCode, _data);
        }
    }

    @Override
    public void onMengineChangeUserId(@NonNull MengineApplication _application, String _oldUserId, String _newUserId) {
        if (m_attributionAllowed == false) {
            return;
        }

        AppEventsLogger.setUserID(_newUserId);
    }

    @Override
    public void onMengineRemoveUserData(@NonNull MengineApplication _application) {
        LoginManager.getInstance().logOut();

        AccessToken.setCurrentAccessToken(null);
        Profile.setCurrentProfile(null);

        AppEventsLogger.setUserID(null);
        AppEventsLogger.clearUserData();
        AppEventsLogger.clearUserID();
    }

    @Override
    public void onMengineChangePushToken(@NonNull MengineApplication _application, String _token) {
        this.updatePushToken(_token);
    }

    private void updateBundle(@NonNull Bundle _bundle, @NonNull Map<String, Object> _parameters) {
        for (Map.Entry<String, Object> entry : _parameters.entrySet()) {
            String name = entry.getKey();
            Object value = entry.getValue();

            if (value == null) {
                _bundle.putString(name, null);
            } else if (value instanceof Boolean) {
                if ((Boolean)value == true) {
                    _bundle.putLong(name, 1);
                } else {
                    _bundle.putLong(name, 0);
                }
            } else if (value instanceof Integer) {
                _bundle.putInt(name, (Integer)value);
            } else if (value instanceof Long) {
                _bundle.putLong(name, (Long)value);
            } else if (value instanceof Double) {
                _bundle.putDouble(name, (Double)value);
            } else if (value instanceof String) {
                _bundle.putString(name, (String)value);
            } else {
                this.logError("[ERROR] unsupported parameter: %s class: %s"
                    , value
                    , value.getClass()
                );
            }
        }
    }

    @Override
    public void onMengineAnalyticsEvent(@NonNull MengineApplication _application, @NonNull MengineParamAnalyticsEvent _param) {
        if (m_attributionAllowed == false) {
            return;
        }

        AppEventsLogger logger = m_logger;

        if (logger == null) {
            return;
        }

        if (_param.ANALYTICS_CATEGORY == MengineAnalyticsEventCategory.MengineAnalyticsEventCategory_System) {
            return;
        }

        Bundle bundle = new Bundle();

        this.updateBundle(bundle, _param.ANALYTICS_BASES);
        this.updateBundle(bundle, _param.ANALYTICS_PARAMETERS);

        logger.logEvent(_param.ANALYTICS_NAME, bundle);
    }

    @Override
    public void onMengineAnalyticsFlush(@NonNull MengineApplication _application) {
        if (m_attributionAllowed == false) {
            return;
        }

        AppEventsLogger logger = m_logger;

        if (logger == null) {
            return;
        }

        logger.flush();
    }

    @Override
    public void onMengineRemoteMessageNewToken(@NonNull MengineApplication _application, String _token) {
        this.updatePushToken(_token);
    }

    public boolean isLoggedIn() {
        AccessToken accessToken = AccessToken.getCurrentAccessToken();

        if (accessToken == null) {
            return false;
        }

        if (accessToken.isExpired() == true) {
            return false;
        }

        return true;
    }
    
    public String getAccessToken() {
        AccessToken accessToken = AccessToken.getCurrentAccessToken();

        if (accessToken == null) {
            return "";
        }

        if (accessToken.isExpired() == true) {
            return "";
        }
        
        String token = accessToken.getToken();
        
        return token;
    }
    
    public void performLogin(List<String> _permissions) {
        MengineActivity activity = this.getMengineActivity();

        if (activity == null) {
            this.logWarning("performLogin invalid activity");

            this.nativeCall("onFacebookLoginError", ERROR_CODE_UNKNOWN, new RuntimeException("invalid activity"));

            return;
        }

        this.logInfo("performLogin permissions: %s"
            , _permissions
        );

        LoginManager.getInstance().logInWithReadPermissions(activity, m_facebookCallbackManager, _permissions);
    }

    private boolean checkValidAccessToken(AccessToken _accessToken, String _errorMethod) {
        if (_accessToken == null) {
            this.logInfo("is not logged in");

            this.nativeCall(_errorMethod, ERROR_CODE_LOGGED_OUT, new RuntimeException("is not logged in"));

            return false;
        }

        if (_accessToken.isExpired() == true) {
            this.logInfo("is expired");

            this.nativeCall(_errorMethod, ERROR_CODE_EXPIRED, new RuntimeException("is expired"));

            return false;
        }

        return true;
    }
    
    public void logout() {
        this.logInfo("logout");

        AccessToken accessToken = AccessToken.getCurrentAccessToken();

        if (this.checkValidAccessToken(accessToken, "onFacebookLogoutError") == false) {
            return;
        }

        this.buildEvent("mng_fb_logout")
            .log();

        GraphRequest request = new GraphRequest(accessToken, "/me/permissions/", null, HttpMethod.DELETE, _graphResponse -> {
            this.logInfo("GraphRequest DELETE onCompleted");

            if (_graphResponse == null) {
                this.logError("[ERROR] GraphRequest DELETE returned null response");

                this.nativeCall("onFacebookLogoutError", ERROR_CODE_UNKNOWN, new RuntimeException("null response"));

                return;
            }

            FacebookRequestError responseError = _graphResponse.getError();

            if (responseError != null) {
                int errorCode = responseError.getErrorCode();
                int subErrorCode = responseError.getSubErrorCode();
                String errorMessage = responseError.getErrorMessage();

                this.logError("[ERROR] logout facebook error code: %d subCode: %d message: %s"
                    , errorCode
                    , subErrorCode
                    , errorMessage
                );

                this.nativeCall("onFacebookLogoutError", ERROR_CODE_UNKNOWN, new RuntimeException(errorMessage));

                return;
            }

            LoginManager.getInstance().logOut();

            this.nativeCall("onFacebookLogoutSuccess");
        });

        request.executeAsync();
    }
    
    public void getUser() {
        this.logInfo("getUser");

        AccessToken accessToken = AccessToken.getCurrentAccessToken();

        if (this.checkValidAccessToken(accessToken, "onFacebookUserFetchError") == false) {
            return;
        }

        GraphRequest request = GraphRequest.newMeRequest(accessToken, (_object, _response) -> {
            if (_response == null) {
                this.logError("[ERROR] GraphRequest newMeRequest returned null response");

                this.nativeCall("onFacebookUserFetchError", ERROR_CODE_UNKNOWN, new RuntimeException("null response"));

                return;
            }

            this.logInfo("GraphRequest new Me request completed object: %s response: %s"
                , _object
                , _response.getRawResponse()
            );

            FacebookRequestError responseError = _response.getError();

            if (responseError != null) {
                int errorCode = responseError.getErrorCode();
                int subErrorCode = responseError.getSubErrorCode();
                String errorMessage = responseError.getErrorMessage();

                this.logError("[ERROR] facebook error code: %d subCode: %d message: %s"
                    , errorCode
                    , subErrorCode
                    , errorMessage
                );

                this.nativeCall("onFacebookUserFetchError", ERROR_CODE_UNKNOWN, new RuntimeException(errorMessage));

                return;
            }

            String objectString = _object != null ? MengineUtils.jsonStringFromJSONObject(_object) : "";

            if (objectString == null) {
                this.nativeCall("onFacebookUserFetchError", ERROR_CODE_UNKNOWN, new IllegalStateException("Cannot serialize Facebook user"));

                return;
            }

            String responseString = _response.toString();

            this.nativeCall("onFacebookUserFetchSuccess", objectString, responseString);
        });

        Bundle parameters = new Bundle();
        parameters.putString("fields", "id, name, picture");
        request.setParameters(parameters);
        request.executeAsync();
    }
    
    public void shareLink(String _link, String _hashtag, String _quote) {
        this.logInfo("shareLink link: %s hashtag: %s quote: %s"
            , _link
            , _hashtag
            , _quote
        );

        MengineActivity activity = this.getMengineActivity();

        if (activity == null) {
            this.logWarning("shareLink invalid activity");

            MengineFacebookPlugin.this.nativeCall("onFacebookShareError", ERROR_CODE_UNKNOWN, new RuntimeException("invalid activity"));

            return;
        }

        if (ShareDialog.canShow(ShareLinkContent.class) == false) {
            this.logWarning("shareLink can't show");

            MengineFacebookPlugin.this.nativeCall("onFacebookShareError", ERROR_CODE_UNKNOWN, new RuntimeException("can't show"));

            return;
        }

        this.buildEvent("mng_fb_share_link")
            .addParameterString("url", _link)
            .addParameterString("hashtag", _hashtag)
            .addParameterString("quote", _quote)
            .log();

        ShareDialog shareDialog = new ShareDialog(activity);

        shareDialog.registerCallback(m_facebookCallbackManager, new FacebookCallback<>() {
            @Override
            public void onSuccess(Sharer.Result _result) {
                String postId = _result.getPostId() != null ? _result.getPostId() : "";

                MengineFacebookPlugin.this.logInfo("shareLink success postId: %s"
                    , postId
                );

                MengineFacebookPlugin.this.buildEvent("mng_fb_share_link_success")
                    .addParameterString("url", _link)
                    .addParameterString("hashtag", _hashtag)
                    .addParameterString("quote", _quote)
                    .addParameterString("postId", postId)
                    .log();

                MengineFacebookPlugin.this.nativeCall("onFacebookShareSuccess", postId);
            }

            @Override
            public void onCancel() {
                MengineFacebookPlugin.this.logInfo("shareLink cancel");

                MengineFacebookPlugin.this.buildEvent("mng_fb_share_link_cancel")
                    .addParameterString("url", _link)
                    .addParameterString("hashtag", _hashtag)
                    .addParameterString("quote", _quote)
                    .log();

                MengineFacebookPlugin.this.nativeCall("onFacebookShareCancel");
            }

            @Override
            public void onError(@NonNull FacebookException _e) {
                MengineFacebookPlugin.this.logException(_e, Map.of(
                    "url", _link,
                    "hashtag", _hashtag,
                    "quote", _quote
                ));

                MengineFacebookPlugin.this.buildEvent("mng_fb_share_link_error")
                    .addParameterString("url", _link)
                    .addParameterString("hashtag", _hashtag)
                    .addParameterString("quote", _quote)
                    .addParameterException("exception", _e)
                    .log();

                MengineFacebookPlugin.this.nativeCall("onFacebookShareError", ERROR_CODE_UNKNOWN, _e);
            }
        });

        Uri contentUrl = Uri.parse(_link);

        ShareHashtag shareHashtag = new ShareHashtag.Builder()
            .setHashtag(_hashtag)
            .build();

        ShareLinkContent linkContent = new ShareLinkContent.Builder()
            .setContentUrl(contentUrl)
            .setShareHashtag(shareHashtag)
            .setQuote(_quote)
            .build();

        shareDialog.show(linkContent);
    }

    protected void getProfileUserPictureLinkWithAccessToken(AccessToken _accessToken, final String _userId, final String _typeParameter) {
        String graphPath = "/" + _userId + "/picture";

        GraphRequest request = GraphRequest.newGraphPathRequest(_accessToken, graphPath, _response -> {
            FacebookRequestError error = _response.getError();

            if (error != null) {
                String errorMessage = error.getErrorMessage();

                this.logError("[ERROR] profile user picture link: %s get error: %s"
                    , graphPath
                    , errorMessage
                );

                this.nativeCall("onFacebookProfilePictureLinkGetError", ERROR_CODE_UNKNOWN, new RuntimeException(errorMessage));

                return;
            }

            JSONObject responseObject = _response.getJSONObject();

            if (responseObject == null) {
                this.logError("[ERROR] profile user picture link: %s invalid response: %s"
                    , graphPath
                    , _response
                );

                this.nativeCall("onFacebookProfilePictureLinkGetError", ERROR_CODE_UNKNOWN, new RuntimeException("invalid response"));

                return;
            }

            String pictureURL;
            try {
                pictureURL = responseObject.getJSONObject("data").getString("url");
            } catch (final JSONException e) {
                String responseString = MengineUtils.jsonStringFromJSONObject(responseObject);

                this.logException(e, Map.of(
                    "graphPath", graphPath,
                    "response", responseString != null ? responseString : ""
                ));

                this.nativeCall("onFacebookProfilePictureLinkGetError", ERROR_CODE_UNKNOWN, e);

                return;
            }

            this.logInfo("request profile user: %s picture link completed: %s"
                , _userId
                , pictureURL
            );

            this.nativeCall("onFacebookProfilePictureLinkGetSuccess", _userId, pictureURL);
        });

        Bundle parameters = new Bundle();
        parameters.putBoolean("redirect", false);
        parameters.putString("type", _typeParameter);
        request.setParameters(parameters);
        request.executeAsync();
    }

    public void getProfilePictureLink(final String _typeParameter) {
        this.logInfo("getProfilePictureLink typeParameter: %s"
            , _typeParameter
        );

        AccessToken accessToken = AccessToken.getCurrentAccessToken();

        if (this.checkValidAccessToken(accessToken, "onFacebookProfilePictureLinkGetError") == false) {
            return;
        }

        String userId = accessToken.getUserId();

        this.getProfileUserPictureLinkWithAccessToken(accessToken, userId, _typeParameter);
    }
    
    public void getProfileUserPictureLink(final String _userId, final String _typeParameter) {
        this.logInfo("getProfileUserPictureLink user_id: %s typeParameter: %s"
            , _userId
            , _typeParameter
        );

        if (_userId.isEmpty() == true) {
            this.logWarning("user_id is empty");

            this.nativeCall("onFacebookProfilePictureLinkGetError", ERROR_CODE_INVALID_PARAMETER, new RuntimeException("user_id is empty"));

            return;
        }

        AccessToken accessToken = AccessToken.getCurrentAccessToken();

        if (this.checkValidAccessToken(accessToken, "onFacebookProfilePictureLinkGetError") == false) {
            return;
        }

        this.getProfileUserPictureLinkWithAccessToken(accessToken, _userId, _typeParameter);
    }

    @Override
    public void onMengineTransparencyConsent(@NonNull MengineApplication _application, @NonNull MengineParamTransparencyConsent _tcParam) {
        this.updateTransparencyConsent(_application, _tcParam);
    }

    @Override
    public void onMengineAdRevenue(@NonNull MengineApplication _application, @NonNull MengineParamAdRevenue _revenue) {
        if (m_attributionAllowed == false) {
            return;
        }

        AppEventsLogger logger = m_logger;

        if (logger == null) {
            return;
        }

        Bundle params = new Bundle();
        params.putString(AppEventsConstants.EVENT_PARAM_CURRENCY, _revenue.ADREVENUE_REVENUE_CURRENCY);
        params.putString(AppEventsConstants.EVENT_PARAM_AD_TYPE, _revenue.ADREVENUE_FORMAT.getName());

        logger.logEvent(AppEventsConstants.EVENT_NAME_AD_IMPRESSION, _revenue.ADREVENUE_REVENUE_VALUE, params);
    }
}
