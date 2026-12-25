package org.Mengine.Base;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;

public class MenginePerformanceTrace {
    private final List<MenginePerformanceTraceProvider> m_providers = new ArrayList<>();

    public void addProvider(@NonNull MenginePerformanceTraceProvider _provider) {
        m_providers.add(_provider);
    }

    public void incrementMetric(@NonNull String _name, long _value) {
        for (MenginePerformanceTraceProvider provider : m_providers) {
            provider.incrementMetric(_name, _value);
        }
    }

    public void putMetric(@NonNull String _name, long _value) {
        for (MenginePerformanceTraceProvider provider : m_providers) {
            provider.putMetric(_name, _value);
        }
    }

    public void putAttribute(@NonNull String _name, @NonNull String _value) {
        for (MenginePerformanceTraceProvider provider : m_providers) {
            provider.putAttribute(_name, _value);
        }
    }

    public void stop() {
        for (MenginePerformanceTraceProvider provider : m_providers) {
            provider.stop();
        }
    }
}