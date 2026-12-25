package org.Mengine.Plugin.FirebasePerformanceMonitoring;

import com.google.firebase.perf.FirebasePerformance;
import com.google.firebase.perf.metrics.Trace;

import org.Mengine.Base.MenginePerformanceTraceProvider;

import java.util.Map;

class MengineFirebasePerformanceTraceProvider implements MenginePerformanceTraceProvider {
    private final Trace m_trace;

    MengineFirebasePerformanceTraceProvider(String _name, Map<String, String> _attributes) {
        m_trace = FirebasePerformance.getInstance()
            .newTrace(_name);

        for (Map.Entry<String, String> entry : _attributes.entrySet()) {
            m_trace.putAttribute(entry.getKey(), entry.getValue());
        }
    }

    @Override
    public void incrementMetric(String _name, long _value) {
        m_trace.incrementMetric(_name, _value);
    }

    @Override
    public void putMetric(String _name, long _value) {
        m_trace.putMetric(_name, _value);
    }

    @Override
    public void putAttribute(String _name, String _value) {
        m_trace.putAttribute(_name, _value);
    }

    @Override
    public void stop() {
        m_trace.stop();
    }
}