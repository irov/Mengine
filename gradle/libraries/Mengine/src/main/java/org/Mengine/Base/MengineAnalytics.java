package org.Mengine.Base;

import androidx.annotation.Size;

import java.util.HashMap;
import java.util.Map;

public class MengineAnalytics {
    public static final MengineTag TAG = MengineTag.of("MNGAnalytics");

    private static final Map<String, Object> m_bases = new HashMap<>();
    private static final Map<String, Object> m_getter = new HashMap<>();

    static private void assertContext(String _key) {
        if (BuildConfig.DEBUG == false) {
            return;
        }

        if (MengineAnalytics.m_bases.containsKey(_key) == true) {
            MengineUtils.throwAssertionError(MengineAnalytics.TAG, null
                , "global analytics context parameter: %s already exist", _key
            );
        }
    }

    static private void assertGetter(String _key) {
        if (BuildConfig.DEBUG == false) {
            return;
        }

        if (MengineAnalytics.m_getter.containsKey(_key) == true) {
            MengineUtils.throwAssertionError(MengineAnalytics.TAG, null
                , "global analytics getter parameter: %s already exist", _key
            );
        }
    }

    static public void addContextParameterBoolean(@Size(min = 1, max = 40) String _key, boolean _value) {
        MengineAnalytics.assertContext(_key);
        MengineAnalytics.assertGetter(_key);

        MengineAnalytics.m_bases.put(_key, _value);
    }

    static public void addContextParameterString(@Size(min = 1, max = 40) String _key, @Size(min = 1L, max = 100L) String _value) {
        MengineAnalytics.assertContext(_key);
        MengineAnalytics.assertGetter(_key);

        MengineAnalytics.m_bases.put(_key, _value);
    }

    static public void addContextParameterLong(@Size(min = 1, max = 40) String _key, long _value) {
        MengineAnalytics.assertContext(_key);
        MengineAnalytics.assertGetter(_key);

        MengineAnalytics.m_bases.put(_key, _value);
    }

    static public void addContextParameterDouble(@Size(min = 1, max = 40) String _key, double _value) {
        MengineAnalytics.assertContext(_key);
        MengineAnalytics.assertGetter(_key);

        MengineAnalytics.m_bases.put(_key, _value);
    }

    static public void addContextGetterParameterBoolean(@Size(min = 1, max = 40) String _key, MengineAnalyticsGetter<Boolean> _value) {
        MengineAnalytics.assertContext(_key);
        MengineAnalytics.assertGetter(_key);

        MengineAnalytics.m_getter.put(_key, _value);
    }

    static public void addContextGetterParameterString(@Size(min = 1, max = 40) String _key, MengineAnalyticsGetter<String> _value) {
        MengineAnalytics.assertContext(_key);
        MengineAnalytics.assertGetter(_key);

        MengineAnalytics.m_getter.put(_key, _value);
    }

    static public void addContextGetterParameterLong(@Size(min = 1, max = 40) String _key, MengineAnalyticsGetter<Long> _value) {
        MengineAnalytics.assertContext(_key);
        MengineAnalytics.assertGetter(_key);

        MengineAnalytics.m_getter.put(_key, _value);
    }

    static public void addContextGetterParameterDouble(@Size(min = 1, max = 40) String _key, MengineAnalyticsGetter<Double> _value) {
        MengineAnalytics.assertContext(_key);
        MengineAnalytics.assertGetter(_key);

        MengineAnalytics.m_getter.put(_key, _value);
    }

    static public Map<String, Object> collapseContextParameters() {
        Map<String, Object> parameters = new HashMap<>(MengineAnalytics.m_bases);

        MengineAnalytics.collapseGetter(parameters);

        return parameters;
    }

    static private void collapseGetter(Map<? super String, Object> _parameters) {
        for (Map.Entry<String, Object> entry : MengineAnalytics.m_getter.entrySet()) {
            String key = entry.getKey();
            MengineAnalyticsGetter getter = (MengineAnalyticsGetter)entry.getValue();

            Object value = getter.get();

            _parameters.put(key, value);
        }
    }

    static public MengineAnalyticsEventBuilderInterface buildEvent(@Size(min = 1, max = 40) String _name) {
        Map<String, Object> parameters = new HashMap<>();

        MengineAnalytics.collapseGetter(parameters);

        MengineAnalyticsEventBuilderInterface eventBuilder = new MengineAnalyticsEventBuilder(MengineAnalytics.m_bases, parameters, _name);

        return eventBuilder;
    }

    static public MengineAnalyticsEventBuilderInterface buildEventDummy(@Size(min = 1, max = 40) String _name) {
        MengineAnalyticsEventBuilderInterface eventBuilder = new MengineAnalyticsEventBuilderDummy(_name);

        return eventBuilder;
    }
}