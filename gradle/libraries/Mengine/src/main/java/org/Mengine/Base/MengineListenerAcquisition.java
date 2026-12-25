package org.Mengine.Base;

import androidx.annotation.NonNull;

public interface MengineListenerAcquisition extends MengineServiceInterface {
    void onADIDChange(@NonNull MengineApplication _application, @NonNull String _adid);
    void onAcquisitionChange(@NonNull MengineApplication _application, @NonNull MengineParamAcquisition _acquisition);
}