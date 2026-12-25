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

    public MengineAdMobBase(@NonNull MengineAdService adService, @NonNull MengineAdMobPluginInterface plugin, @NonNull MengineAdFormat adFormat, @NonNull String adUnitId) {
        m_adService = adService;
        m_plugin = plugin;
        m_adFormat = adFormat;
        m_adUnitId = adUnitId;

        MengineAdResponseInterface response = adService.getAdResponse();
        m_fullscreenAdShow = new MengineFullscreenAdShow(response, MengineAdMediation.ADMEDIATION_ADMOB, adFormat, activity -> {
            if (m_mainThreadTasks == null) {
                return false;
            }

            MengineActivity currentActivity = m_plugin.getMengineActivity();

            if (MengineUtils.isCurrentActivity(activity, currentActivity) == false) {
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
    public void onActivityCreate(@NonNull MengineActivity activity) {
        synchronized (m_fullscreenAdShow) {
            m_mainThreadTasks = new HashMap<>();
        }
    }

    @Override
    public void onActivityDestroy(@NonNull MengineActivity activity) {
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

    protected boolean performOnMainThread(@NonNull Runnable runnable) {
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

                        runnable.run();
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

        runnable.run();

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

    protected String getAdErrorParams(@NonNull FullScreenContentError error) {
        int code = error.getCode().getValue();
        String message = error.getMessage();

        Map<String, Object> params = new HashMap<>();
        params.put("code", code);
        params.put("message", message);

        MediationAdError mediationAdError = error.getMediationAdError();

        if (mediationAdError != null) {
            String domain = mediationAdError.getDomain();

            params.put("domain", domain);
        }

        String json = MengineUtils.jsonStringFromMap(params);

        return json;
    }

    protected String getLoadAdErrorParams(@NonNull LoadAdError error) {
        int code = error.getCode().getValue();
        String message = error.getMessage();

        Map<String, Object> params = new HashMap<>();
        params.put("code", code);
        params.put("message", message);

        ResponseInfo responseInfo = error.getResponseInfo();

        if (responseInfo != null) {
            String responseId = responseInfo.getResponseId();

            if (responseId != null) {
                params.put("response_id", responseId);
            }
        }

        String json = MengineUtils.jsonStringFromMap(params);

        return json;
    }

    protected void setState(@NonNull @Size(min = 1L, max = 1024L) String name, Object value) {
        m_plugin.setState(name, value);
    }

    protected MengineAnalyticsEventBuilderInterface buildAdEvent(@Size(min = 1, max = 40) String name) {
        long requestTime = this.getRequestTime();

        MengineAnalyticsEventBuilderInterface eventBuilder = m_plugin.buildEvent(name);

        eventBuilder.addParameterString("ad_unit_id", m_adUnitId);
        eventBuilder.addParameterLong("request_id", m_requestId);
        eventBuilder.addParameterLong("request_time", requestTime);
        eventBuilder.addParameterLong("request_attempt", m_requestAttempt);

        return eventBuilder;
    }

    protected void log(String callback) {
        this.log(callback, null);
    }

    protected void log(String callback, Map<String, Object> params) {
        StringBuilder sb = new StringBuilder(512);

        this.writeCallback(sb, callback);
        this.writeParams(sb, params);
        this.writeBaseInfo(sb);

        sb.setLength(sb.length() - 1); //remove last ' '

        String message = sb.toString();

        m_plugin.logDebug("%s", message);
    }

    protected void logError(String callback, Exception e) {
        StringBuilder sb = new StringBuilder(1024);

        this.writeCallback(sb, callback);
        this.writeBaseInfo(sb);

        sb.append(String.format(Locale.US, "Exception: %s ", e.getMessage()));

        sb.setLength(sb.length() - 1); //remove last ' '

        String message = sb.toString();

        m_plugin.logError("%s", message);
    }

    protected void logAdError(String callback, @NonNull FullScreenContentError error) {
        StringBuilder sb = new StringBuilder(1024);

        this.writeCallback(sb, callback);
        this.writeBaseInfo(sb);

        int errorCode = error.getCode().getValue();
        String errorMessage = error.getMessage();

        sb.append(String.format(Locale.US, "AdError: code: %d message: %s ", errorCode, errorMessage));

        MediationAdError mediationAdError = error.getMediationAdError();
        if (mediationAdError != null) {
            String errorDomain = mediationAdError.getDomain();
            sb.append(String.format(Locale.US, "domain: %s ", errorDomain));
        }

        sb.setLength(sb.length() - 1); //remove last ' '

        String message = sb.toString();

        m_plugin.logDebug("%s", message);
    }

    protected void logLoadAdError(String callback, @NonNull LoadAdError error) {
        StringBuilder sb = new StringBuilder(1024);

        this.writeCallback(sb, callback);
        this.writeBaseInfo(sb);

        int errorCode = error.getCode().getValue();
        String errorMessage = error.getMessage();

        sb.append(String.format(Locale.US, "LoadAdError: code: %d message: %s ", errorCode, errorMessage));

        sb.setLength(sb.length() - 1); //remove last ' '

        String message = sb.toString();

        m_plugin.logDebug("%s", message);
    }

    protected void writeParams(StringBuilder sb, Map<String, Object> params) {
        if (params == null) {
            return;
        }

        sb.append(String.format(Locale.US, "%s ", params));
    }

    protected void writeCallback(StringBuilder sb, String callback)
    {
        String label = m_adFormat.getName();

        sb.append(String.format(Locale.US, "[%s] %s ", label, callback));
    }

    protected void writeBaseInfo(StringBuilder sb) {
        long requestTime = this.getRequestTime();

        sb.append(String.format(Locale.US, "AdUnitId: %s ", m_adUnitId));
        sb.append(String.format(Locale.US, "RequestId: %d ", m_requestId));
        sb.append(String.format(Locale.US, "RequestTime: %d ", requestTime));
        sb.append(String.format(Locale.US, "RetryAttempt: %d ", m_requestAttempt));
    }

    protected void revenuePaid(@NonNull MengineAdFormat adFormat, @NonNull String placement, double revenueValue) {
        MengineAdMediation mediation = MengineAdMediation.ADMEDIATION_ADMOB;
        String networkName = "AdMob";
        String adUnitId = m_adUnitId;

        MengineParamAdRevenue revenue = new MengineParamAdRevenue();
        revenue.ADREVENUE_MEDIATION = mediation;
        revenue.ADREVENUE_FORMAT = adFormat;
        revenue.ADREVENUE_ADUNITID = adUnitId;
        revenue.ADREVENUE_PLACEMENT = placement;
        revenue.ADREVENUE_NETWORK = networkName;
        revenue.ADREVENUE_REVENUE_PRECISION = "publisher_defined";
        revenue.ADREVENUE_REVENUE_VALUE = revenueValue;
        revenue.ADREVENUE_REVENUE_CURRENCY = "USD";

        MengineFragmentAdRevenue.INSTANCE.adRevenue(revenue);

        MengineAdResponseInterface adResponse = m_adService.getAdResponse();

        adResponse.onAdRevenuePaid(mediation, adFormat, placement, revenueValue);
    }

    protected void invalidInitialize(String format, Object ... args) throws MengineServiceInvalidInitializeException {
        String serviceName = m_plugin.getServiceName();

        this.setState("invalid.service", serviceName);

        String message = MengineLog.buildTotalMsg(format, args);

        throw new MengineServiceInvalidInitializeException(message);
    }
}
