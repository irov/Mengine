package org.Mengine.Base;

import android.os.Process;

import androidx.annotation.NonNull;

import java.util.Map;
import java.util.concurrent.CountDownLatch;

public class MengineMain implements Runnable {
    public static final MengineTag TAG = MengineTag.of("MNGMain");

    protected static final CountDownLatch m_runLatch = new CountDownLatch(1);

    protected final Object m_nativeApplication;

    protected Thread m_thread;
    private volatile boolean m_quitRequested;

    public MengineMain(@NonNull Object _nativeApplication) {
        m_nativeApplication = _nativeApplication;
        m_quitRequested = false;
    }

    public static void runLatch() {
        m_runLatch.countDown();
    }

    public boolean start() {
        MengineLog.logInfo(TAG, "main start");

        m_thread = new Thread(this, "MNGMain");

        try {
            m_thread.start();
        } catch (final Exception e) {
            MengineLog.logInfo(TAG, "main start exception: %s"
                , e.getMessage()
            );

            MenginePlatformEventQueue.close();

            return false;
        }

        return true;
    }

    public synchronized void quit() {
        if (m_quitRequested == true) {
            return;
        }

        m_quitRequested = true;
        MenginePlatformEventQueue.pushQuitEvent();
    }

    public boolean isQuitRequested() {
        return m_quitRequested;
    }

    public void stop() {
        MengineLog.logInfo(TAG, "main join");

        m_thread.interrupt();

        try {
            m_thread.join();
        } catch (final InterruptedException e) {
            MengineLog.logInfo(TAG, "main join interrupted: %s"
                , e.getMessage()
            );
        }

        m_thread = null;

        MengineLog.logInfo(TAG, "main stopped");
    }

    @Override
    public void run() {
        try {
            MengineLog.logInfo(TAG, "main wait latch");

            try {
                m_runLatch.await();
            } catch (final InterruptedException e) {
                Thread.currentThread().interrupt();

                return;
            }

            MengineLog.logInfo(TAG, "main run");

            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_DISPLAY);
            } catch (final Exception e) {
                MengineLog.logInfo(TAG, "modify main thread priority exception: %s"
                    , e.getMessage()
                );
            }

            if (MengineNative.AndroidMain_main(m_nativeApplication) == false) {
                if (m_thread.isInterrupted() == false) {
                    if (MengineActivity.INSTANCE == null) {
                        MengineApplication.INSTANCE.invalidInitialize(new MengineServiceInvalidInitializeException("main finish with failed"), Map.of());
                    } else {
                        MengineActivity.INSTANCE.finishWithAlertDialog("main finish with failed");
                    }
                } else {
                    MengineLog.logInfo(TAG, "main finish with failed");
                }

                return;
            }

            MengineLog.logInfo(TAG, "main finish successful");
        } finally {
            MenginePlatformEventQueue.close();
        }

        if (m_quitRequested == true) {
            MengineLog.logInfo(TAG, "main quit process");

            MengineUtils.performOnMainThread(() -> {
                MengineApplication.INSTANCE.terminateProcess();
            });
        }
    }
}
