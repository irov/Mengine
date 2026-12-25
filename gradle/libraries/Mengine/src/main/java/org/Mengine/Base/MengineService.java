package org.Mengine.Base;

import androidx.annotation.AnyRes;
import androidx.annotation.BoolRes;
import androidx.annotation.IntegerRes;
import androidx.annotation.NonNull;
import androidx.annotation.Size;
import androidx.annotation.StringRes;

import org.json.JSONObject;

import java.util.Map;

public class MengineService implements MengineServiceInterface {
    private MengineApplication m_application;
    private MengineActivity m_activity;
    private String m_serviceName;
    private MengineTag m_serviceTag;
    private String m_embeddingName;
    private boolean m_embedding;
    private JSONObject m_serviceConfig = null;
    private Boolean m_availableStatus = null;
    private Boolean m_availableAnalytics = null;

    @Override
    public void onAppInitialize(@NonNull MengineApplication _application, @NonNull String _serviceName, boolean _embedding) {
        m_application = _application;
        m_serviceName = _serviceName;
        m_embedding = _embedding;

        m_serviceTag = MengineTag.of("MNG" + m_serviceName);
        m_embeddingName = "Android" + m_serviceName + "Plugin";
    }

    @Override
    public void onAppFinalize(@NonNull MengineApplication _application) {
        m_application = null;
    }

    @Override
    public void onActivityInitialize(@NonNull MengineActivity _activity) {
        m_activity = _activity;
    }

    @Override
    public void onActivityFinalize(@NonNull MengineActivity _activity) {
        m_activity = null;
    }

    @Override
    public MengineApplication getMengineApplication() {
        return m_application;
    }

    @Override
    public MengineActivity getMengineActivity() {
        return m_activity;
    }

    @Override
    public String getServiceName() {
        return m_serviceName;
    }

    @Override
    public MengineTag getServiceTag() {
        return m_serviceTag;
    }

    @Override
    public String getEmbeddingName() {
        return m_embeddingName;
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> T getService(Class<T> _cls) {
        T plugin = m_application.getService(_cls);

        return plugin;
    }

    @Override
    public Object newInstance(@NonNull String _name, boolean _required, Object ... _args) {
        ClassLoader cl = this.getClass().getClassLoader();

        if (cl == null) {
            return null;
        }

        Object instance = MengineUtils.newInstance(cl, m_serviceTag, _name, _required, _args);

        return instance;
    }

    @Override
    public boolean isAvailable() {
        if (m_availableStatus == null) {
            m_availableStatus = this.onAvailable(m_application);
        }

        return m_availableStatus;
    }

    @Override
    public boolean isEmbedding() {
        return m_embedding;
    }

    @Override
    public boolean hasOption(@NonNull String _option) {
        boolean value = MengineUtils.hasOption(m_application, _option);

        return value;
    }

    @Override
    public int getOptionValueInteger(@NonNull String _option, int _defaultValue) {
        int value = MengineUtils.getOptionValueInteger(m_application, _option, _defaultValue);

        return value;
    }

    @Override
    public long getOptionValueLong(@NonNull String _option, long _defaultValue) {
        long value = MengineUtils.getOptionValueLong(m_application, _option, _defaultValue);

        return value;
    }

    @Override
    public String getOptionValueString(@NonNull String _option, String _defaultValue) {
        String value = MengineUtils.getOptionValueString(m_application, _option, _defaultValue);

        return value;
    }

    @Override
    public void setStatisticInteger(@Size(min = 1, max = 40) String _key, long _value) {
        MengineStatistic.setInteger(_key, _value);
    }

    @Override
    public void increaseStatisticInteger(@Size(min = 1, max = 40) String _key, long _value) {
        if (_value == 0L) {
            return;
        }

        MengineStatistic.increaseInteger(_key, _value);
    }

    @Override
    public void decreaseStatisticInteger(@Size(min = 1, max = 40) String _key, long _value) {
        if (_value == 0L) {
            return;
        }

        MengineStatistic.decreaseInteger(_key, _value);
    }

    @Override
    public void setStatisticDouble(@Size(min = 1, max = 40) String _key, double _value) {
        MengineStatistic.setDouble(_key, _value);
    }

    @Override
    public void increaseStatisticDouble(@Size(min = 1, max = 40) String _key, double _value) {
        if (_value == 0.0) {
            return;
        }

        MengineStatistic.increaseDouble(_key, _value);
    }

    @Override
    public void decreaseStatisticDouble(@Size(min = 1, max = 40) String _key, double _value) {
        if (_value == 0.0) {
            return;
        }

        MengineStatistic.decreaseDouble(_key, _value);
    }

    @Override
    public boolean runOnUiThread(String _doc, Runnable _action) {
        if (m_activity == null) {
            this.logError("invalid run [%s] on UI thread"
                , _doc
            );

            return false;
        }

        m_activity.runOnUiThread(_action);

        return true;
    }

    @Override
    public String getUserId() {
        String userId = m_application.getUserId();

        return userId;
    }

    @Override
    public void setState(@NonNull @Size(min = 1L, max = 1024L) String _name, Object _value) {
        m_application.setState(_name, _value);
    }

    @Override
    public String logVerbose(@NonNull String _format, Object ... _args) {
        MengineTag t = this.getServiceTag();
        String m = MengineLog.logVerbose(t, _format, _args);

        return m;
    }

    @Override
    public String logDebug(@NonNull String _format, Object ... _args) {
        MengineTag t = this.getServiceTag();
        String m = MengineLog.logDebug(t, _format, _args);

        return m;
    }

    @Override
    public String logInfo(@NonNull String _format, Object ... _args) {
        MengineTag t = this.getServiceTag();
        String m = MengineLog.logInfo(t, _format, _args);

        return m;
    }

    @Override
    public String logMessage(@NonNull String _format, Object ... _args) {
        MengineTag t = this.getServiceTag();
        String m = MengineLog.logMessage(t, _format, _args);

        return m;
    }

    @Override
    public String logMessageRelease(@NonNull String _format, Object ... _args) {
        MengineTag t = this.getServiceTag();
        String m = MengineLog.logMessageRelease(t, _format, _args);

        return m;
    }

    @Override
    public String logWarning(@NonNull String _format, Object ... _args) {
        MengineTag t = this.getServiceTag();
        String m = MengineLog.logWarning(t, _format, _args);

        return m;
    }

    @Override
    public String logError(@NonNull String _format, Object ... _args) {
        MengineTag t = this.getServiceTag();
        String m = MengineLog.logError(t, _format, _args);

        return m;
    }

    @Override
    public void logException(@NonNull Throwable _e, @NonNull Map<String, Object> _attributes) {
        MengineTag t = this.getServiceTag();
        MengineLog.logException(t, _e, _attributes);
    }

    @Override
    public void assertionError(@NonNull String _format, Object ... _args) {
        MengineTag t = this.getServiceTag();
        MengineUtils.throwAssertionError(t, null, _format, _args);
    }

    @Override
    public JSONObject getServiceConfig() {
        if (m_serviceConfig == null) {
            JSONObject serviceConfig = MengineFragmentRemoteConfig.INSTANCE.getRemoteConfig(m_serviceName);

            m_serviceConfig = serviceConfig;
        }

        return m_serviceConfig;
    }

    @Override
    public String getServiceConfigOptString(@NonNull String _key, @NonNull String _defaultValue) {
        JSONObject serviceConfig = this.getServiceConfig();

        if (serviceConfig == null) {
            return _defaultValue;
        }

        String value = serviceConfig.optString(_key, _defaultValue);

        return value;
    }

    public boolean availableAnalytics() {
        if (m_availableAnalytics == null) {
            JSONObject serviceConfig = this.getServiceConfig();

            if (serviceConfig == null) {
                m_availableAnalytics = false;
            } else {
                boolean enabled = serviceConfig.optBoolean("enable_analytics", false);

                m_availableAnalytics = enabled;
            }
        }

        return m_availableAnalytics;
    }

    @Override
    public MengineAnalyticsEventBuilderInterface buildEvent(@Size(min = 1, max = 40) String _name) {
        if (this.availableAnalytics() == false) {
            MengineAnalyticsEventBuilderInterface eventBuilderDummy = MengineAnalytics.buildEventDummy(_name);
            eventBuilderDummy.addParameterString("service", m_serviceName);

            return eventBuilderDummy;
        }

        MengineAnalyticsEventBuilderInterface eventBuilder = MengineAnalytics.buildEvent(_name);
        eventBuilder.addParameterString("service", m_serviceName);

        return eventBuilder;
    }

    @Override
    public void nativeCall(@NonNull String _method, Object ... _args) {
        if (BuildConfig.MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED == false) {
            return;
        }

        String name = this.getEmbeddingName();

        MengineNativeCallQueue.pushCall(name, _method, _args);
    }

    @Override
    public void activateSemaphore(@NonNull String _name) {
        m_application.activateSemaphore(_name);
    }

    @Override
    public void activateSemaphore(@NonNull String _name, Object _value) {
        m_application.activateSemaphore(_name, _value);
    }

    @Override
    public void deactivateSemaphore(@NonNull String _name) {
        m_application.deactivateSemaphore(_name);
    }

    @Override
    public String getResourceName(@AnyRes int _id) {
        String value = m_application.getResourceName(_id);

        return value;
    }

    @Override
    public boolean getResourceBoolean(@BoolRes int _id) {
        boolean value = m_application.getResourceBoolean(_id);

        return value;
    }

    @Override
    public int getResourceInteger(@IntegerRes int _id) {
        int value = m_application.getResourceInteger(_id);

        return value;
    }

    @Override
    public String getResourceString(@StringRes int _id) {
        String value = m_application.getResourceString(_id);

        return value;
    }

    protected void invalidInitialize(String _format, Object ... _args) throws MengineServiceInvalidInitializeException {
        this.setState("invalid.service", m_serviceName);

        String message = MengineLog.buildTotalMsg(_format, _args);

        throw new MengineServiceInvalidInitializeException(message);
    }
}