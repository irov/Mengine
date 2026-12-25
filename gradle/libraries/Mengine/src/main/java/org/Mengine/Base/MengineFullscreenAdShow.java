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

        ShowOperation(@NonNull String _placement) {
            super("show fullscreen ad '%s'", _placement);

            m_placement = _placement;
        }

        @Override
        protected void onComplete(@Nullable Integer _errorCode) {
            if (_errorCode == null) {
                m_response.onAdShowSuccess(m_mediation, m_format, m_placement);
            } else {
                m_response.onAdShowFailed(m_mediation, m_format, m_placement, _errorCode);
            }
        }
    }

    public MengineFullscreenAdShow(@NonNull MengineAdResponseInterface _response, @NonNull MengineAdMediation _mediation, @NonNull MengineAdFormat _format, @NonNull Predicate<MengineActivity> _canShowInActivity, @Nullable Predicate<Runnable> _scheduleShow) {
        m_response = _response;
        m_mediation = _mediation;
        m_format = _format;
        m_canShowInActivity = _canShowInActivity;
        m_scheduleShow = _scheduleShow;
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

    public void finishShow(@Nullable Integer _errorCode) {
        ShowOperation show;

        synchronized (this) {
            show = m_show;

            if (show == null) {
                return;
            }

            m_show = null;
            MenginePlatformEventQueue.pushUnfreezeEvent(MenginePlatformEventQueue.FREEZE_ALL);
        }

        show.complete(_errorCode);
    }

    private void runShow(@NonNull Runnable _showAd) {
        try {
            _showAd.run();
        } catch (final RuntimeException e) {
            this.cancelShow();

            throw e;
        }
    }

    public boolean show(@NonNull MengineActivity _activity, @NonNull String _placement, @NonNull BooleanSupplier _isCurrentAd, @NonNull Runnable _showAd) {
        synchronized (this) {
            if (m_show != null) {
                return false;
            }

            if (_isCurrentAd.getAsBoolean() == false) {
                return false;
            }

            if (m_canShowInActivity.test(_activity) == false) {
                return false;
            }

            if (MenginePlatformEventQueue.pushFreezeEvent(MenginePlatformEventQueue.FREEZE_ALL, null) == false) {
                return false;
            }

            ShowOperation show = new ShowOperation(_placement);
            m_show = show;

            if (m_scheduleShow != null) {
                boolean scheduled = m_scheduleShow.test(() -> {
                    if (m_show != show) {
                        return;
                    }

                    if (_isCurrentAd.getAsBoolean() == false) {
                        this.cancelShow();

                        return;
                    }

                    if (m_canShowInActivity.test(_activity) == false) {
                        this.cancelShow();

                        return;
                    }

                    this.runShow(_showAd);
                });

                if (scheduled == false) {
                    m_show = null;
                    MenginePlatformEventQueue.pushUnfreezeEvent(MenginePlatformEventQueue.FREEZE_ALL);

                    return false;
                }

                return true;
            }
        }

        this.runShow(_showAd);

        return true;
    }
}
