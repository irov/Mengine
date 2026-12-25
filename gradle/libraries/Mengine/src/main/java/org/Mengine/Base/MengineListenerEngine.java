package org.Mengine.Base;

import androidx.annotation.NonNull;

public interface MengineListenerEngine extends MengineServiceInterface {
    default void onMengineInitializeBaseServices(@NonNull MengineApplication _application) {
        //Empty
    }

    default void onMengineCreateApplication(@NonNull MengineApplication _application) {
        //Empty
    }

    default void onMenginePlatformRun(@NonNull MengineApplication _application) {
        //Empty
    }

    default void onMenginePlatformStop(@NonNull MengineApplication _application) {
        //Empty
    }

    default void onMengineCaughtException(@NonNull MengineApplication _application, Throwable _e) {
        //Empty
    }

    default void onMengineAbort(@NonNull MengineApplication _application, @NonNull String _message) {
        //Empty
    }
}