package org.Mengine.Base;

import androidx.annotation.NonNull;

public class MengineAdFrequency {
    public static final int SAVE_VERSION = 1;

    protected long m_startTimestamp = 0;
    protected long m_showCount = 0;

    public synchronized MengineBundle onSave(@NonNull MengineApplication _application) {
        MengineBundle bundle = new MengineBundle();

        bundle.putInt("version", SAVE_VERSION);
        bundle.putLong("start", m_startTimestamp);
        bundle.putLong("count", m_showCount);

        return bundle;
    }

    public synchronized void onLoad(@NonNull MengineApplication _application, @NonNull MengineBundle _bundle) {
        m_startTimestamp = _bundle.getLong("start", 0L);
        m_showCount = _bundle.getLong("count", 0L);
    }

    public synchronized boolean hasShowQuota(int _showLimit, long _showTimeout) {
        if (_showLimit < 0) {
            return true;
        }

        long count = m_showCount;
        long timestamp = MengineUtils.getTimestamp();

        if (timestamp - m_startTimestamp >= _showTimeout) {
            count = 0;
        }

        if (count >= _showLimit) {
            return false;
        }

        return true;
    }

    public synchronized void recordShown(long _showTimeout) {
        long timestamp = MengineUtils.getTimestamp();

        if (m_showCount == 0 || timestamp - m_startTimestamp >= _showTimeout) {
            m_startTimestamp = timestamp;
            m_showCount = 0;
        }

        m_showCount += 1;
    }
}
