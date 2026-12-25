package org.Mengine.Plugin.Vibrator;

import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineBundle;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineListenerActivity;
import org.Mengine.Base.MengineUtils;

import androidx.annotation.NonNull;

import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.HapticFeedbackConstants;
import android.view.View;

import java.util.List;

public class MengineVibratorPlugin extends MengineService implements MengineListenerActivity {
    public static final String SERVICE_NAME = "Vibrator";
    public static final boolean SERVICE_EMBEDDING = true;
    public static final int SAVE_VERSION = 1;

    protected Vibrator m_vibrator;

    protected boolean m_mute;

    @Override
    public void onCreate(@NonNull MengineActivity _activity, Bundle _savedInstanceState) {
        Vibrator vibrator = _activity.getSystemService(Vibrator.class);

        if (vibrator == null || vibrator.hasVibrator() == false) {
            this.logInfo("vibrator not found");

            return;
        }

        m_vibrator = vibrator;
    }

    @Override
    public MengineBundle onSave(@NonNull MengineApplication _application) {
        MengineBundle bundle = new MengineBundle();

        bundle.putInt("version", SAVE_VERSION);
        bundle.putBoolean("mute", m_mute);

        return bundle;
    }

    @Override
    public void onLoad(@NonNull MengineApplication _application, @NonNull MengineBundle _bundle) {
        int version = _bundle.getInt("version", 0);

        m_mute = _bundle.getBoolean("mute", false);
    }

    public void impact(int _strength) {
        MengineActivity activity = this.getMengineActivity();
        if (activity == null || m_mute == true || _strength < 0 || _strength > 2) {
            return;
        }

        activity.runOnUiThread(() -> {
            if (MengineUtils.isCurrentActivity(activity, this.getMengineActivity()) == false) {
                return;
            }

            if (m_mute == true) {
                return;
            }

            View view = activity.getWindow().getDecorView();
            int feedback;
            if (_strength == 0) {
                feedback = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                    ? HapticFeedbackConstants.SEGMENT_FREQUENT_TICK : HapticFeedbackConstants.CLOCK_TICK;
            } else if (_strength == 1) {
                feedback = HapticFeedbackConstants.CONTEXT_CLICK;
            } else {
                feedback = HapticFeedbackConstants.LONG_PRESS;
            }

            // No IGNORE flags: the View and system haptics settings remain authoritative.
            view.performHapticFeedback(feedback);
        });
    }

    public boolean vibrateOneShot(long _milliseconds) {
        this.logInfo("vibrate OneShot milliseconds: %d"
            , _milliseconds
        );

        if (m_vibrator == null) {
            return false;
        }

        if (m_mute == true) {
            return true;
        }

        VibrationEffect effect = VibrationEffect.createOneShot(_milliseconds, VibrationEffect.DEFAULT_AMPLITUDE);
        m_vibrator.vibrate(effect);

        return true;
    }

    public boolean vibrateWaveform(List<Long> _timings, int _repeat) {
        this.logInfo("vibrate Waveform timings: %s repeat: %d"
            , _timings
            , _repeat
        );

        if (m_vibrator == null) {
            return false;
        }

        if (m_mute == true) {
            return false;
        }

        long[] timingsArray = MengineUtils.longArrayFromList(_timings);
        VibrationEffect effect = VibrationEffect.createWaveform(timingsArray, _repeat);
        m_vibrator.vibrate(effect);

        return true;
    }

    public boolean vibrateWaveformAmplitudes(List<Long> _timings, List<Integer> _amplitudes, int _repeat) {
        this.logInfo("vibrate Waveform timings: %s amplitudes: %s repeat: %d"
            , _timings
            , _amplitudes
            , _repeat
        );

        if (m_vibrator == null) {
            return false;
        }

        if (m_mute == true) {
            return false;
        }

        long[] timingsArray = MengineUtils.longArrayFromList(_timings);
        int[] amplitudesArray = MengineUtils.intArrayFromList(_amplitudes);
        VibrationEffect effect = VibrationEffect.createWaveform(timingsArray, amplitudesArray, _repeat);
        m_vibrator.vibrate(effect);

        return true;
    }

    public void mute(boolean _mute) {
        this.logInfo("mute: %s"
            , _mute ? "true" : "false"
        );

        m_mute = _mute;
    }

    public boolean isMute() {
        return m_mute;
    }

    public void cancel() {
        this.logInfo("cancel");

        if (m_vibrator == null) {
            return;
        }

        m_vibrator.cancel();
    }
}
