package org.Mengine.Base;

import androidx.annotation.NonNull;

public class MengineFragmentLogger extends MengineFragment<MengineListenerLogger> {
    public static MengineFragmentLogger INSTANCE = null;

    MengineFragmentLogger() {
        super(MengineListenerLogger.class);

        INSTANCE = this;
    }

    public void log(@NonNull MengineParamLoggerMessage _message) {
        this.propagate(MengineListenerLogger::onMengineLog, _message);
    }

    public void exception(@NonNull MengineParamLoggerException _exception) {
        this.propagate(MengineListenerLogger::onMengineException, _exception);
    }
}
