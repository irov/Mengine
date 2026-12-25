package org.Mengine.Plugin.AppLovin.BannerAd;

import android.view.View;
import android.view.ViewGroup;
import android.widget.RelativeLayout;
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
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineUtils;
import org.Mengine.Plugin.AppLovin.Core.MengineAppLovinBannerAdInterface;
import org.Mengine.Plugin.AppLovin.Core.MengineAppLovinBase;
import org.Mengine.Plugin.AppLovin.Core.MengineAppLovinNonetBannersInterface;
import org.Mengine.Plugin.AppLovin.Core.MengineAppLovinPluginInterface;

import java.util.Map;

public class MengineAppLovinBannerAd extends MengineAppLovinBase implements MengineAppLovinBannerAdInterface, MaxAdRequestListener, MaxAdViewAdListener, MaxAdRevenueListener, MaxAdReviewListener {
    public static final @StringRes int METADATA_BANNER_PLACEMENT = R.string.mengine_applovin_banner_placement;

    protected final String m_placement;

    protected MaxAdView m_adView;

    protected volatile boolean m_visible = false;
    protected volatile boolean m_loaded = false;

    public MengineAppLovinBannerAd(@NonNull MengineAdService _adService, @NonNull MengineAppLovinPluginInterface _plugin, @NonNull String _adUnitId) throws MengineServiceInvalidInitializeException {
        super(_adService, _plugin, MaxAdFormat.BANNER, _adUnitId);

        String MengineAppLovinPlugin_Banner_Placement = _plugin.getResourceString(METADATA_BANNER_PLACEMENT);

        m_placement = MengineAppLovinPlugin_Banner_Placement;
    }

    public MengineAppLovinBannerAd(@NonNull MengineAdService _adService, @NonNull MengineAppLovinPluginInterface _plugin, @NonNull String _adUnitId, @NonNull String _placement) {
        super(_adService, _plugin, MaxAdFormat.BANNER, _adUnitId);

        m_placement = _placement;
    }

    protected AppLovinSdkUtils.Size getBannerSize(@NonNull MengineActivity _activity) {
        AppLovinSdkUtils.Size size = MaxAdFormat.BANNER.getAdaptiveSize(_activity);

        return size;
    }

    protected MengineAnalyticsEventBuilderInterface buildBannerAdEvent(@Size(min = 1, max = 40) String _event) {
        MengineAnalyticsEventBuilderInterface builder = this.buildAdEvent("mng_applovin_banner_" + _event)
            .addParameterString("placement", m_placement);

        return builder;
    }

    protected void setBannerState(@NonNull String _state) {
        this.setState("applovin.banner.state." + m_adUnitId, _state);
    }

    public int getWidthPx() {
        MengineActivity activity = m_plugin.getMengineActivity();

        if (activity == null) {
            return 0;
        }

        AppLovinSdkUtils.Size size = this.getBannerSize(activity);

        int widthDp = size.getWidth();
        int widthPx = AppLovinSdkUtils.dpToPx(activity, widthDp);

        return widthPx;
    }

    public int getHeightPx() {
        MengineActivity activity = m_plugin.getMengineActivity();

        if (activity == null) {
            return 0;
        }

        AppLovinSdkUtils.Size size = this.getBannerSize(activity);

        int heightDp = size.getHeight();
        int heightPx = AppLovinSdkUtils.dpToPx(activity, heightDp);

        return heightPx;
    }

    @Override
    public void onActivityCreate(@NonNull MengineActivity _activity) {
        super.onActivityCreate(_activity);

        MaxAdViewConfiguration adConfig = MaxAdViewConfiguration.builder()
                .setAdaptiveType(MaxAdViewConfiguration.AdaptiveType.ANCHORED)
                .build();

        MaxAdView adView = new MaxAdView(m_adUnitId, MaxAdFormat.BANNER, adConfig);

        adView.setPlacement(m_placement);

        adView.setListener(this);
        adView.setRequestListener(this);
        adView.setRevenueListener(this);
        adView.setAdReviewListener(this);

        AppLovinSdkUtils.Size size = this.getBannerSize(_activity);

        int widthDp = size.getWidth();
        int heightDp = size.getHeight();

        int widthPx = AppLovinSdkUtils.dpToPx(_activity, widthDp);
        int heightPx = AppLovinSdkUtils.dpToPx(_activity, heightDp);

        RelativeLayout.LayoutParams params = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx);
        if (m_placement.equals("topper") == true) {
            params.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        } else {
            params.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
        }

        adView.setLayoutParams(params);

        adView.setVisibility(View.GONE);
        adView.setBackgroundColor(Color.TRANSPARENT);

        m_adView = adView;

        this.log("create", Map.of("placement", m_placement, "width", widthDp, "height", heightDp));

        this.setBannerState("init." + m_placement);

        this.firstLoadAd((_mediation, _callback) -> {
            _mediation.loadMediatorBanner(_activity, m_plugin, m_adView, _callback);
        });

        ViewGroup viewGroup = _activity.getContentViewGroup();

        viewGroup.addView(m_adView);
    }

    @Override
    public void onActivityDestroy(@NonNull MengineActivity _activity) {
        super.onActivityDestroy(_activity);

        m_loaded = false;
        m_visible = false;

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

        if (m_plugin.hasOption("applovin.banner.disable") == true || m_plugin.hasOption("applovin.ad.disable") == true) {
            return;
        }

        this.increaseRequestId();

        this.log("loadAd");

        this.buildBannerAdEvent("load")
            .log();

        this.setBannerState("load");

        try {
            m_adView.loadAd();
        } catch (final Exception e) {
            m_plugin.logError("[Banner] loadAd adUnitId: %s exception: %s"
                , m_adUnitId
                , e.getMessage()
            );

            this.buildBannerAdEvent("load_exception")
                .addParameterException("exception", e)
                .log();

            this.setBannerState("load_exception");

            this.retryLoadAd();
        }
    }

    protected void enableAdView(@NonNull MaxAdView _adView) {
        if (_adView.getVisibility() == View.VISIBLE) {
            return;
        }

        if (m_plugin.hasOption("applovin.banner.disable") == true || m_plugin.hasOption("applovin.ad.disable") == true) {
            return;
        }

        m_plugin.logInfo("[Banner] show adView: %s", m_adUnitId);

        _adView.setVisibility(View.VISIBLE);
        _adView.requestLayout();

        _adView.startAutoRefresh();
    }

    protected void disableAdView(@NonNull MaxAdView _adView) {
        if (_adView.getVisibility() == View.GONE) {
            return;
        }

        if (m_plugin.hasOption("applovin.banner.disable") == true || m_plugin.hasOption("applovin.ad.disable") == true) {
            return;
        }

        m_plugin.logInfo("[Banner] hide adView: %s", m_adUnitId);

        _adView.setVisibility(View.GONE);
        _adView.requestLayout();

        _adView.setExtraParameter( "allow_pause_auto_refresh_immediately", "true" );
        _adView.stopAutoRefresh();
    }

    private MengineAppLovinNonetBannersInterface getNonetBanners() {
        if (m_placement.equals("topper") == true) {
            return null;
        }

        MengineAppLovinNonetBannersInterface nonetBanners = m_plugin.getNonetBanners();

        return nonetBanners;
    }

    private void updateVisible() {
        this.log("updateVisible", Map.of("show", m_visible));

        MengineAppLovinNonetBannersInterface nonetBanners = this.getNonetBanners();

        if (m_visible == true) {
            if (m_loaded == true) {
                if (m_adView != null) {
                    this.enableAdView(m_adView);
                }

                if (nonetBanners != null) {
                    nonetBanners.hide();
                }
            } else {
                if (m_adView != null) {
                    this.disableAdView(m_adView);
                }

                if (nonetBanners != null) {
                    nonetBanners.show();
                }
            }
        } else {
            if (m_adView != null) {
                this.disableAdView(m_adView);
            }

            if (nonetBanners != null) {
                nonetBanners.hide();
            }
        }
    }

    @Override
    public View getView() {
        return m_adView;
    }

    @Override
    public boolean isLoaded() {
        return m_loaded;
    }

    public boolean canYouShow() {
        return m_loaded;
    }

    public void show() {
        MengineUtils.performOnMainThread(() -> {
            if (m_adView == null) {
                return;
            }

            if (m_visible == true) {
                return;
            }

            m_visible = true;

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

        this.buildBannerAdEvent("request_started")
            .log();

        this.setBannerState("request_started." + m_placement);
    }

    @Override
    public void onAdLoaded(@NonNull MaxAd _ad) {
        m_loaded = true;

        this.logMaxAd("onAdLoaded", _ad);

        this.buildBannerAdEvent("loaded")
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .log();

        m_requestAttempt = 0;

        this.setBannerState("loaded." + m_placement + "." + _ad.getNetworkName());

        this.updateVisible();
    }

    @Override
    public void onAdDisplayed(@NonNull MaxAd _ad) {
        this.logMaxAd("onAdDisplayed", _ad);

        this.buildBannerAdEvent("displayed")
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .log();

        this.setBannerState("displayed." + m_placement + "." + _ad.getNetworkName());
    }

    @Override
    public void onAdHidden(@NonNull MaxAd _ad) {
        this.logMaxAd("onAdHidden", _ad);

        this.buildBannerAdEvent("hidden")
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .log();

        this.setBannerState("hidden." + m_placement + "." + _ad.getNetworkName());
    }

    @Override
    public void onAdClicked(@NonNull MaxAd _ad) {
        this.logMaxAd("onAdClicked", _ad);

        this.buildBannerAdEvent("clicked")
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .log();

        this.setBannerState("clicked." + m_placement + "." + _ad.getNetworkName());
    }

    @Override
    public void onAdLoadFailed(@NonNull String _adUnitId, @NonNull MaxError _error) {
        m_loaded = false;

        this.logMaxError("onAdLoadFailed", _error);

        int errorCode = _error.getCode();

        this.buildBannerAdEvent("load_failed")
            .addParameterJSON("error", this.getMaxErrorParams(_error))
            .addParameterLong("error_code", errorCode)
            .log();

        m_requestAttempt++;

        this.setBannerState("load_failed." + m_placement + "." + errorCode);

        this.updateVisible();
    }

    @Override
    public void onAdDisplayFailed(@NonNull MaxAd _ad, @NonNull MaxError _error) {
        this.logMaxError("onAdDisplayFailed", _error);

        int errorCode = _error.getCode();

        this.buildBannerAdEvent("display_failed")
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .addParameterJSON("error", this.getMaxErrorParams(_error))
            .addParameterLong("error_code", errorCode)
            .log();

        this.setBannerState("display_failed." + m_placement + "." + _ad.getNetworkName() + "." + errorCode);
    }

    @Override
    public void onAdExpanded(@NonNull MaxAd _ad) {
        this.logMaxAd("onAdExpanded", _ad);

        this.buildBannerAdEvent("expanded")
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .log();

        this.setBannerState("expanded." + m_placement + "." + _ad.getNetworkName());
    }

    @Override
    public void onAdCollapsed(@NonNull MaxAd _ad) {
        this.logMaxAd("onAdCollapsed", _ad);

        this.buildBannerAdEvent("collapsed")
            .addParameterJSON("ad", this.getMAAdParams(_ad))
            .log();

        this.setBannerState("collapsed." + m_placement + "." + _ad.getNetworkName());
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
