package org.Mengine.Plugin.AdMob.BannerAd;

import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.view.Display;
import android.widget.RelativeLayout;
import android.graphics.Color;

import androidx.annotation.NonNull;
import androidx.annotation.Size;

import com.google.android.libraries.ads.mobile.sdk.banner.AdSize;
import com.google.android.libraries.ads.mobile.sdk.banner.AdView;
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd;
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdEventCallback;
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRefreshCallback;
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest;
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback;
import com.google.android.libraries.ads.mobile.sdk.common.AdValue;
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError;

import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineAdFormat;
import org.Mengine.Base.MengineAdService;
import org.Mengine.Base.MengineAnalyticsEventBuilderInterface;
import org.Mengine.Base.MengineUtils;
import org.Mengine.Plugin.AdMob.Core.MengineAdMobBannerAdInterface;
import org.Mengine.Plugin.AdMob.Core.MengineAdMobBase;
import org.Mengine.Plugin.AdMob.Core.MengineAdMobPluginInterface;

import java.util.Map;

public class MengineAdMobBannerAd extends MengineAdMobBase implements MengineAdMobBannerAdInterface, BannerAdEventCallback, BannerAdRefreshCallback {
    protected final String m_placement;

    protected AdView m_adView;
    protected volatile AdSize m_adSize;

    protected volatile boolean m_visible = false;
    protected volatile boolean m_loaded = false;

    public MengineAdMobBannerAd(@NonNull MengineAdService _adService, @NonNull MengineAdMobPluginInterface _plugin, @NonNull String _adUnitId) {
        this(_adService, _plugin, _adUnitId, _plugin.getResourceString(R.string.mengine_admob_banner_placement));
    }

    public MengineAdMobBannerAd(@NonNull MengineAdService _adService, @NonNull MengineAdMobPluginInterface _plugin, @NonNull String _adUnitId, @NonNull String _placement) {
        super(_adService, _plugin, MengineAdFormat.ADFORMAT_BANNER, _adUnitId);

        m_placement = _placement;
    }

    protected int getBannerWidthDp(@NonNull MengineActivity _activity) {
        final int defaultWidthDp = 320;

        Display display = MengineUtils.getDefaultDisplay(_activity);

        if (display == null) {
            return defaultWidthDp;
        }

        Rect windowRect = MengineUtils.getDeviceWindowRect(_activity, display);

        int widthPx = windowRect.width();

        if (widthPx <= 0) {
            return defaultWidthDp;
        }

        float density = _activity.getResources().getDisplayMetrics().density;

        if (density <= 0.f) {
            return defaultWidthDp;
        }

        int widthDp = Math.max(1, Math.round(widthPx / density));

        return widthDp;
    }

    protected AdSize getBannerSize(@NonNull MengineActivity _activity) {
        int widthDp = this.getBannerWidthDp(_activity);

        AdSize adSize = AdSize.getLargeAnchoredAdaptiveBannerAdSize(_activity, widthDp);

        return adSize;
    }

    protected MengineAnalyticsEventBuilderInterface buildBannerAdEvent(@Size(min = 1, max = 40) String _event) {
        MengineAnalyticsEventBuilderInterface builder = this.buildAdEvent("mng_admob_banner_" + _event)
            .addParameterString("placement", m_placement);

        return builder;
    }

    protected void setBannerState(@NonNull String _state) {
        this.setState("admob.banner.state." + m_adUnitId, _state);
    }

    public int getWidthPx() {
        AdSize adSize = m_adSize;

        if (adSize == null) {
            return 0;
        }

        MengineActivity activity = m_plugin.getMengineActivity();

        if (activity == null) {
            return 0;
        }

        int widthPx = adSize.getWidthInPixels(activity);

        return widthPx;
    }

    public int getHeightPx() {
        AdSize adSize = m_adSize;

        if (adSize == null) {
            return 0;
        }

        MengineActivity activity = m_plugin.getMengineActivity();

        if (activity == null) {
            return 0;
        }

        int heightPx = adSize.getHeightInPixels(activity);

        return heightPx;
    }

    @Override
    public void onActivityCreate(@NonNull MengineActivity _activity) {
        super.onActivityCreate(_activity);

        AdSize adSize = this.getBannerSize(_activity);

        AdView adView = new AdView(_activity);

        m_adView = adView;
        m_adSize = adSize;

        RelativeLayout.LayoutParams params = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);

        if (m_placement.equals("topper") == true) {
            params.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        } else {
            params.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
        }

        adView.setLayoutParams(params);

        adView.setVisibility(View.GONE);
        adView.setBackgroundColor(Color.TRANSPARENT);

        ViewGroup viewGroup = _activity.getContentViewGroup();
        viewGroup.addView(adView);

        int widthDp = m_adSize.getWidth();
        int heightDp = m_adSize.getHeight();

        this.log("create", Map.of("placement", m_placement, "width", widthDp, "height", heightDp));

        this.setBannerState("init." + m_placement);

        this.loadAd();
    }

    private void handleAdLoaded() {
        m_loaded = true;

        this.log("onAdLoaded");

        this.buildBannerAdEvent("loaded")
            .log();

        m_requestAttempt = 0;

        this.setBannerState("loaded." + m_placement);

        this.updateVisible();
    }

    private int logBannerLoadError(@NonNull String _callback, @NonNull LoadAdError _error) {
        this.logLoadAdError(_callback, _error);

        int errorCode = _error.getCode().getValue();

        this.buildBannerAdEvent("load_failed")
            .addParameterJSON("error", this.getLoadAdErrorParams(_error))
            .addParameterLong("error_code", errorCode)
            .log();

        return errorCode;
    }

    private void handleAdFailedToLoad(@NonNull LoadAdError _error) {
        m_loaded = false;

        int errorCode = this.logBannerLoadError("onAdFailedToLoad", _error);

        m_requestAttempt++;

        this.setBannerState("load_failed." + m_placement + "." + errorCode);

        this.updateVisible();

        this.retryLoadAd();
    }

    @Override
    public void onAdRefreshed() {
        this.performOnMainThread(() -> {
            this.handleAdLoaded();
        });
    }

    @Override
    public void onAdFailedToRefresh(@NonNull LoadAdError _error) {
        this.logBannerLoadError("onAdFailedToRefresh", _error);
    }

    @Override
    public void onAdShowedFullScreenContent() {
        this.log("onAdOpened");

        this.buildBannerAdEvent("opened")
            .log();

        this.setBannerState("opened." + m_placement);
    }

    @Override
    public void onAdDismissedFullScreenContent() {
        this.log("onAdClosed");

        this.buildBannerAdEvent("closed")
            .log();

        this.setBannerState("closed." + m_placement);
    }

    @Override
    public void onAdClicked() {
        this.log("onAdClicked");

        this.buildBannerAdEvent("clicked")
            .log();

        this.setBannerState("clicked." + m_placement);
    }

    @Override
    public void onAdImpression() {
        this.log("onAdImpression");

        this.buildBannerAdEvent("impression")
            .log();

        this.setBannerState("impression." + m_placement);
    }

    @Override
    public void onActivityDestroy(@NonNull MengineActivity _activity) {
        super.onActivityDestroy(_activity);

        m_loaded = false;
        m_visible = false;
        m_adSize = null;

        if (m_adView != null) {
            BannerAd bannerAd = m_adView.getBannerAd();

            if (bannerAd != null) {
                bannerAd.setAdEventCallback(null);
                bannerAd.setBannerAdRefreshCallback(null);
            }

            ViewGroup viewGroup = (ViewGroup)m_adView.getParent();

            if (viewGroup != null) {
                viewGroup.removeView(m_adView);
            }

            m_adView.destroy();
            m_adView = null;
        }
    }

    @Override
    protected void requestAd() {
        if (m_adView == null) {
            return;
        }

        if (m_plugin.hasOption("admob.banner.disable") == true || m_plugin.hasOption("admob.ad.disable") == true) {
            return;
        }

        this.increaseRequestId();

        this.log("loadAd");

        this.buildBannerAdEvent("load")
            .log();

        this.setBannerState("load");

        try {
            BannerAdRequest adRequest = new BannerAdRequest.Builder(m_adUnitId, m_adSize)
                .build();

            m_adView.loadAd(adRequest, new AdLoadCallback<BannerAd>() {
                @Override
                public void onAdLoaded(@NonNull BannerAd _bannerAd) {
                    MengineAdMobBannerAd.this.performOnMainThread(() -> {
                        _bannerAd.setAdEventCallback(MengineAdMobBannerAd.this);
                        _bannerAd.setBannerAdRefreshCallback(MengineAdMobBannerAd.this);

                        MengineAdMobBannerAd.this.handleAdLoaded();
                    });
                }

                @Override
                public void onAdFailedToLoad(@NonNull LoadAdError _error) {
                    MengineAdMobBannerAd.this.performOnMainThread(() -> {
                        MengineAdMobBannerAd.this.handleAdFailedToLoad(_error);
                    });
                }
            });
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

    protected void enableAdView(@NonNull AdView _adView) {
        if (_adView.getVisibility() == View.VISIBLE) {
            return;
        }

        if (m_plugin.hasOption("admob.banner.disable") == true || m_plugin.hasOption("admob.ad.disable") == true) {
            return;
        }

        m_plugin.logInfo("[Banner] show adView: %s", m_adUnitId);

        _adView.setVisibility(View.VISIBLE);
        _adView.requestLayout();
    }

    protected void disableAdView(@NonNull AdView _adView) {
        if (_adView.getVisibility() == View.GONE) {
            return;
        }

        if (m_plugin.hasOption("admob.banner.disable") == true || m_plugin.hasOption("admob.ad.disable") == true) {
            return;
        }

        m_plugin.logInfo("[Banner] hide adView: %s", m_adUnitId);

        _adView.setVisibility(View.GONE);
        _adView.requestLayout();
    }

    @Override
    public void onConsentChanged() {
        super.onConsentChanged();

        this.updateVisible();
    }

    private boolean shouldShowBanner() {
        if (m_visible == false) {
            return false;
        }

        if (m_loaded == false) {
            return false;
        }

        if (this.canRequestAds() == false) {
            return false;
        }

        return true;
    }

    private void updateVisible() {
        this.log("updateVisible", Map.of("show", m_visible));

        if (m_adView == null) {
            return;
        }

        if (this.shouldShowBanner() == true) {
            this.enableAdView(m_adView);
        } else {
            this.disableAdView(m_adView);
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
        this.performOnMainThread(() -> {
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
        this.performOnMainThread(() -> {
            if (m_visible == false) {
                return;
            }

            m_visible = false;

            this.updateVisible();
        });
    }


    @Override
    public void onAdPaid(@NonNull AdValue _adValue) {
        this.log("onPaidEvent");

        long valueMicros = _adValue.getValueMicros();
        double value = valueMicros / 1000000.0;

        this.revenuePaid(MengineAdFormat.ADFORMAT_BANNER, m_placement, value);
    }
}

