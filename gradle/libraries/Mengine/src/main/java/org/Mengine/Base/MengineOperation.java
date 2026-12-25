package org.Mengine.Base;

import androidx.annotation.AnyThread;
import androidx.annotation.MainThread;
import androidx.annotation.NonNull;

import java.util.concurrent.atomic.AtomicBoolean;

public abstract class MengineOperation<T> {
    private static final MengineTag TAG = MengineTag.of("MNGOperation");

    private final String m_format;
    private final Object[] m_args;
    private final AtomicBoolean m_completed;

    protected MengineOperation(@NonNull String _format, Object ... _args) {
        m_format = _format;
        m_args = _args;
        m_completed = new AtomicBoolean(false);
    }

    @AnyThread
    public boolean isCompleted() {
        return m_completed.get();
    }

    @AnyThread
    public final void complete(T _result) {
        if (m_completed.compareAndSet(false, true) == false) {
            String name = MengineLog.buildTotalMsg(m_format, m_args);

            MengineLog.logError(MengineOperation.TAG, "operation '%s' already completed"
                , name
            );

            return;
        }

        MengineUtils.performOnMainThread(() -> {
            this.onComplete(_result);
        });
    }

    @MainThread
    protected abstract void onComplete(T _result);
}
