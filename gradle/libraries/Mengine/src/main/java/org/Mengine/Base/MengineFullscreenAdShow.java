package org.Mengine.Base;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

public final class MengineFullscreenAdShow {
    private static final int ERROR_SHOW_CANCELED = -1;

    private final MengineAdResponseInterface m_response;
    private final MengineAdMediation m_mediation;
    private final MengineAdFormat m_format;
    private final Predicate<MengineActivity> m_canShowInActivity;
    @Nullable
    private final Predicate<Runnable> m_scheduleShow;

    private volatile ShowOperation m_show;

    private final class ShowOperation extends MengineOperation<Integer> {
        private final String m_placement;

        ShowOperation(@NonNull String placement) {
            super("show fullscreen ad '%s'", placement);

            m_placement = placement;
        }

        @Override
        protected void onComplete(@Nullable Integer errorCode) {
            if (errorCode == null) {
                m_response.onAdShowSuccess(m_mediation, m_format, m_placement);
            } else {
                m_response.onAdShowFailed(m_mediation, m_format, m_placement, errorCode);
            }
        }
    }

    public MengineFullscreenAdShow(@NonNull MengineAdResponseInterface response, @NonNull MengineAdMediation mediation, @NonNull MengineAdFormat format, @NonNull Predicate<MengineActivity> canShowInActivity, @Nullable Predicate<Runnable> scheduleShow) {
        m_response = response;
        m_mediation = mediation;
        m_format = format;
        m_canShowInActivity = canShowInActivity;
        m_scheduleShow = scheduleShow;
    }

    public boolean isShowing() {
        return m_show != null;
    }

    @NonNull
    public String getPlacement() {
        ShowOperation show = m_show;

        if (show == null) {
            return "";
        }

        return show.m_placement;
    }

    public void cancelShow() {
        this.finishShow(ERROR_SHOW_CANCELED);
    }

    public void finishShow(@Nullable Integer errorCode) {
        ShowOperation show;

        synchronized (this) {
            show = m_show;

            if (show == null) {
                return;
            }

            m_show = null;
            MenginePlatformEventQueue.pushUnfreezeEvent(MenginePlatformEventQueue.FREEZE_ALL);
        }

        show.complete(errorCode);
    }

    private void runShow(@NonNull Runnable showAd) {
        try {
            showAd.run();
        } catch (final RuntimeException e) {
            this.cancelShow();

            throw e;
        }
    }

    public boolean show(@NonNull MengineActivity activity, @NonNull String placement, @NonNull BooleanSupplier isCurrentAd, @NonNull Runnable showAd) {
        synchronized (this) {
            if (m_show != null) {
                return false;
            }

            if (isCurrentAd.getAsBoolean() == false) {
                return false;
            }

            if (m_canShowInActivity.test(activity) == false) {
                return false;
            }

            if (MenginePlatformEventQueue.pushFreezeEvent(MenginePlatformEventQueue.FREEZE_ALL, null) == false) {
                return false;
            }

            ShowOperation show = new ShowOperation(placement);
            m_show = show;

            if (m_scheduleShow != null) {
                boolean scheduled = m_scheduleShow.test(() -> {
                    if (m_show != show) {
                        return;
                    }

                    if (isCurrentAd.getAsBoolean() == false) {
                        this.cancelShow();

                        return;
                    }

                    if (m_canShowInActivity.test(activity) == false) {
                        this.cancelShow();

                        return;
                    }

                    this.runShow(showAd);
                });

                if (scheduled == false) {
                    m_show = null;
                    MenginePlatformEventQueue.pushUnfreezeEvent(MenginePlatformEventQueue.FREEZE_ALL);

                    return false;
                }

                return true;
            }
        }

        this.runShow(showAd);

        return true;
    }
}
