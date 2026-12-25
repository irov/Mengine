package org.Mengine.Base;

import androidx.annotation.AnyRes;
import androidx.annotation.BoolRes;
import androidx.annotation.IntegerRes;
import androidx.annotation.NonNull;
import androidx.annotation.Size;
import androidx.annotation.StringRes;

import org.json.JSONObject;

import java.util.Map;

public interface MengineServiceInterface {
    default boolean onAvailable(@NonNull MengineApplication _application) {
        //Override

        return true;
    }

    void onAppInitialize(@NonNull MengineApplication _application, @NonNull String _serviceName, boolean _embedding);
    void onAppFinalize(@NonNull MengineApplication _application);

    void onActivityInitialize(@NonNull MengineActivity _activity);
    void onActivityFinalize(@NonNull MengineActivity _activity);

    MengineApplication getMengineApplication();
    MengineActivity getMengineActivity();

    default void onLoad(@NonNull MengineApplication _application, @NonNull MengineBundle _bundle) {
        //Override
    }

    default MengineBundle onSave(@NonNull MengineApplication _application) {
        return null;
    }

    String getServiceName();
    MengineTag getServiceTag();
    String getEmbeddingName();

    <T> T getService(Class<T> _cls);
    Object newInstance(@NonNull String _name, boolean _required, Object ... _args);

    boolean isAvailable();
    boolean isEmbedding();

    boolean hasOption(@NonNull String _option);
    int getOptionValueInteger(@NonNull String _option, int _defaultValue);
    long getOptionValueLong(@NonNull String _option, long _defaultValue);
    String getOptionValueString(@NonNull String _option, String _defaultValue);

    void setStatisticInteger(@Size(min = 1, max = 40) String _key, long _value);
    void increaseStatisticInteger(@Size(min = 1, max = 40) String _key, long _value);
    void decreaseStatisticInteger(@Size(min = 1, max = 40) String _key, long _value);
    void setStatisticDouble(@Size(min = 1, max = 40) String _key, double _value);
    void increaseStatisticDouble(@Size(min = 1, max = 40) String _key, double _value);
    void decreaseStatisticDouble(@Size(min = 1, max = 40) String _key, double _value);

    JSONObject getServiceConfig();
    String getServiceConfigOptString(@NonNull String _key, @NonNull String _defaultValue);

    boolean runOnUiThread(String _doc, Runnable _action);

    String getUserId();

    void setState(@NonNull @Size(min = 1L, max = 1024L) String _name, Object _value);

    String logVerbose(@NonNull String _format, Object ... _args);
    String logDebug(@NonNull String _format, Object ... _args);
    String logInfo(@NonNull String _format, Object ... _args);
    String logMessage(@NonNull String _format, Object ... _args);
    String logMessageRelease(@NonNull String _format, Object ... _args);
    String logWarning(@NonNull String _format, Object ... _args);
    String logError(@NonNull String _format, Object ... _args);

    void logException(@NonNull Throwable _e, @NonNull Map<String, Object> _attributes);

    void assertionError(@NonNull String _format, Object ... _args);

    MengineAnalyticsEventBuilderInterface buildEvent(@Size(min = 1, max = 40) String _name);

    void nativeCall(@NonNull String _method, Object ... _args);

    void activateSemaphore(@NonNull String _name);
    void activateSemaphore(@NonNull String _name, Object _value);
    void deactivateSemaphore(@NonNull String _name);

    String getResourceName(@AnyRes int _id);
    boolean getResourceBoolean(@BoolRes int _id);
    int getResourceInteger(@IntegerRes int _id);
    String getResourceString(@StringRes int _id);
}
