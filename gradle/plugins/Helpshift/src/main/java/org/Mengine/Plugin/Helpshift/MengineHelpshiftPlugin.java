package org.Mengine.Plugin.Helpshift;

import org.Mengine.Base.BuildConfig;
import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineListenerApplication;
import org.Mengine.Base.MengineListenerPushToken;
import org.Mengine.Base.MengineListenerRemoteMessage;
import org.Mengine.Base.MengineParamRemoteMessage;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineUtils;

import com.helpshift.Helpshift;
import com.helpshift.HelpshiftAuthenticationFailureReason;
import com.helpshift.HelpshiftEvent;
import com.helpshift.HelpshiftEventsListener;
import com.helpshift.UnsupportedOSVersionException;
import com.helpshift.HelpshiftInstallException;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

public class MengineHelpshiftPlugin extends MengineService implements HelpshiftEventsListener, MengineListenerRemoteMessage, MengineListenerApplication, MengineListenerPushToken {
    public static final String SERVICE_NAME = "Helpshift";
    public static final boolean SERVICE_EMBEDDING = true;

    public static final @StringRes int METADATA_PLATFORM_ID = R.string.mengine_helpshift_platform_id;
    public static final @StringRes int METADATA_DOMAIN = R.string.mengine_helpshift_domain;

    @Override
    public void onAppCreate(@NonNull MengineApplication _application) throws MengineServiceInvalidInitializeException {
        Map<String, Object> config = new HashMap<>();

        if (BuildConfig.DEBUG == true) {
            config.put("enableLogging", true);
        } else {
            config.put("enableLogging", false);
        }

        config.put("enableInAppNotification", true);

        String MengineHelpshiftPlugin_PlatformId = this.getResourceString(METADATA_PLATFORM_ID);

        this.logInfo("%s: %s"
            , this.getResourceName(METADATA_PLATFORM_ID)
            , MengineUtils.getRedactedValue(MengineHelpshiftPlugin_PlatformId)
        );

        String MengineHelpshiftPlugin_Domain = this.getResourceString(METADATA_DOMAIN);

        this.logInfo("%s: %s"
            , this.getResourceName(METADATA_DOMAIN)
            , MengineUtils.getRedactedValue(MengineHelpshiftPlugin_Domain)
        );

        try {
            Helpshift.install(_application, MengineHelpshiftPlugin_PlatformId, MengineHelpshiftPlugin_Domain, config);
        } catch (final UnsupportedOSVersionException e) {
            this.invalidInitialize("Android OS versions prior to Lollipop (< SDK 21) are not supported.");

            return;
        } catch (final HelpshiftInstallException e) {
            this.invalidInitialize("install exception: %s"
                , e.getMessage()
            );

            return;
        }

        Helpshift.setHelpshiftEventsListener(this);
    }

    @Override
    public void onAppTerminate(@NonNull MengineApplication _activity) {
        Helpshift.setHelpshiftEventsListener(null);
    }

    @Override
    public void onMengineChangePushToken(@NonNull MengineApplication _application, String _token) {
        Helpshift.registerPushToken(_token);
    }

    @Override
    public boolean onMengineRemoteMessageReceived(@NonNull MengineApplication _application, @NonNull MengineParamRemoteMessage _message) {
        Map<String, Object> data = _message.REMOTEMESSAGE_DATA;

        if (data == null) {
            return false;
        }

        Object origin = data.get("origin");
        if (Objects.equals(origin, "helpshift") == true) {
            Map<String, String> helpshiftData = new HashMap<>();

            for (Map.Entry<String, Object> entry : data.entrySet()) {
                Object value = entry.getValue();
                if (value instanceof String == false) {
                    continue;
                }

                helpshiftData.put(entry.getKey(), (String)value);
            }

            Helpshift.handlePush(helpshiftData);

            return true;
        }

        return false;
    }

    @Override
    public void onMengineRemoteMessageNewToken(MengineApplication _application, String _token) {
        Helpshift.registerPushToken(_token);
    }

    @Override
    public void onEventOccurred(@NonNull String _eventName, Map<String, Object> _data) {
        switch (_eventName) {
            case HelpshiftEvent.SDK_SESSION_STARTED:
                this.logInfo("onEventOccurred SDK_SESSION_STARTED");

                this.nativeCall("onHelpshiftSessionStarted");
                break;
            case HelpshiftEvent.SDK_SESSION_ENDED:
                this.logInfo("onEventOccurred SDK_SESSION_ENDED");

                this.nativeCall("onHelpshiftSessionEnded");
                break;
            case HelpshiftEvent.RECEIVED_UNREAD_MESSAGE_COUNT:
                Object DATA_MESSAGE_COUNT = _data.get(HelpshiftEvent.DATA_MESSAGE_COUNT);
                Object DATA_MESSAGE_COUNT_FROM_CACHE = _data.get(HelpshiftEvent.DATA_MESSAGE_COUNT_FROM_CACHE);

                this.logInfo("onEventOccurred RECEIVED_UNREAD_MESSAGE_COUNT DATA_MESSAGE_COUNT: %s DATA_MESSAGE_COUNT_FROM_CACHE: %s"
                    , DATA_MESSAGE_COUNT
                    , DATA_MESSAGE_COUNT_FROM_CACHE
                );

                this.nativeCall("onHelpshiftUnreadMessageCount", DATA_MESSAGE_COUNT, DATA_MESSAGE_COUNT_FROM_CACHE);
                break;
            case HelpshiftEvent.CONVERSATION_STATUS:
                Object DATA_LATEST_ISSUE_ID = _data.get(HelpshiftEvent.DATA_LATEST_ISSUE_ID);
                Object DATA_LATEST_ISSUE_PUBLISH_ID = _data.get(HelpshiftEvent.DATA_LATEST_ISSUE_PUBLISH_ID);
                Object DATA_IS_ISSUE_OPEN = _data.get(HelpshiftEvent.DATA_IS_ISSUE_OPEN);

                this.logInfo("onEventOccurred CONVERSATION_STATUS DATA_LATEST_ISSUE_ID: %s DATA_LATEST_ISSUE_PUBLISH_ID: %s DATA_IS_ISSUE_OPEN: %s"
                    , DATA_LATEST_ISSUE_ID
                    , DATA_LATEST_ISSUE_PUBLISH_ID
                    , DATA_IS_ISSUE_OPEN
                );

                this.nativeCall("onHelpshiftConversationStatus", DATA_LATEST_ISSUE_ID, DATA_LATEST_ISSUE_PUBLISH_ID, DATA_IS_ISSUE_OPEN);
                break;
            case HelpshiftEvent.WIDGET_TOGGLE:
                Object DATA_SDK_VISIBLE = _data.get(HelpshiftEvent.DATA_SDK_VISIBLE);

                this.logInfo("onEventOccurred WIDGET_TOGGLE DATA_SDK_VISIBLE: %s"
                    , DATA_SDK_VISIBLE
                );

                this.nativeCall("onHelpshiftWidgetToggle", DATA_SDK_VISIBLE);
                break;
            case HelpshiftEvent.CONVERSATION_START:
                Object DATA_MESSAGE = _data.get(HelpshiftEvent.DATA_MESSAGE);

                this.logInfo("onEventOccurred CONVERSATION_START DATA_MESSAGE: %s"
                    , DATA_MESSAGE
                );

                this.nativeCall("onHelpshiftConversationStart", DATA_MESSAGE);
                break;
            case HelpshiftEvent.MESSAGE_ADD:
                Object DATA_MESSAGE_TYPE = _data.get(HelpshiftEvent.DATA_MESSAGE_TYPE);
                Object DATA_MESSAGE_BODY = _data.get(HelpshiftEvent.DATA_MESSAGE_BODY);
                Object DATA_MESSAGE_TYPE_ATTACHMENT = _data.get(HelpshiftEvent.DATA_MESSAGE_TYPE_ATTACHMENT);
                Object DATA_MESSAGE_TYPE_TEXT = _data.get(HelpshiftEvent.DATA_MESSAGE_TYPE_TEXT);

                this.logInfo("onEventOccurred MESSAGE_ADD DATA_MESSAGE_TYPE: %s DATA_MESSAGE_BODY: %s DATA_MESSAGE_TYPE_ATTACHMENT: %s DATA_MESSAGE_TYPE_TEXT: %s"
                    , DATA_MESSAGE_TYPE
                    , DATA_MESSAGE_BODY
                    , DATA_MESSAGE_TYPE_ATTACHMENT
                    , DATA_MESSAGE_TYPE_TEXT
                );

                this.nativeCall("onHelpshiftMessageAdd", DATA_MESSAGE_TYPE, DATA_MESSAGE_BODY, DATA_MESSAGE_TYPE_ATTACHMENT, DATA_MESSAGE_TYPE_TEXT);
                break;
            case HelpshiftEvent.CSAT_SUBMIT:
                Object DATA_CSAT_RATING = _data.get(HelpshiftEvent.DATA_CSAT_RATING);
                Object DATA_ADDITIONAL_FEEDBACK = _data.get(HelpshiftEvent.DATA_ADDITIONAL_FEEDBACK);

                this.logInfo("onEventOccurred CSAT_SUBMIT DATA_CSAT_RATING: %s DATA_ADDITIONAL_FEEDBACK: %s"
                    , DATA_CSAT_RATING
                    , DATA_ADDITIONAL_FEEDBACK
                );

                this.nativeCall("onHelpshiftCSATSubmit", DATA_CSAT_RATING, DATA_ADDITIONAL_FEEDBACK);
                break;
            case HelpshiftEvent.CONVERSATION_END:
                this.logInfo("onEventOccurred CONVERSATION_END");

                this.nativeCall("onHelpshiftConversationEnd");
                break;
            case HelpshiftEvent.CONVERSATION_REJECTED:
                this.logInfo("onEventOccurred CONVERSATION_REJECTED");

                this.nativeCall("onHelpshiftConversationReject");
                break;
            case HelpshiftEvent.CONVERSATION_RESOLVED:
                this.logInfo("onEventOccurred CONVERSATION_RESOLVED");

                this.nativeCall("onHelpshiftConversationResolved");
                break;
            case HelpshiftEvent.CONVERSATION_REOPENED:
                this.logInfo("onEventOccurred CONVERSATION_REOPENED");

                this.nativeCall("onHelpshiftConversationReopened");
                break;
            default:
                this.logError("[ERROR] onEventOccurred UNKNOWN: %s"
                    , _eventName
                );

                break;
        }
    }

    @Override
    public void onUserAuthenticationFailure(HelpshiftAuthenticationFailureReason _reason) {
        switch (_reason) {
            case REASON_AUTH_TOKEN_NOT_PROVIDED:
                this.logError("[ERROR] onUserAuthenticationFailure REASON_AUTH_TOKEN_NOT_PROVIDED");

                this.nativeCall("onHelpshiftAuthenticationFailureAuthTokenNotProvided");
                break;
            case REASON_INVALID_AUTH_TOKEN:
                this.logError("[ERROR] onUserAuthenticationFailure REASON_INVALID_AUTH_TOKEN");

                this.nativeCall("onHelpshiftAuthenticationFailureInvalidAuthToken");
                break;
            case UNKNOWN:
                this.logError("[ERROR] onUserAuthenticationFailure UNKNOWN");

                this.nativeCall("onHelpshiftAuthenticationFailureUnknown");
                break;
        }
    }

    public void showFAQs() {
        MengineActivity activity = this.getMengineActivity();

        if (activity == null) {
            this.logWarning("showFAQs invalid activity");

            return;
        }

        this.logInfo("showFAQs");

        Map<String, Object> config = new HashMap<>();
        Helpshift.showFAQs(activity, config);
    }

    public void showConversation() {
        MengineActivity activity = this.getMengineActivity();

        if (activity == null) {
            this.logWarning("showConversation invalid activity");

            return;
        }

        this.logInfo("showConversation");

        Map<String, Object> config = new HashMap<>();
        Helpshift.showConversation(activity, config);
    }

    public void showFAQSection(final String _sectionPublishId) {
        MengineActivity activity = this.getMengineActivity();

        if (activity == null) {
            this.logWarning("showFAQSection invalid activity");

            return;
        }

        this.logInfo("showFAQSection sectionPublishId: %s"
            , _sectionPublishId
        );

        Map<String, Object> config = new HashMap<>();
        Helpshift.showFAQSection(activity, _sectionPublishId, config);
    }

    public void showSingleFAQ(final String _publishId) {
        MengineActivity activity = this.getMengineActivity();

        if (activity == null) {
            this.logWarning("showSingleFAQ invalid activity");

            return;
        }

        this.logInfo("showSingleFAQ publishId: %s"
            , _publishId
        );

        Map<String, Object> config = new HashMap<>();
        Helpshift.showSingleFAQ(activity, _publishId, config);
    }

    public void setLanguage(final String _language) {
        this.logInfo("setLanguage language: %s"
            , _language
        );

        Helpshift.setLanguage(_language);
    }
}
