package org.Mengine.Base;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.Size;

public class MengineAnalyticsEventBuilderDummy implements MengineAnalyticsEventBuilderInterface {

    MengineAnalyticsEventBuilderDummy(@NonNull @Size(min = 1, max = 40) String _name) {
    }

    @Override
    public MengineAnalyticsEventBuilderInterface addParameterBoolean(@NonNull @Size(min = 1, max = 40) String _key, boolean _value) {

        return this;
    }

    @Override
    public MengineAnalyticsEventBuilderInterface addParameterString(@NonNull @Size(min = 1, max = 40) String _key, @NonNull @Size(min = 0L,max = 100L) String _value) {
        return this;
    }

    @Override
    public MengineAnalyticsEventBuilderInterface addParameterException(@NonNull @Size(min = 1, max = 40) String _key, @Nullable Exception _e) {
        return this;
    }

    @Override
    public MengineAnalyticsEventBuilderInterface addParameterThrowable(@NonNull @Size(min = 1, max = 40) String _key, @NonNull Throwable _e) {
        return this;
    }

    @Override
    public MengineAnalyticsEventBuilderInterface addParameterJSON(@NonNull @Size(min = 1, max = 40) String _key, @NonNull @Size(min = 0L,max = 100L) String _value) {
        return this;
    }

    @Override
    public MengineAnalyticsEventBuilderInterface addParameterLong(@NonNull @Size(min = 1, max = 40) String _key, long _value) {
        return this;
    }

    @Override
    public MengineAnalyticsEventBuilderInterface addParameterDouble(@NonNull @Size(min = 1, max = 40) String _key, double _value) {
        return this;
    }

    @Override
    public long logAndFlush() {
        long timestamp = this.log();

        return timestamp;
    }

    @Override
    public long log() {
        long timestamp = MengineUtils.getTimestamp();

        return timestamp;
    }
}