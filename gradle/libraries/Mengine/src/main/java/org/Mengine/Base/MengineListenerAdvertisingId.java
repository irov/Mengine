package org.Mengine.Base;

import androidx.annotation.NonNull;

public interface MengineListenerAdvertisingId extends MengineServiceInterface {
    void onMengineAdvertisingId(@NonNull MengineApplication _application, String _advertisingId, boolean _limitAdTracking);
}