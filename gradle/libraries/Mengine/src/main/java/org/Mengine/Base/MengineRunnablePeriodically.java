package org.Mengine.Base;

import android.os.Handler;

public class MengineRunnablePeriodically implements Runnable {
    private final Handler handler;
    private final Runnable runnable;
    private final long period;

    MengineRunnablePeriodically(Handler _handler, Runnable _runnable, long _period) {
        this.handler = _handler;
        this.runnable = _runnable;
        this.period = _period;
    }

    public void start(long _delay) {
        handler.postDelayed(this, _delay);
    }

    @Override
    public void run() {
        runnable.run();

        handler.postDelayed(this, period);
    }

    public void cancel() {
        handler.removeCallbacks(this);
    }
}