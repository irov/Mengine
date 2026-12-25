package org.Mengine.Plugin.OpButton;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import org.Mengine.Base.MengineAdFormat;
import org.Mengine.Base.MengineAdMediation;
import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineFragmentEngine;
import org.Mengine.Base.MengineListenerAdRevenue;
import org.Mengine.Base.MengineListenerApplication;
import org.Mengine.Base.MengineListenerAnalytics;
import org.Mengine.Base.MengineListenerEngine;
import org.Mengine.Base.MengineListenerInAppPurchase;
import org.Mengine.Base.MengineListenerLogger;
import org.Mengine.Base.MengineListenerTransparencyConsent;
import org.Mengine.Base.MengineLog;
import org.Mengine.Base.MengineParamAdRevenue;
import org.Mengine.Base.MengineParamAnalyticsEvent;
import org.Mengine.Base.MengineParamInAppProduct;
import org.Mengine.Base.MengineParamInAppPurchase;
import org.Mengine.Base.MengineParamLoggerException;
import org.Mengine.Base.MengineParamLoggerMessage;
import org.Mengine.Base.MengineParamTransparencyConsent;
import org.Mengine.Base.MenginePluginExtensionManager;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineTag;
import org.Mengine.Base.MengineUtils;

import org.json.JSONException;
import org.json.JSONObject;

import org.opbutton.sdk.OpButton;
import org.opbutton.sdk.OpButtonAction;
import org.opbutton.sdk.OpButtonActionListener;
import org.opbutton.sdk.OpButtonActionType;
import org.opbutton.sdk.OpButtonButton;
import org.opbutton.sdk.OpButtonConfig;
import org.opbutton.sdk.OpButtonException;
import org.opbutton.sdk.OpButtonLayout;
import org.opbutton.sdk.OpButtonLogConfigBuilder;
import org.opbutton.sdk.OpButtonLogLevel;
import org.opbutton.sdk.OpButtonLoggerListener;
import org.opbutton.sdk.OpButtonMetricConfigBuilder;
import org.opbutton.sdk.OpButtonSessionAttributeBuilder;
import org.opbutton.sdk.OpButtonSessionListener;
import org.opbutton.sdk.OpButtonTab;
import org.opbutton.sdk.OpButtonUI;
import org.opbutton.sdk.OpButtonValueProvider;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class MengineOpButtonPlugin extends MengineService implements MengineListenerApplication, MengineListenerEngine, MengineListenerLogger, MengineListenerAnalytics, MengineListenerAdRevenue, MengineListenerInAppPurchase, MengineListenerTransparencyConsent, OpButtonSessionListener, OpButtonActionListener, OpButtonLoggerListener {
    public static final String SERVICE_NAME = "OpButton";
    public static final boolean SERVICE_EMBEDDING = true;

    public static final @StringRes int METADATA_API_URL = R.string.mengine_opbutton_api_url;
    public static final @StringRes int METADATA_API_TOKEN = R.string.mengine_opbutton_api_token;

    private static final long METRIC_SAMPLE_INTERVAL_MILLIS = 200;

    private final Set<String> m_commandTabs = new LinkedHashSet<>();

    // The SDK reads the attributes on its own thread.
    private volatile boolean m_playerAllowed = false;

    @Override
    public void onAppCreate(@NonNull MengineApplication _application) throws MengineServiceInvalidInitializeException {
        String apiUrl = this.getResourceString(METADATA_API_URL);
        String apiToken = this.getResourceString(METADATA_API_TOKEN);

        if (apiToken == null) {
            this.logWarning("OpButton API token not configured, plugin disabled");

            return;
        }

        if (apiToken.isEmpty() == true) {
            this.logWarning("OpButton API token not configured, plugin disabled");

            return;
        }

        this.logInfo("%s: %s"
            , this.getResourceName(METADATA_API_URL)
            , MengineUtils.getRedactedValue(apiUrl)
        );

        this.logInfo("%s: %s"
            , this.getResourceName(METADATA_API_TOKEN)
            , MengineUtils.getRedactedValue(apiToken)
        );

        this.logInfo("Initializing OpButton SDK v%s", OpButton.VERSION);

        MengineParamTransparencyConsent tcParam = _application.getTransparencyConsent();
        this.onMengineTransparencyConsent(_application, tcParam);

        OpButtonSessionAttributeBuilder sessionAttrs = new OpButtonSessionAttributeBuilder();
        boolean publish = _application.isBuildPublish();
        sessionAttrs.put("is_publish", publish);
        sessionAttrs.put("is_debug", BuildConfig.DEBUG);
        long installTimestamp = _application.getInstallTimestamp();
        sessionAttrs.put("install_timestamp", installTimestamp);
        String installVersion = _application.getInstallVersion();
        sessionAttrs.put("install_version", installVersion);
        long sessionIndex = _application.getSessionIndex();
        sessionAttrs.put("session_index", sessionIndex);
        long sessionTimestamp = _application.getSessionTimestamp();
        sessionAttrs.put("session_timestamp", sessionTimestamp);
        this.putPlayerProvider(sessionAttrs, "install_id", _application::getInstallId);
        this.putPlayerProvider(sessionAttrs, "install_rnd", _application::getInstallRND);
        this.putPlayerProvider(sessionAttrs, "user_id", _application::getUserId);
        this.putPlayerProvider(sessionAttrs, "acquisition_network", _application::getAcquisitionNetwork);
        this.putPlayerProvider(sessionAttrs, "acquisition_campaign", _application::getAcquisitionCampaign);

        OpButtonLogConfigBuilder logConfig = new OpButtonLogConfigBuilder()
            .setEnabled(true)
            .setLogLevel(OpButtonLogLevel.INFO);

        OpButtonMetricConfigBuilder metricConfig = new OpButtonMetricConfigBuilder()
            .setEnabled(true)
            .setSampleIntervalMs(METRIC_SAMPLE_INTERVAL_MILLIS);

        OpButtonConfig config = new OpButtonConfig.Builder(apiUrl, apiToken)
            .setLoggerListener(this)
            .setSessionListener(this)
            .setActionListener(this)
            .setSessionAttributes(sessionAttrs)
            .setLogConfig(logConfig)
            .setMetricConfig(metricConfig)
            .build();

        Context applicationContext = _application.getApplicationContext();
        OpButton.initialize(config, applicationContext);
    }

    // The attribute is empty until the player agrees, and becomes empty again after the refusal.
    private void putPlayerProvider(@NonNull OpButtonSessionAttributeBuilder _sessionAttrs, @NonNull String _key, @NonNull OpButtonValueProvider _provider) {
        _sessionAttrs.putProvider(_key, () -> {
            if (m_playerAllowed == false) {
                return null;
            }

            Object value = _provider.getValue();

            return value;
        });
    }

    @Override
    public void onMengineTransparencyConsent(@NonNull MengineApplication _application, @NonNull MengineParamTransparencyConsent _tcParam) {
        boolean ANALYTICS_STORAGE = _tcParam.getConsentAnalyticsWithTCF();

        this.logInfo("consent ANALYTICS_STORAGE: %s"
            , ANALYTICS_STORAGE
        );

        m_playerAllowed = ANALYTICS_STORAGE;
    }

    @Override
    public void onAppFinalize(@NonNull MengineApplication _application) {
        MenginePluginExtensionManager.finalizeExtensions("OpButton", _application);

        List<String> tabs = new ArrayList<>(m_commandTabs);

        for (String tab : tabs) {
            this.removeCommandTabOnMainThread(tab);
        }

        this.deactivateSemaphore("OpButtonReady");
        OpButton.shutdown();
        super.onAppFinalize(_application);
    }

    @Override
    public void onMenginePlatformRun(@NonNull MengineApplication _application) {
        if (OpButton.isInitialized() == false) {
            this.activateSemaphore("OpButtonReady", false);

            return;
        }

        MengineUtils.performOnMainThread(() -> this.setupTabsOnMainThread(_application));
    }

    @Override
    public void onMenginePlatformStop(@NonNull MengineApplication _application) {
        MengineUtils.performOnMainThread(() -> this.deactivateSemaphore("OpButtonReady"));
    }

    private void setupTabsOnMainThread(@NonNull MengineApplication _application) {
        if (MengineFragmentEngine.INSTANCE.isMenginePlatformRun() == false) {
            return;
        }

        if (OpButton.isInitialized() == false) {
            this.activateSemaphore("OpButtonReady", false);

            return;
        }

        MenginePluginExtensionManager.createExtensions("OpButton", _application);

        this.activateSemaphore("OpButtonReady", true);
    }

    public boolean isInitialized() {
        if (OpButton.isInitialized() == false) {
            return false;
        }

        return true;
    }

    public void addCommandButton(@NonNull String _tabName, @NonNull String _identifier, @NonNull String _title) {
        MengineUtils.performOnMainThread(() -> this.addCommandButtonOnMainThread(_tabName, _identifier, _title));
    }

    private void addCommandButtonOnMainThread(@NonNull String _tabName, @NonNull String _identifier, @NonNull String _title) {
        if (OpButton.isInitialized() == false) {
            return;
        }

        OpButtonUI ui = OpButton.getUI();
        OpButtonTab tab = ui.getOrCreateTab(_tabName);

        OpButtonLayout layout = tab.getLayout();

        if (layout == null) {
            layout = tab.horizontal();
        }

        OpButtonButton button = layout.addButton(_title);
        button.setId(_identifier);
        button.onClick(_action -> this.nativeCall("onOpButtonCommand", _tabName, _identifier));
        m_commandTabs.add(_tabName);
    }

    public void setCommandTab(@NonNull String _tabName, @NonNull String _description) {
        JSONObject layout;

        try {
            layout = new JSONObject(_description);
        } catch (JSONException exception) {
            throw new IllegalArgumentException("Invalid OpButton layout", exception);
        }

        MengineUtils.performOnMainThread(() -> this.setCommandTabOnMainThread(_tabName, layout));
    }

    private void setCommandTabOnMainThread(@NonNull String _tabName, @NonNull JSONObject _description) {
        if (OpButton.isInitialized() == false) {
            return;
        }

        OpButtonUI ui = OpButton.getUI();
        boolean created = ui.getTab(_tabName) == null;
        OpButtonTab tab = ui.getOrCreateTab(_tabName);

        try {
            tab.setJson(_description, (_identifier, _action) -> {
                JSONObject payload = _action.getPayload();
                Object value = payload == null ? null : payload.opt("value");

                if (value == JSONObject.NULL) {
                    value = null;
                }

                this.nativeCall("onOpButtonPanelCommand", _tabName, _identifier, value);
            });
        } catch (IllegalArgumentException exception) {
            if (created == true) {
                ui.removeTab(_tabName);
            }

            throw exception;
        }

        m_commandTabs.add(_tabName);
    }

    public void removeCommandTab(@NonNull String _tabName) {
        MengineUtils.performOnMainThread(() -> this.removeCommandTabOnMainThread(_tabName));
    }

    private void removeCommandTabOnMainThread(@NonNull String _tabName) {
        if (m_commandTabs.remove(_tabName) == false) {
            return;
        }

        if (OpButton.isInitialized() == false) {
            return;
        }

        OpButtonUI ui = OpButton.getUI();
        ui.removeTab(_tabName);
    }

    public void sendLog(@NonNull OpButtonLogLevel _level, @NonNull String _message) {
        OpButton.log(_level, _message);
    }

    private static void putIfNotNull(@NonNull Map<String, Object> _map, @NonNull String _key, @Nullable Object _value) {
        if (_value == null) {
            return;
        }

        _map.put(_key, _value);
    }

    private static void putAllIfNotNull(@NonNull Map<String, Object> _target, @Nullable Map<String, Object> _values) {
        if (_values == null) {
            return;
        }

        if (_values.isEmpty() == true) {
            return;
        }

        for (Map.Entry<String, Object> entry : _values.entrySet()) {
            Object value = entry.getValue();

            if (value == null) {
                continue;
            }

            String key = entry.getKey();
            _target.put(key, value);
        }
    }

    private static String getOpButtonAdFormat(@Nullable MengineAdFormat _adFormat) {
        if (_adFormat == MengineAdFormat.ADFORMAT_BANNER) {
            return "BANNER";
        }

        if (_adFormat == MengineAdFormat.ADFORMAT_MREC) {
            return "MREC";
        }

        if (_adFormat == MengineAdFormat.ADFORMAT_LEADER) {
            return "LEADER";
        }

        if (_adFormat == MengineAdFormat.ADFORMAT_INTERSTITIAL) {
            return "INTERSTITIAL";
        }

        if (_adFormat == MengineAdFormat.ADFORMAT_APPOPEN) {
            return "APPOPEN";
        }

        if (_adFormat == MengineAdFormat.ADFORMAT_REWARDED) {
            return "REWARDED";
        }

        if (_adFormat == MengineAdFormat.ADFORMAT_REWARDED_INTERSTITIAL) {
            return "REWARDED_INTERSTITIAL";
        }

        if (_adFormat == MengineAdFormat.ADFORMAT_NATIVE) {
            return "NATIVE";
        }

        return "UNKNOWN";
    }

    private static String getOpButtonAdMediation(@Nullable MengineAdMediation _adMediation) {
        if (_adMediation == MengineAdMediation.ADMEDIATION_APPLOVINMAX) {
            return "appLovin";
        }

        if (_adMediation == MengineAdMediation.ADMEDIATION_ADMOB) {
            return "adMob";
        }

        return "unknown";
    }

    public void sendAnalyticsEvent(@NonNull MengineParamAnalyticsEvent _param) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        MengineOpButtonPlugin.putAllIfNotNull(metadata, _param.ANALYTICS_BASES);
        MengineOpButtonPlugin.putAllIfNotNull(metadata, _param.ANALYTICS_PARAMETERS);

        if (m_playerAllowed == false) {
            metadata.remove("install_id");
            metadata.remove("install_rnd");
            metadata.remove("user_id");
            metadata.remove("acquisition_network");
            metadata.remove("acquisition_campaign");
        }

        OpButton.event(_param.ANALYTICS_NAME, metadata);
    }

    public void sendAdRevenue(@NonNull MengineParamAdRevenue _revenue) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        String adPlatform = MengineOpButtonPlugin.getOpButtonAdMediation(_revenue.ADREVENUE_MEDIATION);
        MengineOpButtonPlugin.putIfNotNull(metadata, "ad_platform", adPlatform);
        MengineOpButtonPlugin.putIfNotNull(metadata, "ad_unit_name", _revenue.ADREVENUE_ADUNITID);
        MengineOpButtonPlugin.putIfNotNull(metadata, "ad_source", _revenue.ADREVENUE_NETWORK);
        String adFormat = MengineOpButtonPlugin.getOpButtonAdFormat(_revenue.ADREVENUE_FORMAT);
        MengineOpButtonPlugin.putIfNotNull(metadata, "ad_format", adFormat);
        MengineOpButtonPlugin.putIfNotNull(metadata, "placement", _revenue.ADREVENUE_PLACEMENT);
        MengineOpButtonPlugin.putIfNotNull(metadata, "precision", _revenue.ADREVENUE_REVENUE_PRECISION);
        metadata.put("value", _revenue.ADREVENUE_REVENUE_VALUE);
        MengineOpButtonPlugin.putIfNotNull(metadata, "currency", _revenue.ADREVENUE_REVENUE_CURRENCY);

        OpButton.revenue("ad_impression", metadata);
    }

    public void sendInAppProducts(@NonNull List<MengineParamInAppProduct> _products) {
        int productCount = _products.size();
        List<Map<String, Object>> catalog = new ArrayList<>(productCount);

        for (MengineParamInAppProduct product : _products) {
            Map<String, Object> entry = new LinkedHashMap<>();
            MengineOpButtonPlugin.putIfNotNull(entry, "product_id", product.INAPPPRODUCT_ID);
            MengineOpButtonPlugin.putIfNotNull(entry, "product_type", product.INAPPPRODUCT_TYPE);
            MengineOpButtonPlugin.putIfNotNull(entry, "name", product.INAPPPRODUCT_NAME);
            MengineOpButtonPlugin.putIfNotNull(entry, "title", product.INAPPPRODUCT_TITLE);
            MengineOpButtonPlugin.putIfNotNull(entry, "description", product.INAPPPRODUCT_DESCRIPTION);
            entry.put("price_amount_micros", product.INAPPPRODUCT_PRICE_AMOUNT_MICROS);
            MengineOpButtonPlugin.putIfNotNull(entry, "formatted_price", product.INAPPPRODUCT_PRICE_FORMATTED);
            MengineOpButtonPlugin.putIfNotNull(entry, "price_currency_code", product.INAPPPRODUCT_PRICE_CURRENCY_CODE);
            catalog.add(entry);
        }

        OpButton.setInAppProducts(catalog);
    }

    public void sendOwnedInAppProducts(@NonNull Set<String> _products) {
        List<String> ownedProducts = new ArrayList<>(_products);
        Collections.sort(ownedProducts);

        OpButton.setOwnedInAppProducts(ownedProducts);
    }

    public void sendInAppPurchase(@NonNull MengineParamInAppPurchase _purchase) {
        List<String> productIds = new ArrayList<>();

        if (_purchase.INAPPPURCHASE_PRODUCTS != null) {
            productIds.addAll(_purchase.INAPPPURCHASE_PRODUCTS);
        }

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("quantity", _purchase.INAPPPURCHASE_QUANTITY);
        metadata.put("acknowledged", _purchase.INAPPPURCHASE_ACKNOWLEDGED);
        metadata.put("consumable", _purchase.INAPPPURCHASE_CONSUMABLE);

        OpButton.purchaseInApp(_purchase.INAPPPURCHASE_TRANSACTION, productIds, metadata);
    }

    public void acknowledgeAction(@NonNull String _actionId, @Nullable JSONObject _payload) {
        OpButton.acknowledgeAction(_actionId, _payload);
    }

    @Override
    public void onMengineAnalyticsEvent(@NonNull MengineApplication _application, @NonNull MengineParamAnalyticsEvent _param) {
        this.sendAnalyticsEvent(_param);
    }

    @Override
    public void onMengineAnalyticsScreenView(@NonNull MengineApplication _application, @NonNull String _screenType, @NonNull String _screenName) {
        OpButton.changeScreen(_screenType, _screenName);
    }

    @Override
    public void onMengineAdRevenue(@NonNull MengineApplication _application, @NonNull MengineParamAdRevenue _revenue) {
        this.sendAdRevenue(_revenue);
    }

    @Override
    public void onMengineSetInAppProducts(@NonNull MengineApplication _application, @NonNull List<MengineParamInAppProduct> _products) {
        this.sendInAppProducts(_products);
    }

    @Override
    public void onMenginePurchaseInAppProduct(@NonNull MengineApplication _application, @NonNull MengineParamInAppPurchase _purchase) {
        this.sendInAppPurchase(_purchase);
    }

    @Override
    public void onMengineOwnedInAppProducts(@NonNull MengineApplication _application, @NonNull Set<String> _products) {
        this.sendOwnedInAppProducts(_products);
    }

    @Override
    public void onOpButtonActionReceived(@NonNull OpButtonAction _action) {
        this.logInfo("Action received: widget=%s type=%s", _action.getWidgetId(), _action.getActionType());

        String actionId = _action.getId();
        int widgetId = _action.getWidgetId();
        OpButtonActionType actionType = _action.getActionType();
        String actionTypeValue = actionType.getValue();
        this.nativeCall("onOpButtonActionReceived", actionId, widgetId, actionTypeValue);
    }

    @Override
    public void onOpButtonSessionConnecting() {
        this.logInfo("Connecting to OpButton...");
        this.nativeCall("onOpButtonSessionConnecting");
    }

    @Override
    public void onOpButtonSessionWaitingApproval(@NonNull String _requestId) {
        this.logInfo("Waiting for approval: %s", _requestId);
        this.nativeCall("onOpButtonSessionWaitingApproval", _requestId);
    }

    @Override
    public void onOpButtonSessionStarted(@NonNull String _sessionToken) {
        this.logInfo("Session started");
        this.nativeCall("onOpButtonSessionStarted");
    }

    @Override
    public void onOpButtonSessionClosed() {
        this.logInfo("Session closed");
        this.nativeCall("onOpButtonSessionClosed");
    }

    @Override
    public void onOpButtonSessionRejected() {
        this.logWarning("Connection rejected");
        this.nativeCall("onOpButtonSessionRejected");
    }

    @Override
    public void onOpButtonSessionAuthFailed() {
        this.logError("Authentication failed: invalid API token");
        this.nativeCall("onOpButtonSessionAuthFailed");
    }

    @Override
    public void onOpButtonSessionError(@NonNull OpButtonException _exception) {
        this.logException(_exception, Map.of());

        String message = _exception.getMessage();
        this.nativeCall("onOpButtonSessionError", message);
    }

    @Override
    public void onMengineLog(@NonNull MengineApplication _application, @NonNull MengineParamLoggerMessage _message) {
        MengineTag serviceTag = this.getServiceTag();

        if (_message.MESSAGE_CATEGORY.equals(serviceTag) == true) {
            return;
        }

        OpButtonLogLevel level;

        switch (_message.MESSAGE_LEVEL) {
            case MengineLog.LM_FATAL:
                level = OpButtonLogLevel.CRITICAL;
                break;
            case MengineLog.LM_ERROR:
                if (MengineLog.isFilter(_message.MESSAGE_FILTER, MengineLog.LFILTER_EXCEPTION) == true) {
                    level = OpButtonLogLevel.EXCEPTION;
                } else {
                    level = OpButtonLogLevel.ERROR;
                }
                break;
            case MengineLog.LM_WARNING:
                level = OpButtonLogLevel.WARNING;
                break;
            case MengineLog.LM_MESSAGE_RELEASE:
            case MengineLog.LM_MESSAGE:
            case MengineLog.LM_INFO:
                level = OpButtonLogLevel.INFO;
                break;
            case MengineLog.LM_DEBUG:
            case MengineLog.LM_VERBOSE:
                level = OpButtonLogLevel.DEBUG;
                break;
            default:
                return;
        }

        OpButton.log(level, _message.MESSAGE_DATA, _message.MESSAGE_CATEGORY.toString(), _message.MESSAGE_THREAD);
    }

    @Override
    public void onMengineException(@NonNull MengineApplication _application, @NonNull MengineParamLoggerException _exception) {
        MengineTag serviceTag = this.getServiceTag();

        if (_exception.EXCEPTION_CATEGORY.equals(serviceTag) == true) {
            return;
        }

        String message = _exception.EXCEPTION_THROWABLE.getMessage();
        if (message == null) {
            message = _exception.EXCEPTION_THROWABLE.toString();
        }
        OpButton.log(OpButtonLogLevel.EXCEPTION, message, _exception.EXCEPTION_CATEGORY.toString(), _exception.EXCEPTION_THREAD);
    }

    @Override
    public void onOpButtonLoggerMessage(@NonNull OpButtonLogLevel _level, @NonNull String _tag, @NonNull String _message, @Nullable Throwable _throwable) {
        switch (_level) {
            case DEBUG:
                this.logDebug("[%s] %s", _tag, _message);
                break;
            case INFO:
                this.logInfo("[%s] %s", _tag, _message);
                break;
            case WARNING:
                this.logWarning("[%s] %s", _tag, _message);
                break;
            case ERROR:
            case CRITICAL:
                this.logError("[%s] %s", _tag, _message);
                break;
            case EXCEPTION:
                this.logException(_throwable, Map.of("tag", _tag, "message", _message));
                break;
        }
    }
}
