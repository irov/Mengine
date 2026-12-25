package org.Mengine.Base;

import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;

import androidx.annotation.NonNull;

public interface MengineListenerActivity extends MengineServiceInterface {
    default void onCreate(@NonNull MengineActivity _activity, Bundle _savedInstanceState) throws MengineServiceInvalidInitializeException {
        //Empty
    }

    default void onPostCreate(@NonNull MengineActivity _activity, Bundle _savedInstanceState) throws MengineServiceInvalidInitializeException {
        //Empty
    }

    default void onActivityResultBefore(@NonNull MengineActivity _activity, int _requestCode, int _resultCode, Intent _data) {
        //Empty
    }

    default void onActivityResult(@NonNull MengineActivity _activity, int _requestCode, int _resultCode, Intent _data) {
        //Empty
    }

    default void onStart(@NonNull MengineActivity _activity) {
        //Empty
    }

    default void onStop(@NonNull MengineActivity _activity) {
        //Empty
    }

    default void onPause(@NonNull MengineActivity _activity) {
        //Empty
    }

    default void onResume(@NonNull MengineActivity _activity) {
        //Empty
    }

    default void onNewIntent(@NonNull MengineActivity _activity, Intent _intent) {
        //Empty
    }

    default void onDestroy(@NonNull MengineActivity _activity) {
        //Empty
    }

    default void onRestart(@NonNull MengineActivity _activity) {
        //Empty
    }

    default void onConfigurationChanged(@NonNull MengineActivity _activity, Configuration _newConfig) {
        //Empty
    }

    default void onRequestPermissionsResult(@NonNull MengineActivity _activity, int _requestCode, String[] _permissions, int[] _grantResults) {
        //Empty
    }
}