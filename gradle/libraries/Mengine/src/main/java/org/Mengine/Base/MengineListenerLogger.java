package org.Mengine.Base;

import androidx.annotation.NonNull;

public interface MengineListenerLogger extends MengineServiceInterface {
    void onMengineLog(@NonNull MengineApplication _application, @NonNull MengineParamLoggerMessage _message);
    void onMengineException(@NonNull MengineApplication _application, @NonNull MengineParamLoggerException _exception);
}
