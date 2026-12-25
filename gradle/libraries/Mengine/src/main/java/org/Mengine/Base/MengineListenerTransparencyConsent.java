package org.Mengine.Base;

import androidx.annotation.NonNull;

public interface MengineListenerTransparencyConsent extends MengineServiceInterface {
    void onMengineTransparencyConsent(@NonNull MengineApplication _application, @NonNull MengineParamTransparencyConsent _tcParam);
}
