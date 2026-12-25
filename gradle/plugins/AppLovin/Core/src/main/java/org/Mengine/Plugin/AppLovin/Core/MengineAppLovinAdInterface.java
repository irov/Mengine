package org.Mengine.Plugin.AppLovin.Core;

import androidx.annotation.NonNull;

import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineFactorable;

public interface MengineAppLovinAdInterface extends MengineFactorable {
    String getAdUnitId();

    void onActivityCreate(@NonNull MengineActivity _activity);
    void onActivityDestroy(@NonNull MengineActivity _activity);

    void loadAd();
}
