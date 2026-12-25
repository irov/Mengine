package org.Mengine.Base;

public class MengineSemaphore {
    private volatile boolean m_activated;
    private Object m_value;

    MengineSemaphore(boolean _activated, Object _value) {
        m_value = _value;
        m_activated = _activated;
    }

    public boolean isActivated() {
        return m_activated;
    }

    public Object getValue() {
        return m_value;
    }

    public void activate(Object _value) {
        m_value = _value;
        m_activated = true;
    }
}