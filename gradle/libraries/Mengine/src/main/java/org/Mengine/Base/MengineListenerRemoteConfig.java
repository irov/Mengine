package org.Mengine.Base;

import androidx.annotation.NonNull;

import org.json.JSONObject;

import java.util.Map;

public interface MengineListenerRemoteConfig extends MengineServiceInterface {
    void onMengineRemoteConfigFetch(@NonNull MengineApplication _application, boolean _updated, @NonNull Map<String, JSONObject> _configs, @NonNull Map<String, Integer> _ids);
}