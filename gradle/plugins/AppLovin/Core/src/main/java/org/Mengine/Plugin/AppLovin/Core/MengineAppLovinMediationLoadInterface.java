package org.Mengine.Plugin.AppLovin.Core;

import androidx.annotation.NonNull;

import org.Mengine.Base.MengineServiceInvalidInitializeException;

public interface MengineAppLovinMediationLoadInterface {
    void onAdLoad(@NonNull MengineAppLovinMediationInterface _mediation, @NonNull MengineAppLovinMediationLoadedCallback _callback) throws MengineServiceInvalidInitializeException;
}