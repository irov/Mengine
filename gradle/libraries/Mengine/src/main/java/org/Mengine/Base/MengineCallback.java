package org.Mengine.Base;

import java.util.Map;

@FunctionalInterface
public interface MengineCallback {
    void call(boolean _successful, Map<String, Object> _params);

    static MengineCallback onMainThread(MengineCallback _callback) {
        return new MengineCallback() {
            @Override
            public void call(boolean _successful, Map<String, Object> _params) {
                MengineUtils.performOnMainThread(() -> {
                    _callback.call(_successful, _params);
                });
            }
        };
    }
}
