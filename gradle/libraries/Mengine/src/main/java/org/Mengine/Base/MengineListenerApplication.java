package org.Mengine.Base;

import android.content.Context;
import android.content.res.Configuration;

import androidx.annotation.NonNull;

import java.util.Map;

public interface MengineListenerApplication extends MengineServiceInterface {
    default void onAppPreInit(@NonNull MengineApplication _application) throws MengineServiceInvalidInitializeException {
        //Empty
    }

    default void onAppInit(@NonNull MengineApplication _application, boolean _isMainProcess) throws MengineServiceInvalidInitializeException {
        //Empty
    }

    default void onAppPrepare(@NonNull MengineApplication _application) throws MengineServiceInvalidInitializeException {
        //Empty
    }

    default void onAppCreate(@NonNull MengineApplication _application) throws MengineServiceInvalidInitializeException {
        //Empty
    }

    default void onAppPost(@NonNull MengineApplication _application) throws MengineServiceInvalidInitializeException {
        //Empty
    }

    default void onAppTerminate(@NonNull MengineApplication _application) {
        //Empty
    }

    default void onAppAttachBaseContext(@NonNull MengineApplication _application, Context _base) {
        //Empty
    }

    default void onAppConfigurationChanged(@NonNull MengineApplication _application, @NonNull Configuration _newConfig) {
        //Empty
    }

    default void onAppLowMemory(@NonNull MengineApplication _application) {
        //Empty
    }

    default void onAppTrimMemory(@NonNull MengineApplication _application, int _level) {
        //Empty
    }

    default void onAppState(@NonNull MengineApplication _application, @NonNull Map<String, Object> _states, @NonNull String _name, Object _value) {
        //Empty
    }
}
