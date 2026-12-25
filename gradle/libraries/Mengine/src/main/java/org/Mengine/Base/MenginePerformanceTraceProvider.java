package org.Mengine.Base;

public interface MenginePerformanceTraceProvider {
    void incrementMetric(String _name, long _value);
    void putMetric(String _name, long _value);

    void putAttribute(String _name, String _value);

    void stop();
}