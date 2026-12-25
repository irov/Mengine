package org.Mengine.Plugin.AdMob.OpButton;

import androidx.annotation.NonNull;

import org.Mengine.Base.MengineAdAttempts;
import org.Mengine.Base.MengineAdCooldown;
import org.Mengine.Base.MengineAdPointAppOpen;
import org.Mengine.Base.MengineAdPointInterstitial;
import org.Mengine.Base.MengineAdPointRewarded;
import org.Mengine.Base.MengineAdService;
import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MenginePluginExtensionInterface;
import org.Mengine.Base.MenginePluginExtensionManager;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineUtils;

import org.opbutton.sdk.OpButton;
import org.opbutton.sdk.OpButtonLayout;
import org.opbutton.sdk.OpButtonTab;
import org.opbutton.sdk.OpButtonUI;

import java.util.ArrayList;
import java.util.List;

public class MengineAdMobOpButtonExtension implements MenginePluginExtensionInterface {
    private MengineAdService m_adService;

    static {
        MenginePluginExtensionManager.registerExtension("OpButton", MengineAdMobOpButtonExtension.class);
    }

    @Override
    public void onExtensionInitialize(@NonNull MengineApplication _application) throws MengineServiceInvalidInitializeException {
        if (_application.findService("AdMob") == null) {
            throw new MengineServiceInvalidInitializeException("AdMob service not found");
        }

        m_adService = _application.getService(MengineAdService.class);

        if (m_adService == null) {
            throw new MengineServiceInvalidInitializeException("MengineAdService not found");
        }

        this.setupUI();
    }

    @Override
    public void onExtensionFinalize(@NonNull MengineApplication _application) {
        //Empty
    }

    private void setupUI() {
        if (OpButton.isInitialized() == false) {
            return;
        }

        OpButtonUI ui = OpButton.getUI();
        OpButtonTab tab = ui.addTab("AdMob");
        OpButtonLayout root = tab.vertical();

        this.setupBanner(root);
        this.setupTopper(root);
        this.setupAdPoints(root);
    }

    private void setupBanner(@NonNull OpButtonLayout _root) {
        _root.addLabel("Banner").color("primary");

        OpButtonLayout statsRow = _root.addHorizontal();

        statsRow.addStat("Can Show")
            .valueProvider(() -> m_adService.canYouShowBanner() == true ? "Yes" : "No");

        statsRow.addStat("Size")
            .unit("px")
            .valueProvider(() -> m_adService.getBannerWidth() + "x" + m_adService.getBannerHeight());

        OpButtonLayout btnsRow = _root.addHorizontal();

        btnsRow.addButton("Show Banner")
            .variant("contained").color("success")
            .onClick(_action -> {
                m_adService.showBanner();
            });

        btnsRow.addButton("Hide Banner")
            .variant("outlined").color("warning")
            .onClick(_action -> {
                m_adService.hideBanner();
            });
    }

    private void setupTopper(@NonNull OpButtonLayout _root) {
        _root.addLabel("Topper").color("primary");

        OpButtonLayout statsRow = _root.addHorizontal();

        statsRow.addStat("Can Show")
            .valueProvider(() -> m_adService.canYouShowTopper() == true ? "Yes" : "No");

        statsRow.addStat("Size")
            .unit("px")
            .valueProvider(() -> m_adService.getTopperWidth() + "x" + m_adService.getTopperHeight());

        OpButtonLayout btnsRow = _root.addHorizontal();

        btnsRow.addButton("Show Topper")
            .variant("contained").color("success")
            .onClick(_action -> {
                m_adService.showTopper();
            });

        btnsRow.addButton("Hide Topper")
            .variant("outlined").color("warning")
            .onClick(_action -> {
                m_adService.hideTopper();
            });
    }

    private void setupAdPoints(@NonNull OpButtonLayout _root) {
        List<MengineAdPointInterstitial> interstitialPoints = new ArrayList<>();
        List<MengineAdPointRewarded> rewardedPoints = new ArrayList<>();
        List<MengineAdPointAppOpen> appOpenPoints = new ArrayList<>();

        m_adService.forEachAdInterstitialPoint(interstitialPoints::add);
        m_adService.forEachAdRewardedPoint(rewardedPoints::add);
        m_adService.forEachAdAppOpenPoint(appOpenPoints::add);

        if (interstitialPoints.isEmpty() == false) {
            _root.addLabel("Interstitial Points").color("primary");

            for (MengineAdPointInterstitial adPoint : interstitialPoints) {
                String pointName = adPoint.getName();
                OpButtonLayout content = _root.addCollapsible(pointName);
                this.setupInterstitialPoint(content, adPoint);
            }
        }

        if (rewardedPoints.isEmpty() == false) {
            _root.addLabel("Rewarded Points").color("primary");

            for (MengineAdPointRewarded adPoint : rewardedPoints) {
                String pointName = adPoint.getName();
                OpButtonLayout content = _root.addCollapsible(pointName);
                this.setupRewardedPoint(content, adPoint);
            }
        }

        if (appOpenPoints.isEmpty() == false) {
            _root.addLabel("AppOpen Points").color("primary");

            for (MengineAdPointAppOpen adPoint : appOpenPoints) {
                String pointName = adPoint.getName();
                OpButtonLayout content = _root.addCollapsible(pointName);
                this.setupAppOpenPoint(content, adPoint);
            }
        }
    }

    private static String formatTimeMs(long _ms) {
        if (_ms < 0) {
            return "off";
        }

        long millisecondsPerSecond = 1000;
        long secondsPerMinute = 60;
        long seconds = _ms / millisecondsPerSecond;

        if (seconds < secondsPerMinute) {
            String result = seconds + "s";

            return result;
        }

        long minutes = seconds / secondsPerMinute;
        long remainingSeconds = seconds % secondsPerMinute;
        String result = minutes + "m " + remainingSeconds + "s";

        return result;
    }

    private static String formatCooldownRemaining(MengineAdCooldown _cooldown, long _timeCooldownMs) {
        if (_cooldown == null) {
            return "off";
        }

        if (_timeCooldownMs <= 0) {
            return "off";
        }

        long lastShown = _cooldown.getLastShownTimestamp();

        if (lastShown == 0) {
            return "ready";
        }

        long now = MengineUtils.getTimestamp();
        long elapsed = now - lastShown;
        long remaining = _timeCooldownMs - elapsed;

        if (remaining <= 0) {
            return "ready";
        }

        String result = MengineAdMobOpButtonExtension.formatTimeMs(remaining);

        return result;
    }

    private void setupInterstitialPoint(@NonNull OpButtonLayout _root, @NonNull MengineAdPointInterstitial _adPoint) {
        String pointName = _adPoint.getName();

        OpButtonLayout row1 = _root.addHorizontal();

        row1.addStat("Enabled")
            .valueProvider(() -> _adPoint.isEnabled() == true ? "Yes" : "No");

        row1.addStat("Attempts")
            .valueProvider(() -> {
                MengineAdAttempts attempts = _adPoint.getAttempts();

                if (attempts == null) {
                    return 0;
                }

                int attemptsCount = attempts.getAttempts();

                return attemptsCount;
            });

        row1.addStat("Cooldown")
            .valueProvider(() -> {
                MengineAdCooldown cooldown = _adPoint.getCooldown();
                long timeCooldownMs = _adPoint.getTimeCooldown();

                String result = MengineAdMobOpButtonExtension.formatCooldownRemaining(cooldown, timeCooldownMs);

                return result;
            });

        OpButtonLayout row2 = _root.addHorizontal();

        row2.addStat("Act Offset")
            .valueProvider(() -> {
                int value = _adPoint.getActionOffset();

                return value;
            });

        row2.addStat("Act Cooldown")
            .valueProvider(() -> {
                int value = _adPoint.getActionCooldown();

                return value;
            });

        row2.addStat("Session Offset")
            .valueProvider(() -> {
                long value = _adPoint.getSessionOffset();

                return value;
            });

        OpButtonLayout row3 = _root.addHorizontal();

        row3.addStat("Time Offset")
            .valueProvider(() -> {
                long timeMs = _adPoint.getTimeOffset();

                String result = MengineAdMobOpButtonExtension.formatTimeMs(timeMs);

                return result;
            });

        row3.addStat("Time Cooldown")
            .valueProvider(() -> {
                long timeMs = _adPoint.getTimeCooldown();

                String result = MengineAdMobOpButtonExtension.formatTimeMs(timeMs);

                return result;
            });

        row3.addStat("Install Offset")
            .valueProvider(() -> {
                long timeMs = _adPoint.getInstallTimeOffset();

                String result = MengineAdMobOpButtonExtension.formatTimeMs(timeMs);

                return result;
            });

        String buttonTitle = "Show [" + pointName + "]";
        _root.addButton(buttonTitle)
            .variant("contained").color("primary")
            .onClick(_action -> {
                m_adService.showInterstitial(pointName);
            });
    }

    private void setupRewardedPoint(@NonNull OpButtonLayout _root, @NonNull MengineAdPointRewarded _adPoint) {
        String pointName = _adPoint.getName();

        OpButtonLayout row = _root.addHorizontal();

        row.addStat("Enabled")
            .valueProvider(() -> _adPoint.isEnabled() == true ? "Yes" : "No");

        row.addStat("Attempts")
            .valueProvider(() -> {
                MengineAdAttempts attempts = _adPoint.getAttempts();

                if (attempts == null) {
                    return 0;
                }

                int attemptsCount = attempts.getAttempts();

                return attemptsCount;
            });

        String buttonTitle = "Show [" + pointName + "]";
        _root.addButton(buttonTitle)
            .variant("contained").color("primary")
            .onClick(_action -> {
                m_adService.showRewarded(pointName);
            });

        String rewardedInterstitialTitle = "Show rewarded interstitial [" + pointName + "]";
        _root.addButton(rewardedInterstitialTitle)
            .variant("contained").color("secondary")
            .onClick(_action -> {
                m_adService.showRewardedInterstitial(pointName);
            });
    }

    private void setupAppOpenPoint(@NonNull OpButtonLayout _root, @NonNull MengineAdPointAppOpen _adPoint) {
        String pointName = _adPoint.getName();

        OpButtonLayout row1 = _root.addHorizontal();

        row1.addStat("Enabled")
            .valueProvider(() -> _adPoint.isEnabled() == true ? "Yes" : "No");

        row1.addStat("Attempts")
            .valueProvider(() -> {
                MengineAdAttempts attempts = _adPoint.getAttempts();

                if (attempts == null) {
                    return 0;
                }

                int attemptsCount = attempts.getAttempts();

                return attemptsCount;
            });

        row1.addStat("Cooldown")
            .valueProvider(() -> {
                MengineAdCooldown cooldown = _adPoint.getCooldown();
                long timeCooldownMs = _adPoint.getTimeCooldown();

                String result = MengineAdMobOpButtonExtension.formatCooldownRemaining(cooldown, timeCooldownMs);

                return result;
            });

        OpButtonLayout row2 = _root.addHorizontal();

        row2.addStat("Act Offset")
            .valueProvider(() -> {
                int value = _adPoint.getActionOffset();

                return value;
            });

        row2.addStat("Act Cooldown")
            .valueProvider(() -> {
                int value = _adPoint.getActionCooldown();

                return value;
            });

        row2.addStat("Time Sleep")
            .valueProvider(() -> {
                long timeMs = _adPoint.getTimeSleep();

                String result = MengineAdMobOpButtonExtension.formatTimeMs(timeMs);

                return result;
            });

        OpButtonLayout row3 = _root.addHorizontal();

        row3.addStat("Time Offset")
            .valueProvider(() -> {
                long timeMs = _adPoint.getTimeOffset();

                String result = MengineAdMobOpButtonExtension.formatTimeMs(timeMs);

                return result;
            });

        row3.addStat("Time Cooldown")
            .valueProvider(() -> {
                long timeMs = _adPoint.getTimeCooldown();

                String result = MengineAdMobOpButtonExtension.formatTimeMs(timeMs);

                return result;
            });

        row3.addStat("Install Offset")
            .valueProvider(() -> {
                long timeMs = _adPoint.getInstallTimeOffset();

                String result = MengineAdMobOpButtonExtension.formatTimeMs(timeMs);

                return result;
            });
    }
}
