package org.Mengine.Base;

import androidx.annotation.NonNull;

public class MengineAdMediation {
    public final static MengineAdMediation ADMEDIATION_APPLOVINMAX = new MengineAdMediation("ADMEDIATION_APPLOVINMAX");
    public final static MengineAdMediation ADMEDIATION_ADMOB = new MengineAdMediation("ADMEDIATION_ADMOB");

    private final String m_name;

    MengineAdMediation(@NonNull String _name) {
        m_name = _name;
    }

    public String getName() {
        return m_name;
    }

    @Override
    @NonNull
    public String toString() {
        return m_name;
    }
}