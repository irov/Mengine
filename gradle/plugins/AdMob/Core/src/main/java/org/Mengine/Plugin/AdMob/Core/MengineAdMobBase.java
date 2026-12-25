package org.Mengine.Plugin.AdMob.Core;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Size;

import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError;
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError;
import com.google.android.libraries.ads.mobile.sdk.common.MediationAdError;
import com.google.android.libraries.ads.mobile.sdk.common.ResponseInfo;

import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineAdFormat;
import org.Mengine.Base.MengineAdMediation;
import org.Mengine.Base.MengineAdResponseInterface;
import org.Mengine.Base.MengineAdService;
import org.Mengine.Base.MengineAnalyticsEventBuilderInterface;
import org.Mengine.Base.MengineFragmentAdRevenue;
import org.Mengine.Base.MengineFullscreenAdShow;
import org.Mengine.Base.MengineLog;
import org.Mengine.Base.MengineParamAdRevenue;
import org.Mengine.Base.MengineParamTransparencyConsent;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineUtils;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public abstract class MengineAdMobBase implements MengineAdMobAdInterface {
    protected final MengineAdService m_adService;
    protected final MengineAdMobPluginInterface m_plugin;
    protected final MengineAdFormat m_adFormat;

    protected final String m_adUnitId;
    protected final MengineFullscreenAdShow m_fullscreenAdShow;

    private boolean m_loadPending;
    private Handler m_retryHandler;
    private Map<Runnable, Handler> m_mainThreadTasks;

    protected int m_enumeratorRequest;
    protected volatile int m_requestId;
    protected volatile int m_requestAttempt;
    protected volatile long m_requestTimestamp;

    public MengineAdMobBase(@NonNull MengineAdService _adService, @NonNull MengineAdMobPluginInterface _plugin, @NonNull MengineAdFormat _adFormat, @NonNull String _adUnitId) {
        m_adService = _adService;
        m_plugin = _plugin;
        m_adFormat = _adFormat;
        m_adUnitId = _adUnitId;

        MengineAdResponseInterface response = _adService.getAdResponse();
        m_fullscreenAdShow = new MengineFullscreenAdShow(response, MengineAdMediation.ADMEDIATION_ADMOB, _adFormat, _activity -> {
            if (m_mainThreadTasks == null) {
                return false;
            }

            MengineActivity currentActivity = m_plugin.getMengineActivity();

            if (MengineUtils.isCurrentActivity(_activity, currentActivity) == false) {
                return false;
            }

            if (this.canRequestAds() == false) {
                return false;
            }

            return true;
        }, this::performOnMainThread);

        m_enumeratorRequest = 0;
        m_requestId = 0;
        m_requestAttempt = 0;
        m_requestTimestamp = 0;
    }

    @NonNull
    public MengineAdMobPluginInterface getPlugin() {
        return m_plugin;
    }

    @Override
    public String getAdUnitId() {
        return m_adUnitId;
    }

    @Override
    public void onActivityCreate(@NonNull MengineActivity _activity) {
        synchronized (m_fullscreenAdShow) {
            m_mainThreadTasks = new HashMap<>();
        }
    }

    @Override
    public void onActivityDestroy(@NonNull MengineActivity _activity) {
        synchronized (m_fullscreenAdShow) {
            if (m_mainThreadTasks != null) {
                for (Handler handler : m_mainThreadTasks.values()) {
                    handler.removeCallbacksAndMessages(null);
                }

                m_mainThreadTasks = null;
            }
        }

        if (m_retryHandler != null) {
            m_retryHandler.removeCallbacksAndMessages(null);
            m_retryHandler = null;
        }
    }

    protected boolean canRequestAds() {
        MengineParamTransparencyConsent consent = m_plugin.getMengineApplication().getTransparencyConsent();

        if (consent.canRequestAds() == false) {
            return false;
        }

        return true;
    }

    @Override
    public final void loadAd() {
        if (this.canRequestAds() == false) {
            m_loadPending = true;

            return;
        }

        m_loadPending = false;
        this.requestAd();
    }

    protected abstract void requestAd();

    @Override
    public void onConsentChanged() {
        if (m_loadPending == true) {
            this.loadAd();
        }
    }

    protected boolean performOnMainThread(@NonNull Runnable _runnable) {
        synchronized (m_fullscreenAdShow) {
            if (m_mainThreadTasks == null) {
                return false;
            }

            if (Looper.myLooper() != Looper.getMainLooper()) {
                Runnable task = new Runnable() {
                    @Override
                    public void run() {
                        synchronized (m_fullscreenAdShow) {
                            if (m_mainThreadTasks == null) {
                                return;
                            }

                            m_mainThreadTasks.remove(this);
                        }

                        _runnable.run();
                    }
                };

                Handler handler = MengineUtils.performOnMainThread(task);

                if (handler == null) {
                    return false;
                }

                m_mainThreadTasks.put(task, handler);

                return true;
            }
        }

        _runnable.run();

        return true;
    }

    protected void retryLoadAd() {
        this.performOnMainThread(() -> {
            MengineActivity activity = m_plugin.getMengineActivity();

            if (activity == null) {
                return;
            }

            if (m_retryHandler != null) {
                m_retryHandler.removeCallbacksAndMessages(null);
                m_retryHandler = null;
            }

            m_requestAttempt++;

            long duration = (long)Math.pow(2, Math.min(6, m_requestAttempt));
            long delayMillis = TimeUnit.SECONDS.toMillis(duration);

            m_retryHandler = MengineUtils.performOnMainThreadDelayed(() -> {
                m_retryHandler = null;

                if (MengineUtils.isCurrentActivity(activity, m_plugin.getMengineActivity()) == false) {
                    return;
                }

                this.loadAd();
            }, delayMillis);
        });
    }

    protected int increaseRequestId() {
        m_requestId = m_enumeratorRequest++;
        m_requestTimestamp = MengineUtils.getTimestamp();

        return m_requestId;
    }

    protected long getRequestTime() {
        long timestamp = MengineUtils.getTimestamp();
        long requestTime = timestamp - m_requestTimestamp;

        return requestTime;
    }

    protected String getAdErrorParams(@NonNull FullScreenContentError _error) {
        int code = _error.getCode().getValue();
        String message = _error.getMessage();

        Map<String, Object> params = new HashMap<>();
        params.put("code", code);
        params.put("message", message);

        MediationAdError mediationAdError = _error.getMediationAdError();

        if (mediationAdError != null) {
            String domain = mediationAdError.getDomain();

            params.put("domain", domain);
        }

        String json = MengineUtils.jsonStringFromMap(params);

        return json;
    }

    protected String getLoadAdErrorParams(@NonNull LoadAdError _error) {
        int code = _error.getCode().getValue();
        String message = _error.getMessage();

        Map<String, Object> params = new HashMap<>();
        params.put("code", code);
        params.put("message", message);

        ResponseInfo responseInfo = _error.getResponseInfo();

        if (responseInfo != null) {
            String responseId = responseInfo.getResponseId();

            if (responseId != null) {
                params.put("response_id", responseId);
            }
        }

        String json = MengineUtils.jsonStringFromMap(params);

        return json;
    }

    protected void setState(@NonNull @Size(min = 1L, max = 1024L) String _name, Object _value) {
        m_plugin.setState(_name, _value);
    }

    protected MengineAnalyticsEventBuilderInterface buildAdEvent(@Size(min = 1, max = 40) String _name) {
        long requestTime = this.getRequestTime();

        MengineAnalyticsEventBuilderInterface eventBuilder = m_plugin.buildEvent(_name);

        eventBuilder.addParameterString("ad_unit_id", m_adUnitId);
        eventBuilder.addParameterLong("request_id", m_requestId);
        eventBuilder.addParameterLong("request_time", requestTime);
        eventBuilder.addParameterLong("request_attempt", m_requestAttempt);

        return eventBuilder;
    }

    protected void log(String _callback) {
        this.log(_callback, null);
    }

    protected void log(String _callback, Map<String, Object> _params) {
        StringBuilder sb = new StringBuilder(512);

        this.writeCallback(sb, _callback);
        this.writeParams(sb, _params);
        this.writeBaseInfo(sb);

        sb.setLength(sb.length() - 1); //remove last ' '

        String message = sb.toString();

        m_plugin.logDebug("%s", message);
    }

    protected void logError(String _callback, Exception _e) {
        StringBuilder sb = new StringBuilder(1024);

        this.writeCallback(sb, _callback);
        this.writeBaseInfo(sb);

        sb.append(String.format(Locale.US, "Exception: %s ", _e.getMessage()));

        sb.setLength(sb.length() - 1); //remove last ' '

        String message = sb.toString();

        m_plugin.logError("%s", message);
    }

    protected void logAdError(String _callback, @NonNull FullScreenContentError _error) {
        StringBuilder sb = new StringBuilder(1024);

        this.writeCallback(sb, _callback);
        this.writeBaseInfo(sb);

        int errorCode = _error.getCode().getValue();
        String errorMessage = _error.getMessage();

        sb.append(String.format(Locale.US, "AdError: code: %d message: %s ", errorCode, errorMessage));

        MediationAdError mediationAdError = _error.getMediationAdError();
        if (mediationAdError != null) {
            String errorDomain = mediationAdError.getDomain();
            sb.append(String.format(Locale.US, "domain: %s ", errorDomain));
        }

        sb.setLength(sb.length() - 1); //remove last ' '

        String message = sb.toString();

        m_plugin.logDebug("%s", message);
    }

    protected void logLoadAdError(String _callback, @NonNull LoadAdError _error) {
        StringBuilder sb = new StringBuilder(1024);

        this.writeCallback(sb, _callback);
        this.writeBaseInfo(sb);

        int errorCode = _error.getCode().getValue();
        String errorMessage = _error.getMessage();

        sb.append(String.format(Locale.US, "LoadAdError: code: %d message: %s ", errorCode, errorMessage));

        sb.setLength(sb.length() - 1); //remove last ' '

        String message = sb.toString();

        m_plugin.logDebug("%s", message);
    }

    protected void writeParams(StringBuilder _sb, Map<String, Object> _params) {
        if (_params == null) {
            return;
        }

        _sb.append(String.format(Locale.US, "%s ", _params));
    }

    protected void writeCallback(StringBuilder _sb, String _callback)
    {
        String label = m_adFormat.getName();

        _sb.append(String.format(Locale.US, "[%s] %s ", label, _callback));
    }

    protected void writeBaseInfo(StringBuilder _sb) {
        long requestTime = this.getRequestTime();

        _sb.append(String.format(Locale.US, "AdUnitId: %s ", m_adUnitId));
        _sb.append(String.format(Locale.US, "RequestId: %d ", m_requestId));
        _sb.append(String.format(Locale.US, "RequestTime: %d ", requestTime));
        _sb.append(String.format(Locale.US, "RetryAttempt: %d ", m_requestAttempt));
    }

    protected void revenuePaid(@NonNull MengineAdFormat _adFormat, @NonNull String _placement, double _revenueValue) {
        MengineAdMediation mediation = MengineAdMediation.ADMEDIATION_ADMOB;
        String networkName = "AdMob";
        String adUnitId = m_adUnitId;

        MengineParamAdRevenue revenue = new MengineParamAdRevenue();
        revenue.ADREVENUE_MEDIATION = mediation;
        revenue.ADREVENUE_FORMAT = _adFormat;
        revenue.ADREVENUE_ADUNITID = adUnitId;
        revenue.ADREVENUE_PLACEMENT = _placement;
        revenue.ADREVENUE_NETWORK = networkName;
        revenue.ADREVENUE_REVENUE_PRECISION = "publisher_defined";
        revenue.ADREVENUE_REVENUE_VALUE = _revenueValue;
        revenue.ADREVENUE_REVENUE_CURRENCY = "USD";

        MengineFragmentAdRevenue.INSTANCE.adRevenue(revenue);

        MengineAdResponseInterface adResponse = m_adService.getAdResponse();

        adResponse.onAdRevenuePaid(mediation, _adFormat, _placement, _revenueValue);
    }

    protected void invalidInitialize(String _format, Object ... _args) throws MengineServiceInvalidInitializeException {
        String serviceName = m_plugin.getServiceName();

        this.setState("invalid.service", serviceName);

        String message = MengineLog.buildTotalMsg(_format, _args);

        throw new MengineServiceInvalidInitializeException(message);
    }
}
