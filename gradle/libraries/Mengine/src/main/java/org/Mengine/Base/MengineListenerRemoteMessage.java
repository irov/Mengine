package org.Mengine.Base;

import androidx.annotation.NonNull;

public interface MengineListenerRemoteMessage extends MengineServiceInterface {
    default boolean onMengineRemoteMessageReceived(@NonNull MengineApplication _application, @NonNull MengineParamRemoteMessage _message) {
        //Empty

        return false;
    }

    default void onMengineRemoteMessageDeleted(@NonNull MengineApplication _application) {
        //Empty
    }

    default void onMengineRemoteMessageNewToken(@NonNull MengineApplication _application, String _token) {
        //Empty
    }
}
