package org.Mengine.Base;

import android.os.Handler;
import android.os.Looper;
import android.os.Message;

import androidx.annotation.NonNull;

public class MengineCommandHandler extends Handler {
    public static final MengineTag TAG = MengineTag.of("MNGCommandHandler");

    protected final MengineActivity m_activity;

    public MengineCommandHandler(@NonNull Looper _looper, @NonNull MengineActivity _activity) {
        super(_looper);

        m_activity = _activity;
    }

    @Override
    public void handleMessage(@NonNull Message _msg) {
        // ToDo
    }
}