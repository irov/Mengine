package org.Mengine.Plugin.AppLovin.MRECAd;

import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.graphics.Color;

import androidx.annotation.NonNull;
import androidx.annotation.Size;
import androidx.annotation.StringRes;

import com.applovin.mediation.MaxAd;
import com.applovin.mediation.MaxAdFormat;
import com.applovin.mediation.MaxAdRequestListener;
import com.applovin.mediation.MaxAdRevenueListener;
import com.applovin.mediation.MaxAdReviewListener;
import com.applovin.mediation.MaxAdViewAdListener;
import com.applovin.mediation.MaxAdViewConfiguration;
import com.applovin.mediation.MaxError;
import com.applovin.mediation.ads.MaxAdView;
import com.applovin.sdk.AppLovinSdkUtils;

import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineAdService;
import org.Mengine.Base.MengineAnalyticsEventBuilderInterface;
import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineUtils;
import org.Mengine.Plugin.AppLovin.Core.MengineAppLovinBase;
import org.Mengine.Plugin.AppLovin.Core.MengineAppLovinMRECAdInterface;
import org.Mengine.Plugin.AppLovin.Core.MengineAppLovinPluginInterface;

import java.util.Map;

public class MengineAppLovinMRECAd extends MengineAppLovinBase implements MengineAppLovinMRECAdInterface, MaxAdRequestListener, MaxAdViewAdListener, MaxAdRevenueListener, MaxAdReviewListener {
    public static final @StringRes int METADATA_MREC_PLACEMENT = R.string.mengine_applovin_mrec_placement;

    protected final String m_placement;

    protected MaxAdView m_adView;

    protected volatile boolean m_visible = false;
    protected volatile boolean m_loaded = false;

    public MengineAppLovinMRECAd(@NonNull MengineAdService _adService, @NonNull MengineAppLovinPluginInterface _plugin, @NonNull String _adUnitId) throws MengineServiceInvalidInitializeException {
        super(_adService, _plugin, MaxAdFormat.MREC, _adUnitId);

        String MengineAppLovinPlugin_MREC_Placement = _plugin.getResourceString(METADATA_MREC_PLACEMENT);

        m_placement = MengineAppLovinPlugin_MREC_Placement;
    }

    protected MengineAnalyticsEventBuilderInterface buildMRECAdEvent(@Size(min = 1, max = 40) String _event) {
        MengineAnalyticsEventBuilderInterface builder = this.buildAdEvent("mng_applovin_mrec_" + _event)
            .addParameterString("placement", m_placement);

        return builder;
    }

    protected void setMRECState(@NonNull String _state) {
        this.setState("applovin.mrec.state." + m_adUnitId, _state);
    }

    protected AppLovinSdkUtils.Size getMRECSize() {
        AppLovinSdkUtils.Size size = MaxAdFormat.MREC.getSize();

        return size;
    }

    public int getLeftMarginPx() {
        if (m_adView == null) {
            return 0;
        }

        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams)m_adView.getLayoutParams();

        int leftMarginPx = params.leftMargin;

        return leftMarginPx;
    }

    public int getTopMarginPx() {
        if (m_adView == null) {
            return 0;
        }

        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams)m_adView.getLayoutParams();

        int topMarginPx = params.topMargin;

        return topMarginPx;
    }

    public int getWidthPx() {
        MengineApplication application = m_plugin.getMengineApplication();

        AppLovinSdkUtils.Size size = this.getMRECSize();

        int widthDp = size.getWidth();
        int widthPx = AppLovinSdkUtils.dpToPx(application, widthDp);

        return widthPx;
    }

    public int getHeightPx() {
        MengineApplication application = m_plugin.getMengineApplication();

        AppLovinSdkUtils.Size size = this.getMRECSize();

        int heightDp = size.getHeight();
        int heightPx = AppLovinSdkUtils.dpToPx(application, heightDp);

        return heightPx;
    }

    @Override
    public void onActivityCreate(@NonNull MengineActivity _activity) {
        super.onActivityCreate(_activity);

        MaxAdViewConfiguration config = MaxAdViewConfiguration.builder()
            .setAdaptiveType(MaxAdViewConfiguration.AdaptiveType.NONE)
            .build();

        MaxAdView adView = new MaxAdView(m_adUnitId, MaxAdFormat.MREC, config);

        adView.setPlacement(m_placement);

        adView.setListener(this);
        adView.setRequestListener(this);
        adView.setRevenueListener(this);
        adView.setAdReviewListener(this);

        AppLovinSdkUtils.Size size = this.getMRECSize();

        int widthDp = size.getWidth();
        int heightDp = size.getHeight();

        int widthPx = AppLovinSdkUtils.dpToPx(_activity, widthDp);
        int heightPx = AppLovinSdkUtils.dpToPx(_activity, heightDp);

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(widthPx, heightPx);

        adView.setLayoutParams(params);

        adView.setBackgroundColor(Color.TRANSPARENT);

        if (m_visible == false) {
            adView.setVisibility(View.GONE);

            adView.setExtraParameter( "allow_pause_auto_refresh_immediately", "true" );
            adView.stopAutoRefresh();
        } else {
            adView.setVisibility(View.VISIBLE);

            adView.startAutoRefresh();
        }

        ViewGroup viewGroup = _activity.getContentViewGroup();
        viewGroup.addView(adView);

        m_adView = adView;

        this.log("create", Map.of("placement", m_placement, "width", widthDp, "height", heightDp));

        this.setMRECState("init." + m_placement);

        this.firstLoadAd((_mediation, _callback) -> {
            _mediation.loadMediatorMREC(_activity, m_plugin, m_adView, _callback);
        });
    }

    @Override
    public void onActivityDestroy(@NonNull MengineActivity _activity) {
        super.onActivityDestroy(_activity);

        if (m_adView != null) {
            m_adView.setListener(null);
            m_adView.setRequestListener(null);
            m_adView.setRevenueListener(null);
            m_adView.setAdReviewListener(null);

            ViewGroup viewGroup = _activity.getContentViewGroup();
            viewGroup.removeView(m_adView);

            m_adView.destroy();
            m_adView = null;
        }
    }

    @Override
    public void loadAd() {
        if (m_adView == null) {
            return;
        }

        if (m_plugin.hasOption("applovin.mrec.disable") == true || m_plugin.hasOption("applovin.ad.disable") == true) {
            return;
        }

        this.increaseRequestId();

        this.log("loadAd");

        this.buildMRECAdEvent("load")
            .log();

        this.setMRECState("load." + m_placement);

        try {
            m_adView.loadAd();
        } catch (final Exception e) {
            m_plugin.logError("[MREC] loadAd adUnitId: %s exception: %s"
                , m_adUnitId
                , e.getMessage()
            );

            this.buildMRECAdEvent("load_exception")
                .addParameterException("exception", e)
                .log();

            this.setMRECState("load_exception." + m_placement);

            this.retryLoadAd();
        }
    }

    protected void enableAdView(@NonNull MaxAdView _adView) {
        if (_adView.getVisibility() == View.VISIBLE) {
            return;
        }

        if (m_plugin.hasOption("applovin.mrec.disable") == true || m_plugin.hasOption("applovin.ad.disable") == true) {
            return;
        }

        _adView.setVisibility(View.VISIBLE);
        _adView.requestLayout();

        _adView.startAutoRefresh();
    }

    protected void disableAdView(@NonNull MaxAdView _adView) {
        if (_adView.getVisibility() == View.GONE) {
            return;
        }

        if (m_plugin.hasOption("applovin.mrec.disable") == true || m_plugin.hasOption("applovin.ad.disable") == true) {
            return;
        }

        _adView.setVisibility(View.GONE);
        _adView.requestLayout();

        _adView.setExtraParameter( "allow_pause_auto_refresh_immediately", "true" );
        _adView.stopAutoRefresh();
    }

    private void updateVisible() {
        this.log("updateVisible", Map.of("show", m_visible));

        if (m_visible == true) {
            if (m_adView != null) {
                this.enableAdView(m_adView);
            }
        } else {
            if (m_adView != null) {
                this.disableAdView(m_adView);
            }
        }
    }

    public boolean canYouShow() {
        return m_loaded;
    }

    public void show(int _leftMargin, int _topMargin) {
        MengineUtils.performOnMainThread(() -> {
            if (m_visible == true) {
                return;
            }

            m_visible = true;

            FrameLayout.LayoutParams params = (FrameLayout.LayoutParams)m_adView.getLayoutParams();
            params.leftMargin = _leftMargin;
            params.topMargin = _topMargin;

            m_adView.setLayoutParams(params);
            m_adView.requestLayout();

            this.updateVisible();
        });
    }

    public void hide() {
        MengineUtils.performOnMainThread(() -> {
            if (m_visible == false) {
                return;
            }

            m_visible = false;

            this.updateVisible();
        });
    }

    @Override
    public void onAdRequestStarted(@NonNull String _adUnitId) {
        this.increaseRequestId();

        this.log("onAdRequestStarted");

        this.buildMRECAdEvent("request_started")
            .log();

        this.setMRECState("request_started." + m_placement);
    }

    @Override
    public void onAdLoaded(@NonNull MaxAd _ad) {
        m_loaded = true;

        this.logMaxAd("onAdLoaded", _ad);

        this.buildMRECAdEvent("loaded")
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .log();

        m_requestAttempt = 0;

        this.setMRECState("loaded." + m_placement + "." + _ad.getNetworkName());
    }

    @Override
    public void onAdDisplayed(@NonNull MaxAd _ad) {
        this.logMaxAd("onAdDisplayed", _ad);

        this.buildMRECAdEvent("displayed")
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .log();

        this.setMRECState("displayed." + m_placement + "." + _ad.getNetworkName());
    }

    @Override
    public void onAdHidden(@NonNull MaxAd _ad) {
        this.logMaxAd("onAdHidden", _ad);

        this.buildMRECAdEvent("hidden")
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .log();

        this.setMRECState("hidden." + m_placement + "." + _ad.getNetworkName());
    }

    @Override
    public void onAdClicked(@NonNull MaxAd _ad) {
        this.logMaxAd("onAdClicked", _ad);

        this.buildMRECAdEvent("clicked")
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .log();

        this.setMRECState("clicked." + m_placement + "." + _ad.getNetworkName());
    }

    @Override
    public void onAdLoadFailed(@NonNull String _adUnitId, @NonNull MaxError _error) {
        this.logMaxError("onAdLoadFailed", _error);

        int errorCode = _error.getCode();

        this.buildMRECAdEvent("load_failed")
            .addParameterJSON("error", this.getMaxErrorParams(_error))
            .addParameterLong("error_code", errorCode)
            .log();

        m_requestAttempt++;

        this.setMRECState("load_failed." + m_placement + "." + errorCode);
    }

    @Override
    public void onAdDisplayFailed(@NonNull MaxAd _ad, @NonNull MaxError _error) {
        this.logMaxError("onAdDisplayFailed", _error);

        int errorCode = _error.getCode();

        this.buildMRECAdEvent("display_failed")
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .addParameterJSON("error", this.getMaxErrorParams(_error))
            .addParameterLong("error_code", errorCode)
            .log();

        this.setMRECState("display_failed." + m_placement + "." + _ad.getNetworkName() + "." + errorCode);
    }

    @Override
    public void onAdExpanded(@NonNull MaxAd _ad) {
        this.logMaxAd("onAdExpanded", _ad);

        this.buildMRECAdEvent("expanded")
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .log();

        this.setMRECState("expanded." + m_placement + "." + _ad.getNetworkName());
    }

    @Override
    public void onAdCollapsed(@NonNull MaxAd _ad) {
        this.logMaxAd("onAdCollapsed", _ad);

        this.buildMRECAdEvent("collapsed")
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .log();

        this.setMRECState("collapsed." + m_placement + "." + _ad.getNetworkName());
    }

    @Override
    public void onAdRevenuePaid(@NonNull MaxAd _ad) {
        this.logMaxAd("onAdRevenuePaid", _ad);

        this.revenuePaid(_ad);
    }

    @Override
    public void onCreativeIdGenerated(@NonNull String _creativeId, @NonNull MaxAd _ad) {
        //ToDo
    }
}
