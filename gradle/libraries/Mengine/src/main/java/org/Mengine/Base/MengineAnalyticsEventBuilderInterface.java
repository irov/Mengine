package org.Mengine.Base;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.Size;

public interface MengineAnalyticsEventBuilderInterface {
    MengineAnalyticsEventBuilderInterface addParameterBoolean(@NonNull @Size(min = 1, max = 40) String _key, boolean _value);
    MengineAnalyticsEventBuilderInterface addParameterString(@NonNull @Size(min = 1, max = 40) String _key, @NonNull @Size(min = 0L,max = 100L) String _value);
    MengineAnalyticsEventBuilderInterface addParameterException(@NonNull @Size(min = 1, max = 40) String _key, @Nullable Exception _e);
    MengineAnalyticsEventBuilderInterface addParameterThrowable(@NonNull @Size(min = 1, max = 40) String _key, @NonNull Throwable _e);
    MengineAnalyticsEventBuilderInterface addParameterJSON(@NonNull @Size(min = 1, max = 40) String _key, @NonNull @Size(min = 0L,max = 100L) String _value);
    MengineAnalyticsEventBuilderInterface addParameterLong(@NonNull @Size(min = 1, max = 40) String _key, long _value);
    MengineAnalyticsEventBuilderInterface addParameterDouble(@NonNull @Size(min = 1, max = 40) String _key, double _value);
    long logAndFlush();
    long log();
}