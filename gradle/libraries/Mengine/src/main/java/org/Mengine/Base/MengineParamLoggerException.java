package org.Mengine.Base;

import androidx.annotation.NonNull;

import java.util.Map;

public class MengineParamLoggerException {
    public MengineParamLoggerException(@NonNull MengineTag _category, @NonNull Throwable _exception, @NonNull String _thread, @NonNull Map<String, Object> _attributes) {
        this.EXCEPTION_CATEGORY = _category;
        this.EXCEPTION_THROWABLE = _exception;
        this.EXCEPTION_THREAD = _thread;
        this.EXCEPTION_ATTRIBUTES = _attributes;
    }

    @NonNull public final MengineTag EXCEPTION_CATEGORY;
    @NonNull public final Throwable EXCEPTION_THROWABLE;
    @NonNull public final String EXCEPTION_THREAD;
    @NonNull public final Map<String, Object> EXCEPTION_ATTRIBUTES;
}