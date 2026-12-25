package org.Mengine.Base;

import androidx.annotation.NonNull;

import java.util.Map;

public class MengineParamAnalyticsEvent {
    public MengineParamAnalyticsEvent(@NonNull MengineAnalyticsEventCategory _category, @NonNull String _eventName, long _timestamp, Map<String, Object> _bases, Map<String, Object> _parameters) {
        this.ANALYTICS_CATEGORY = _category;
        this.ANALYTICS_NAME = _eventName;
        this.ANALYTICS_TIMESTAMP = _timestamp;
        this.ANALYTICS_BASES = _bases;
        this.ANALYTICS_PARAMETERS = _parameters;
    }

    public final @NonNull MengineAnalyticsEventCategory ANALYTICS_CATEGORY;
    public final @NonNull String ANALYTICS_NAME;
    public final long ANALYTICS_TIMESTAMP;
    public final Map<String, Object> ANALYTICS_BASES;
    public final Map<String, Object> ANALYTICS_PARAMETERS;
}