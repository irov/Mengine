package org.Mengine.Base;

import androidx.annotation.NonNull;

public interface MengineListenerPushToken extends MengineServiceInterface {
    void onMengineChangePushToken(@NonNull MengineApplication _application, String _token);
}
