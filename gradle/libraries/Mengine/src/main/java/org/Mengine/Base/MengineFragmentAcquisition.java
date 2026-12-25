package org.Mengine.Base;

import androidx.annotation.NonNull;

public class MengineFragmentAcquisition extends MengineFragment<MengineListenerAcquisition> {
    public static MengineFragmentAcquisition INSTANCE = null;

    MengineFragmentAcquisition() {
        super(MengineListenerAcquisition.class);

        INSTANCE = this;
    }

    public void changeADID(@NonNull String _adid) {
        this.propagate(MengineListenerAcquisition::onADIDChange, _adid);
    }

    public void changeAcquisition(@NonNull MengineParamAcquisition _acquisition) {
        this.propagate(MengineListenerAcquisition::onAcquisitionChange, _acquisition);
    }
}