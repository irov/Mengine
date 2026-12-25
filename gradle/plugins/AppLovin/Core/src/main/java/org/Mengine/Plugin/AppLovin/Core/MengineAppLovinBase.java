package org.Mengine.Plugin.AppLovin.Core;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Size;

import com.applovin.mediation.MaxAd;
import com.applovin.mediation.MaxAdFormat;
import com.applovin.mediation.MaxAdWaterfallInfo;
import com.applovin.mediation.MaxError;
import com.applovin.mediation.MaxMediatedNetworkInfo;
import com.applovin.mediation.MaxNetworkResponseInfo;
import com.applovin.mediation.MaxReward;
import com.applovin.sdk.AppLovinSdkUtils;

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
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public class MengineAppLovinBase implements MengineAppLovinAdInterface {
    protected final MengineAdService m_adService;
    protected final MengineAppLovinPluginInterface m_plugin;
    protected final MaxAdFormat m_adFormat;

    protected final String m_adUnitId;
    protected final MengineFullscreenAdShow m_fullscreenAdShow;

    protected int m_enumeratorRequest;
    protected int m_requestId;
    protected int m_requestAttempt;
    protected long m_requestTimestamp;

    public MengineAppLovinBase(@NonNull MengineAdService _adService, @NonNull MengineAppLovinPluginInterface _plugin, @NonNull MaxAdFormat _adFormat, @NonNull String _adUnitId) {
        m_adService = _adService;
        m_plugin = _plugin;
        m_adFormat = _adFormat;
        m_adUnitId = _adUnitId;

        MengineAdResponseInterface response = _adService.getAdResponse();
        MengineAdFormat format = MengineAppLovinBase.getAdFormat(_adFormat);
        m_fullscreenAdShow = new MengineFullscreenAdShow(response, MengineAdMediation.ADMEDIATION_APPLOVINMAX, format, _activity -> {
            MengineActivity currentActivity = m_plugin.getMengineActivity();

            if (MengineUtils.isCurrentActivity(_activity, currentActivity) == false) {
                return false;
            }

            return true;
        }, null);

        m_enumeratorRequest = 0;
        m_requestId = 0;
        m_requestAttempt = 0;
        m_requestTimestamp = 0;
    }

    @NonNull
    public MengineAppLovinPluginInterface getPlugin() {
        return m_plugin;
    }

    @Override
    public String getAdUnitId() {
        return m_adUnitId;
    }

    @Override
    public void onActivityCreate(@NonNull MengineActivity _activity) {
        //Empty
    }

    @Override
    public void onActivityDestroy(@NonNull MengineActivity _activity) {
        //Empty
    }

    public void firstLoadAd(@NonNull MengineAppLovinMediationLoadInterface _loadCallback) {
        final List<MengineAppLovinMediationInterface> mediations = m_plugin.getMediations();

        if (mediations.isEmpty() == false) {
            final List<MengineAppLovinMediationInterface> loadMediations = List.copyOf(mediations);

            MengineAppLovinMediationLoadedCallback adLoadCallback = new MengineAppLovinMediationLoadedCallback() {
                @Override
                public void onAdLoaded(MengineAppLovinMediationInterface _mediation) {
                    this.onAdLoadComplete(_mediation);
                }

                @Override
                public void onAdLoadFailed(@NonNull MengineAppLovinMediationInterface _mediation, @NonNull Exception _exception) {
                    this.onAdLoadComplete(_mediation);
                }

                private void onAdLoadComplete(@NonNull MengineAppLovinMediationInterface _mediation) {
                    loadMediations.remove(_mediation);

                    if (loadMediations.isEmpty()) {
                        MengineUtils.performOnMainThread(() -> {
                            MengineAppLovinBase.this.loadAd();
                        });
                    }
                }
            };

            for (MengineAppLovinMediationInterface mediation : mediations) {
                try {
                    _loadCallback.onAdLoad(mediation, adLoadCallback);
                } catch (final MengineServiceInvalidInitializeException e) {
                    m_plugin.logException(e, Map.of());

                    adLoadCallback.onAdLoadFailed(mediation, e);
                }
            }
        } else {
            MengineUtils.performOnMainThread(() -> {
                this.loadAd();
            });
        }
    }

    public void loadAd() {
        // Empty
    }

    protected void retryLoadAd() {
        m_requestAttempt++;

        long duration = (long) Math.pow(2, Math.min(6, m_requestAttempt));
        long delayMillis = TimeUnit.SECONDS.toMillis(duration);

        MengineUtils.performOnMainThreadDelayed(() -> {
            this.loadAd();
        }, delayMillis);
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

    protected String getMAAdParams(@NonNull MaxAd _ad) {
        MaxAdFormat format = _ad.getFormat();
        String formatLabel = format.getLabel();
        AppLovinSdkUtils.Size size = _ad.getSize();
        int sizeWidth = size.getWidth();
        int sizeHeight = size.getHeight();
        List<Integer> dimensions = List.of(sizeWidth, sizeHeight);
        String adUnitId = _ad.getAdUnitId();
        String networkName = _ad.getNetworkName();
        String networkPlacement = _ad.getNetworkPlacement();
        double revenue = _ad.getRevenue();
        String revenuePrecision = _ad.getRevenuePrecision();

        Map<String, Object> params = new HashMap<>();
        params.put("format", formatLabel);
        params.put("size", dimensions);
        params.put("ad_unit_id", adUnitId);
        params.put("network_name", networkName);
        params.put("network_placement", networkPlacement);
        params.put("revenue", revenue);
        params.put("revenue_precision", revenuePrecision);

        String creativeId = _ad.getCreativeId();

        if (creativeId != null) {
            params.put("creative_identifier", creativeId);
        }

        String placement = _ad.getPlacement();

        if (placement != null) {
            params.put("placement", placement);
        }

        String dspName = _ad.getDspName();

        if (dspName != null) {
            params.put("dsp_name", dspName);
        }

        String dspId = _ad.getDspId();

        if (dspId != null) {
            params.put("dsp_id", dspId);
        }

        String json = MengineUtils.jsonStringFromMap(params);

        return json;
    }

    protected String getMaxErrorParams(@NonNull MaxError _error) {
        int code = _error.getCode();
        String message = _error.getMessage();
        int mediatedNetworkErrorCode = _error.getMediatedNetworkErrorCode();
        String mediatedNetworkErrorMessage = _error.getMediatedNetworkErrorMessage();
        long latency = _error.getRequestLatencyMillis();

        Map<String, Object> params = new HashMap<>();
        params.put("code", code);
        params.put("message", message);
        params.put("mediated_network_error_code", mediatedNetworkErrorCode);
        params.put("mediated_network_error_message", mediatedNetworkErrorMessage);
        params.put("latency", latency);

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

        String label = m_adFormat.getLabel();

        sb.append(String.format(Locale.US, "[%s] %s ", label, _callback));

        this.writeParams(sb, _params);
        this.writeBaseInfo(sb);

        sb.setLength(sb.length() - 1); //remove last ' '

        String message = sb.toString();

        m_plugin.logInfo("%s", message);
    }

    protected void logError(String _callback, Exception _e) {
        StringBuilder sb = new StringBuilder(1024);

        String label = m_adFormat.getLabel();

        sb.append(String.format(Locale.US, "[%s] %s exception: %s ", label, _callback, _e.getMessage()));

        this.writeBaseInfo(sb);

        sb.setLength(sb.length() - 1); //remove last ' '

        String message = sb.toString();

        m_plugin.logError("%s", message);
    }

    protected void logMaxAd(String _callback, @NonNull MaxAd _ad) {
        this.logMaxAd(_callback, _ad, null);
    }

    protected void logMaxAd(String _callback, @NonNull MaxAd _ad, Map<String, Object> _params) {
        StringBuilder sb = new StringBuilder(2048);

        String label = m_adFormat.getLabel();

        sb.append(String.format(Locale.US, "[%s] %s ", label, _callback));

        this.writeParams(sb, _params);
        this.writeBaseInfo(sb);
        this.writeMaxAdBaseInfo(sb, _ad);

        MaxAdWaterfallInfo waterfall = _ad.getWaterfall();

        this.writeMaxAdWaterfallInfo(sb, waterfall);

        sb.setLength(sb.length() - 1); //remove last ' '

        String message = sb.toString();

        m_plugin.logInfo("%s", message);
    }

    protected void logMaxAdReward(String _callback, @NonNull MaxAd _ad, MaxReward _reward) {
        this.logMaxAdReward(_callback, _ad, _reward, null);
    }

    protected void logMaxAdReward(String _callback, @NonNull MaxAd _ad, MaxReward _reward, Map<String, Object> _params) {
        StringBuilder sb = new StringBuilder(2048);

        String label = m_adFormat.getLabel();

        sb.append(String.format(Locale.US, "[%s] %s ", label, _callback));

        this.writeParams(sb, _params);
        this.writeBaseInfo(sb);
        this.writeMaxAdBaseInfo(sb, _ad);

        MaxAdWaterfallInfo waterfall = _ad.getWaterfall();

        this.writeBaseInfo(sb);
        this.writeMaxAdWaterfallInfo(sb, waterfall);
        this.writeMaxReward(sb, _reward);

        sb.setLength(sb.length() - 1); //remove last ' '

        String message = sb.toString();

        m_plugin.logInfo("%s", message);
    }

    protected void logMaxError(String _callback, @NonNull MaxError _error) {
        this.logMaxError(_callback, _error, null);
    }

    protected void logMaxError(String _callback, @NonNull MaxError _error, Map<String, Object> _params) {
        StringBuilder sb = new StringBuilder(1024);

        String label = m_adFormat.getLabel();

        sb.append(String.format(Locale.US, "[%s] %s ", label, _callback));

        this.writeParams(sb, _params);
        this.writeBaseInfo(sb);

        int errorCode = _error.getCode();
        String errorMessage = _error.getMessage();
        int mediatedNetworkErrorCode = _error.getMediatedNetworkErrorCode();
        String mediatedNetworkErrorMessage = _error.getMediatedNetworkErrorMessage();

        sb.append(String.format(Locale.US, "MaxError: code: %d message: %s ", errorCode, errorMessage));
        sb.append(String.format(Locale.US, "MediatedNetwork: code: %d message: %s ", mediatedNetworkErrorCode, mediatedNetworkErrorMessage));

        MaxAdWaterfallInfo waterfall = _error.getWaterfall();

        this.writeMaxAdWaterfallInfo(sb, waterfall);

        sb.setLength(sb.length() - 1); //remove last ' '

        String message = sb.toString();

        m_plugin.logInfo("%s", message);
    }

    protected void writeParams(StringBuilder _sb, Map<String, Object> _params) {
        if (_params == null) {
            return;
        }

        _sb.append(String.format(Locale.US, "%s ", _params));
    }

    protected void writeBaseInfo(StringBuilder _sb) {
        long requestTime = this.getRequestTime();

        _sb.append(String.format(Locale.US, "AdUnitId: %s ", m_adUnitId));
        _sb.append(String.format(Locale.US, "RequestId: %d ", m_requestId));
        _sb.append(String.format(Locale.US, "RequestTime: %d ", requestTime));
        _sb.append(String.format(Locale.US, "RetryAttempt: %d ", m_requestAttempt));
    }

    protected void writeMaxAdBaseInfo(StringBuilder _sb, @NonNull MaxAd _ad) {
        _sb.append("{Ad} -> ");

        MaxAdFormat format = _ad.getFormat();
        String formatLabel = format.getLabel();
        _sb.append(String.format(Locale.US, "Format: %s ", formatLabel));

        AppLovinSdkUtils.Size size = _ad.getSize();
        int sizeWidth = size.getWidth();
        int sizeHeight = size.getHeight();
        _sb.append(String.format(Locale.US, "Size: %d x %d ", sizeWidth, sizeHeight));

        String networkName = _ad.getNetworkName();
        _sb.append(String.format(Locale.US, "NetworkName: %s ", networkName));

        String networkPlacement = _ad.getNetworkPlacement();
        _sb.append(String.format(Locale.US, "NetworkPlacement: %s ", networkPlacement));

        String placement = _ad.getPlacement();
        _sb.append(String.format(Locale.US, "Placement: %s ", placement));

        double revenue = _ad.getRevenue();
        _sb.append(String.format(Locale.US, "Revenue: %f ", revenue));

        String revenuePrecision = _ad.getRevenuePrecision();
        _sb.append(String.format(Locale.US, "RevenuePrecision: %s ", revenuePrecision));

        long requestLatencyMillis = _ad.getRequestLatencyMillis();
        _sb.append(String.format(Locale.US, "RequestLatencyMillis: %d ", requestLatencyMillis));
    }

    protected void writeMaxAdWaterfallInfo(StringBuilder _sb, MaxAdWaterfallInfo _waterfall) {
        if (_waterfall == null) {
            return;
        }

        String waterfallName = _waterfall.getName();
        String waterfallTestName = _waterfall.getTestName();
        long waterfallLatencyMillis = _waterfall.getLatencyMillis();

        _sb.append("{Waterfall} -> ");
        _sb.append(String.format(Locale.US, "Name: %s ", waterfallName));
        _sb.append(String.format(Locale.US, "TestName: %s ", waterfallTestName));
        _sb.append(String.format(Locale.US, "Latency: %d ", waterfallLatencyMillis));

        List<MaxNetworkResponseInfo> responses = _waterfall.getNetworkResponses();

        for (MaxNetworkResponseInfo networkResponse : responses) {
            this.writeMaxNetworkResponseInfo(_sb, networkResponse);
        }
    }

    protected void writeMaxReward(StringBuilder _sb, MaxReward _reward) {
        if (_reward == null) {
            return;
        }

        String label = _reward.getLabel();
        int amount = _reward.getAmount();

        _sb.append("{Reward} -> ");
        _sb.append(String.format(Locale.US, "Label: %s Amount: %d ", label, amount));
    }

    protected void writeMaxNetworkResponseInfo(StringBuilder _sb, MaxNetworkResponseInfo _networkResponse) {
        if (_networkResponse == null) {
            return;
        }

        MaxMediatedNetworkInfo responseMediatedNetwork = _networkResponse.getMediatedNetwork();
        MaxNetworkResponseInfo.AdLoadState responseAdLoadState = _networkResponse.getAdLoadState();
        long responseLatencyMillis = _networkResponse.getLatencyMillis();
        Bundle responseCredentials = _networkResponse.getCredentials();

        _sb.append("{NetworkResponse} -> ");
        _sb.append(String.format(Locale.US, "MediatedNetwork: %s ", responseMediatedNetwork));
        _sb.append(String.format(Locale.US, "AdLoadState: %s ", responseAdLoadState));
        _sb.append(String.format(Locale.US, "LatencyMillis: %d ", responseLatencyMillis));
        _sb.append(String.format(Locale.US, "Credentials: %s ", responseCredentials));

        MaxError error = _networkResponse.getError();

        if (error != null) {
            _sb.append(String.format(Locale.US, "Error: %s ", error));
        }
    }

    private static MengineAdFormat getAdFormat(MaxAdFormat _format) {
        if (_format == MaxAdFormat.BANNER) {
            return MengineAdFormat.ADFORMAT_BANNER;
        } else if (_format == MaxAdFormat.MREC) {
            return MengineAdFormat.ADFORMAT_MREC;
        } else if (_format == MaxAdFormat.LEADER) {
            return MengineAdFormat.ADFORMAT_LEADER;
        } else if (_format == MaxAdFormat.INTERSTITIAL) {
            return MengineAdFormat.ADFORMAT_INTERSTITIAL;
        } else if (_format == MaxAdFormat.APP_OPEN) {
            return MengineAdFormat.ADFORMAT_APPOPEN;
        } else if (_format == MaxAdFormat.REWARDED) {
            return MengineAdFormat.ADFORMAT_REWARDED;
        } else if (_format == MaxAdFormat.NATIVE) {
            return MengineAdFormat.ADFORMAT_NATIVE;
        }

        return MengineAdFormat.ADFORMAT_UNKNOWN;
    }

    protected void revenuePaid(MaxAd _ad) {
        MengineAdMediation mediation = MengineAdMediation.ADMEDIATION_APPLOVINMAX;
        String networkName = _ad.getNetworkName();
        MaxAdFormat format = _ad.getFormat();
        MengineAdFormat adFormat = MengineAppLovinBase.getAdFormat(format);
        String adUnitId = _ad.getAdUnitId();
        String placement = _ad.getPlacement();
        double revenueValue = _ad.getRevenue();
        String revenuePrecision = _ad.getRevenuePrecision();

        MengineParamAdRevenue revenue = new MengineParamAdRevenue();
        revenue.ADREVENUE_MEDIATION = mediation;
        revenue.ADREVENUE_FORMAT = adFormat;
        revenue.ADREVENUE_ADUNITID = adUnitId;
        revenue.ADREVENUE_PLACEMENT = placement;
        revenue.ADREVENUE_NETWORK = networkName;
        revenue.ADREVENUE_REVENUE_PRECISION = revenuePrecision;
        revenue.ADREVENUE_REVENUE_VALUE = revenueValue;
        revenue.ADREVENUE_REVENUE_CURRENCY = "USD";

        MengineFragmentAdRevenue.INSTANCE.adRevenue(revenue);

        MengineAdResponseInterface adResponse = m_adService.getAdResponse();

        adResponse.onAdRevenuePaid(mediation, adFormat, placement, revenueValue);
    }

    protected void invalidInitialize(String _format, Object ... _args) throws MengineServiceInvalidInitializeException {
        String serviceName = m_plugin.getServiceName();

        this.setState("invalid.service", serviceName);

        String message = MengineLog.buildTotalMsg(_format, _args);

        throw new MengineServiceInvalidInitializeException(message);
    }
}
