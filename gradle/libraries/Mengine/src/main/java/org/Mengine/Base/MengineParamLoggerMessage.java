package org.Mengine.Base;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class MengineParamLoggerMessage {
    public MengineParamLoggerMessage(@NonNull MengineLoggerMessageSource _source, @NonNull MengineTag _category, @NonNull String _thread, int _level, int _filter, @Nullable String _file, int _line, @Nullable String _function, @NonNull String _data) {
        this.MESSAGE_SOURCE = _source;
        this.MESSAGE_CATEGORY = _category;
        this.MESSAGE_THREAD = _thread;
        this.MESSAGE_LEVEL = _level;
        this.MESSAGE_FILTER = _filter;
        this.MESSAGE_FILE = _file;
        this.MESSAGE_LINE = _line;
        this.MESSAGE_FUNCTION = _function;
        this.MESSAGE_DATA = _data;
    }

    @NonNull public final MengineLoggerMessageSource MESSAGE_SOURCE;
    @NonNull public final MengineTag MESSAGE_CATEGORY;
    @NonNull public final String MESSAGE_THREAD;
    public final int MESSAGE_LEVEL;
    public final int MESSAGE_FILTER;
    @Nullable public final String MESSAGE_FILE;
    public final int MESSAGE_LINE;
    @Nullable public final String MESSAGE_FUNCTION;
    @NonNull public final String MESSAGE_DATA;
}