package org.Mengine.Base;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.Size;

import java.util.Map;

public class MengineAnalyticsEventBuilder implements MengineAnalyticsEventBuilderInterface {
    private final String m_name;
    private final Map<String, Object> m_bases;
    private final Map<String, Object> m_parameters;

    MengineAnalyticsEventBuilder(Map<String, Object> _bases, Map<String, Object> _parameters, @NonNull @Size(min = 1, max = 40) String _name) {
        m_bases = _bases;
        m_parameters = _parameters;
        m_name = _name;
    }

    private void assertBases(@NonNull String _key) {
        if (BuildConfig.DEBUG == false) {
            return;
        }

        if (m_bases.containsKey(_key)) {
            MengineUtils.throwAssertionError(MengineAnalytics.TAG, null
                , "event builder: %s parameter: %s already exist in context", m_name, _key
            );
        }
    }

    private void assertParameters(@NonNull String _key) {
        if (BuildConfig.DEBUG == false) {
            return;
        }

        if (m_parameters.containsKey(_key)) {
            MengineUtils.throwAssertionError(MengineAnalytics.TAG, null
                , "event builder: %s parameter: %s already exist in parameters", m_name, _key
            );
        }
    }

    private void assertJSON(@NonNull String _key, @NonNull String _json) {
        if (BuildConfig.DEBUG == false) {
            return;
        }

        if (MengineUtils.validateJSON(_json) == false) {
            MengineUtils.throwAssertionError(MengineAnalytics.TAG, null
                , "event builder: %s parameter: %s invalid json: %s", m_name, _key, _json
            );
        }
    }

    @Override
    public MengineAnalyticsEventBuilderInterface addParameterBoolean(@NonNull @Size(min = 1, max = 40) String _key, boolean _value) {
        this.assertBases(_key);
        this.assertParameters(_key);

        m_parameters.put(_key, _value);

        return this;
    }

    @Override
    public MengineAnalyticsEventBuilderInterface addParameterString(@NonNull @Size(min = 1, max = 40) String _key, @NonNull @Size(min = 0L,max = 100L) String _value) {
        this.assertBases(_key);
        this.assertParameters(_key);

        m_parameters.put(_key, _value);

        return this;
    }

    @Override
    public MengineAnalyticsEventBuilderInterface addParameterException(@NonNull @Size(min = 1, max = 40) String _key, @Nullable Exception _e) {
        String message = _e != null ? _e.getMessage() : null;

        this.addParameterString(_key, message != null ? message : "null");

        return this;
    }

    @Override
    public MengineAnalyticsEventBuilderInterface addParameterThrowable(@NonNull @Size(min = 1, max = 40) String _key, @NonNull Throwable _e) {
        String message = _e.getMessage();

        this.addParameterString(_key, message != null ? message : "null");

        return this;
    }

    @Override
    public MengineAnalyticsEventBuilderInterface addParameterJSON(@NonNull @Size(min = 1, max = 40) String _key, @NonNull @Size(min = 0L,max = 100L) String _value) {
        this.assertJSON(_key, _value);

        this.addParameterString(_key, _value);

        return this;
    }

    @Override
    public MengineAnalyticsEventBuilderInterface addParameterLong(@NonNull @Size(min = 1, max = 40) String _key, long _value) {
        this.assertBases(_key);
        this.assertParameters(_key);

        m_parameters.put(_key, _value);

        return this;
    }

    @Override
    public MengineAnalyticsEventBuilderInterface addParameterDouble(@NonNull @Size(min = 1, max = 40) String _key, double _value) {
        this.assertBases(_key);
        this.assertParameters(_key);

        m_parameters.put(_key, _value);

        return this;
    }

    @Override
    public long logAndFlush() {
        long timestamp = this.log();

        MengineFragmentAnalytics.INSTANCE.analyticsFlush();

        return timestamp;
    }

    @Override
    public long log() {
        long timestamp = MengineUtils.getTimestamp();

        MengineParamAnalyticsEvent param = new MengineParamAnalyticsEvent(MengineAnalyticsEventCategory.MengineAnalyticsEventCategory_System
            , m_name
            , timestamp
            , m_bases
            , m_parameters
        );

        MengineFragmentAnalytics.INSTANCE.analyticsEvent(param);

        return timestamp;
    }
}