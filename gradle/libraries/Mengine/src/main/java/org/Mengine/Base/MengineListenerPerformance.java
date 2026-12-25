package org.Mengine.Base;

import androidx.annotation.NonNull;

import java.util.Map;

public interface MengineListenerPerformance extends MengineServiceInterface {
    void onMenginePerformanceTraceStart(@NonNull MengineApplication _application, @NonNull MenginePerformanceTrace _trace, String _name, Map<String, String> _attributes);
}
