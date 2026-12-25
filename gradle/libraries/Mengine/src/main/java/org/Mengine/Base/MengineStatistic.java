package org.Mengine.Base;

import androidx.annotation.NonNull;
import androidx.annotation.Size;

public class MengineStatistic {
    public static final MengineTag TAG = MengineTag.of("MNGStatistic");

    private static final MengineBundle STATISTICS = new MengineBundle();
    private static final Object STATISTICS_LOCK = new Object();

    static public void load(@NonNull MengineApplication _application) {
        synchronized (MengineStatistic.STATISTICS_LOCK) {
            MenginePreferences.copyPreferenceBundle("statistics", MengineStatistic.STATISTICS);
        }
    }

    static public void save(@NonNull MengineApplication _application) {
        synchronized (MengineStatistic.STATISTICS_LOCK) {
            MenginePreferences.setPreferenceBundle("statistics", MengineStatistic.STATISTICS);
        }
    }

    static public void setInteger(@Size(min = 1, max = 40) String _key, long _value) {
        synchronized (MengineStatistic.STATISTICS_LOCK) {
            MengineStatistic.STATISTICS.putLong(_key, _value);
        }
    }

    static public long getInteger(@Size(min = 1, max = 40) String _key, long _defaultValue) {
        synchronized (MengineStatistic.STATISTICS_LOCK) {
            return MengineStatistic.STATISTICS.getLong(_key, _defaultValue);
        }
    }

    static public void increaseInteger(@Size(min = 1, max = 40) String _key, long _value) {
        synchronized (MengineStatistic.STATISTICS_LOCK) {
            long v = MengineStatistic.STATISTICS.getLong(_key, 0L);
            v += _value;
            MengineStatistic.STATISTICS.putLong(_key, v);
        }
    }

    static public void decreaseInteger(@Size(min = 1, max = 40) String _key, long _value) {
        synchronized (MengineStatistic.STATISTICS_LOCK) {
            long v = MengineStatistic.STATISTICS.getLong(_key, 0L);
            v -= _value;
            MengineStatistic.STATISTICS.putLong(_key, v);
        }
    }

    static public void setDouble(@Size(min = 1, max = 40) String _key, double _value) {
        synchronized (MengineStatistic.STATISTICS_LOCK) {
            MengineStatistic.STATISTICS.putDouble(_key, _value);
        }
    }

    static public double getDouble(@Size(min = 1, max = 40) String _key, double _defaultValue) {
        synchronized (MengineStatistic.STATISTICS_LOCK) {
            return MengineStatistic.STATISTICS.getDouble(_key, _defaultValue);
        }
    }

    static public void increaseDouble(@Size(min = 1, max = 40) String _key, double _value) {
        synchronized (MengineStatistic.STATISTICS_LOCK) {
            double v = MengineStatistic.STATISTICS.getDouble(_key, 0.0);
            v += _value;
            MengineStatistic.STATISTICS.putDouble(_key, v);
        }
    }

    static public void decreaseDouble(@Size(min = 1, max = 40) String _key, double _value) {
        synchronized (MengineStatistic.STATISTICS_LOCK) {
            double v = MengineStatistic.STATISTICS.getDouble(_key, 0.0);
            v -= _value;
            MengineStatistic.STATISTICS.putDouble(_key, v);
        }
    }
}