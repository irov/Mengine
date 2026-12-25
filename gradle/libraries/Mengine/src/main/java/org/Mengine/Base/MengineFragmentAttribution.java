package org.Mengine.Base;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class MengineFragmentAttribution extends MengineFragment<MengineListenerAttribution> {
    public static MengineFragmentAttribution INSTANCE;

    private final Map<String, Object> m_values = new HashMap<>();

    MengineFragmentAttribution() {
        super(MengineListenerAttribution.class);

        INSTANCE = this;
    }

    private static native void nativeClearProject();

    public void clearProject() {
        MengineFragmentAttribution.nativeClearProject();
    }

    public void setAttribution(@NonNull String _name, @Nullable Object _value) {
        MengineUtils.performOnMainThread(() -> {
            synchronized (this) {
                if (m_values.containsKey(_name) == true && Objects.equals(m_values.get(_name), _value) == true) {
                    return;
                }

                m_values.put(_name, _value);
            }

            this.propagate(MengineListenerAttribution::onMengineAttribution, _name, _value);
        });
    }
}
