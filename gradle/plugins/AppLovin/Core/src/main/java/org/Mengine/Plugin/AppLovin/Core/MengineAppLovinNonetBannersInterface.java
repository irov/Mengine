package org.Mengine.Plugin.AppLovin.Core;

import androidx.annotation.NonNull;

import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineFactorable;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.json.JSONObject;

import java.util.Map;

public interface MengineAppLovinNonetBannersInterface extends MengineFactorable {
    void onAppCreate(@NonNull MengineApplication _application, @NonNull MengineAppLovinPluginInterface _plugin) throws MengineServiceInvalidInitializeException;
    void onAppTerminate(@NonNull MengineApplication _application, @NonNull MengineAppLovinPluginInterface _plugin);

    void onMengineRemoteConfigFetch(@NonNull MengineApplication _application, boolean _updated, @NonNull Map<String, JSONObject> _configs, @NonNull Map<String, Integer> _ids);

    void onActivityCreate(@NonNull MengineActivity _activity);
    void onActivityDestroy(@NonNull MengineActivity _activity);

    void show();
    void hide();
}