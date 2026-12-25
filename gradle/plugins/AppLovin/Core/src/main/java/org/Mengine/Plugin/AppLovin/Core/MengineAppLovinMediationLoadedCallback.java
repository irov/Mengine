package org.Mengine.Plugin.AppLovin.Core;

import androidx.annotation.NonNull;

public interface MengineAppLovinMediationLoadedCallback {
    void onAdLoaded(@NonNull MengineAppLovinMediationInterface _mediation);
    void onAdLoadFailed(@NonNull MengineAppLovinMediationInterface _mediation, @NonNull Exception _exception);
}