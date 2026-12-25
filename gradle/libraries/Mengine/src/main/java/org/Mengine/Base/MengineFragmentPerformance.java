package org.Mengine.Base;

import java.util.Map;

public class MengineFragmentPerformance extends MengineFragment<MengineListenerPerformance> {
    public static MengineFragmentPerformance INSTANCE = null;

    MengineFragmentPerformance() {
        super(MengineListenerPerformance.class);

        INSTANCE = this;
    }

    public MenginePerformanceTrace startPerformanceTrace(String _name, Map<String, String> _attributes) {
        MenginePerformanceTrace trace = new MenginePerformanceTrace();

        this.propagate(MengineListenerPerformance::onMenginePerformanceTraceStart, trace, _name, _attributes);

        return trace;
    }
}
