package org.Mengine.Base;

import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.Surface;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;

public class MenginePlatformEventQueue {
    private static final MengineTag TAG = MengineTag.of("MNGPlatformEventQueue");

    public static final int FREEZE_UPDATE = 1 << 0;
    public static final int FREEZE_RENDER = 1 << 1;
    public static final int FREEZE_SOUND = 1 << 2;
    public static final int FREEZE_ALL = FREEZE_UPDATE | FREEZE_RENDER | FREEZE_SOUND;

    public sealed interface PlatformEvent permits
        QuitEvent, PauseEvent, ResumeEvent, StopEvent, StartEvent, RestartEvent, DestroyEvent,
        FreezeEvent, UnfreezeEvent, SurfaceCreateEvent, SurfaceDestroyEvent, SurfaceChangedEvent, WindowInsetsEvent,
        ClipboardChangedEvent, WindowFocusChangedEvent, LowMemoryEvent, TrimMemoryEvent, ChangeLocaleEvent,
        IntentStartEvent, IntentNewEvent {
    }

    record QuitEvent() implements PlatformEvent {}
    record PauseEvent(float x, float y) implements PlatformEvent {}
    record ResumeEvent(float x, float y) implements PlatformEvent {}
    record StopEvent() implements PlatformEvent {}
    record StartEvent() implements PlatformEvent {}
    record RestartEvent() implements PlatformEvent {}
    record DestroyEvent() implements PlatformEvent {}
    record FreezeEvent(int flags, @Nullable Consumer<Boolean> completion) implements PlatformEvent {}
    record UnfreezeEvent(int flags) implements PlatformEvent {}
    record SurfaceCreateEvent(Surface surface) implements PlatformEvent {}
    record SurfaceDestroyEvent(CountDownLatch released) implements PlatformEvent {}
    record SurfaceChangedEvent(Surface surface, int surfaceWidth, int surfaceHeight, int deviceWidth, int deviceHeight, float rate) implements PlatformEvent {}
    record WindowInsetsEvent(Rect safeArea, Rect displayCutout) implements PlatformEvent {}
    record ClipboardChangedEvent() implements PlatformEvent {}
    record WindowFocusChangedEvent(boolean focus) implements PlatformEvent {}
    record LowMemoryEvent() implements PlatformEvent {}
    record TrimMemoryEvent(int level) implements PlatformEvent {}
    record ChangeLocaleEvent(String locale) implements PlatformEvent {}
    record IntentStartEvent(String action, String data, String type, int flags, Map<String, Object> extras) implements PlatformEvent {
        // The generated record toString exposes extras values, which may contain sensitive data.
        @NonNull
        @Override
        public String toString() {
            String description = "IntentStartEvent{action='" + action + '\''
                + ", data='" + data + '\''
                + ", type='" + type + '\''
                + ", flags=" + flags
                + ", extras=" + extras.size()
                + '}';

            return description;
        }
    }
    record IntentNewEvent(String action, String data, String type, int flags, Map<String, Object> extras) implements PlatformEvent {
        // The generated record toString exposes extras values, which may contain sensitive data.
        @NonNull
        @Override
        public String toString() {
            String description = "IntentNewEvent{action='" + action + '\''
                + ", data='" + data + '\''
                + ", type='" + type + '\''
                + ", flags=" + flags
                + ", extras=" + extras.size()
                + '}';

            return description;
        }
    }

    private static final Object m_syncEvents = new Object();
    private static final List<PlatformEvent> m_events = new ArrayList<>();
    private static final List<PlatformEvent> m_eventsAux = new ArrayList<>();
    private static volatile boolean m_quitEventQueued;
    private static volatile boolean m_closed;

    protected static boolean pushEvent(PlatformEvent _event) {
        if (BuildConfig.DEBUG == true) {
            MengineLog.logInfo(TAG, "platform event pushed: %s", _event);
        }

        synchronized (m_syncEvents) {
            if (m_closed == true) {
                return false;
            }

            m_events.add(_event);
        }

        return true;
    }

    static void close() {
        List<PlatformEvent> pendingEvents;

        synchronized (m_syncEvents) {
            if (m_closed == true) {
                return;
            }

            m_closed = true;
            pendingEvents = new ArrayList<>(m_eventsAux);
            pendingEvents.addAll(m_events);
            m_eventsAux.clear();
            m_events.clear();
        }

        for (PlatformEvent event : pendingEvents) {
            if (event instanceof SurfaceDestroyEvent surfaceDestroyEvent) {
                CountDownLatch released = surfaceDestroyEvent.released();
                released.countDown();
            } else if (event instanceof FreezeEvent freezeEvent) {
                Consumer<Boolean> completion = freezeEvent.completion();

                if (completion == null) {
                    continue;
                }

                MengineUtils.performOnMainThread(() -> {
                    completion.accept(false);
                });
            }
        }
    }

    public static void pushPauseEvent(float _x, float _y) {
        MengineNative.AndroidPlatform_lockActivity();
        MenginePlatformEventQueue.pushEvent(new PauseEvent(_x, _y));
        MengineNative.AndroidPlatform_unlockActivity();
    }

    public static void pushResumeEvent(float _x, float _y) {
        MengineNative.AndroidPlatform_lockActivity();
        MenginePlatformEventQueue.pushEvent(new ResumeEvent(_x, _y));
        MengineNative.AndroidPlatform_unlockActivity();
    }

    public static void pushStopEvent() {
        MengineNative.AndroidPlatform_lockActivity();
        MenginePlatformEventQueue.pushEvent(new StopEvent());
        MengineNative.AndroidPlatform_unlockActivity();
    }

    public static void pushStartEvent() {
        MengineNative.AndroidPlatform_lockActivity();
        MenginePlatformEventQueue.pushEvent(new StartEvent());
        MengineNative.AndroidPlatform_unlockActivity();
    }

    public static void pushRestartEvent() {
        MengineNative.AndroidPlatform_lockActivity();
        MenginePlatformEventQueue.pushEvent(new RestartEvent());
        MengineNative.AndroidPlatform_unlockActivity();
    }

    public static void pushDestroyEvent() {
        MengineNative.AndroidPlatform_lockActivity();
        MenginePlatformEventQueue.pushEvent(new DestroyEvent());
        MengineNative.AndroidPlatform_unlockActivity();
    }

    public static boolean pushFreezeEvent(int _flags, @Nullable Consumer<Boolean> _completion) {
        if (MenginePlatformEventQueue.pushEvent(new FreezeEvent(_flags, _completion)) == false) {
            return false;
        }

        return true;
    }

    public static void pushUnfreezeEvent(int _flags) {
        MenginePlatformEventQueue.pushEvent(new UnfreezeEvent(_flags));
    }

    public static void pushClipboardChangedEvent() {
        MenginePlatformEventQueue.pushEvent(new ClipboardChangedEvent());
    }

    public static void pushWindowFocusChangedEvent(boolean _focus) {
        MenginePlatformEventQueue.pushEvent(new WindowFocusChangedEvent(_focus));
    }

    public static void pushQuitEvent() {
        synchronized (m_syncEvents) {
            m_quitEventQueued = true;
        }

        MenginePlatformEventQueue.pushEvent(new QuitEvent());
    }

    public static void pushLowMemoryEvent() {
        MenginePlatformEventQueue.pushEvent(new LowMemoryEvent());
    }

    public static void pushTrimMemoryEvent(int _level) {
        MenginePlatformEventQueue.pushEvent(new TrimMemoryEvent(_level));
    }

    public static void pushChangeLocaleEvent(String _locale) {
        MenginePlatformEventQueue.pushEvent(new ChangeLocaleEvent(_locale));
    }

    private static boolean meaningfulIntent(@NonNull Intent _intent, @NonNull Map<String, Object> _extras) {
        String action = _intent.getAction();
        String data = _intent.getDataString();
        String type = _intent.getType();

        if (_extras.isEmpty() == false) {
            return true;
        }

        if (data != null) {
            return true;
        }

        if (type != null) {
            return true;
        }

        if (action != null) {
            if (Intent.ACTION_MAIN.equals(action) == false) {
                return true;
            }
        }

        return false;
    }

    public static void pushIntentStartEvent(@NonNull Intent _intent) {
        Bundle bundle = _intent.getExtras();
        Map<String, Object> extras = MengineUtils.bundleToMap(bundle);
        boolean meaningfulIntentStart = MenginePlatformEventQueue.meaningfulIntent(_intent, extras);

        if (meaningfulIntentStart == false) {
            return;
        }

        String action = _intent.getAction();
        String data = _intent.getDataString();
        String type = _intent.getType();

        if (action == null) {
            action = "";
        }

        if (data == null) {
            data = "";
        }

        if (type == null) {
            type = "";
        }

        int flags = _intent.getFlags();

        MenginePlatformEventQueue.pushEvent(new IntentStartEvent(action, data, type, flags, extras));
    }

    public static void pushIntentNewEvent(@NonNull Intent _intent) {
        Bundle bundle = _intent.getExtras();
        Map<String, Object> extras = MengineUtils.bundleToMap(bundle);
        boolean meaningfulIntentNew = MenginePlatformEventQueue.meaningfulIntent(_intent, extras);

        if (meaningfulIntentNew == false) {
            return;
        }

        String action = _intent.getAction();
        String data = _intent.getDataString();
        String type = _intent.getType();

        if (action == null) {
            action = "";
        }

        if (data == null) {
            data = "";
        }

        if (type == null) {
            type = "";
        }

        int flags = _intent.getFlags();

        MenginePlatformEventQueue.pushEvent(new IntentNewEvent(action, data, type, flags, extras));
    }

    public static void pushSurfaceCreatedEvent(Surface _surface) {
        MengineNative.AndroidPlatform_lockActivity();
        MenginePlatformEventQueue.pushEvent(new SurfaceCreateEvent(_surface));
        MengineNative.AndroidPlatform_unlockActivity();
    }

    public static CountDownLatch pushSurfaceDestroyedEvent() {
        CountDownLatch released = new CountDownLatch(1);
        SurfaceDestroyEvent event = new SurfaceDestroyEvent(released);

        MengineNative.AndroidPlatform_lockActivity();
        boolean accepted = MenginePlatformEventQueue.pushEvent(event);
        MengineNative.AndroidPlatform_unlockActivity();

        if (accepted == false) {
            released.countDown();
        }

        return released;
    }

    public static void pushSurfaceChangedEvent(Surface _surface, int _surfaceWidth, int _surfaceHeight, int _deviceWidth, int _deviceHeight, float _rate) {
        MengineNative.AndroidPlatform_lockActivity();
        MenginePlatformEventQueue.pushEvent(new SurfaceChangedEvent(_surface, _surfaceWidth, _surfaceHeight, _deviceWidth, _deviceHeight, _rate));
        MengineNative.AndroidPlatform_unlockActivity();
    }

    public static void pushWindowInsetsEvent(Rect _safeArea, Rect _displayCutout) {
        MenginePlatformEventQueue.pushEvent(new WindowInsetsEvent(_safeArea, _displayCutout));
    }

    private static void releaseSurface(@NonNull SurfaceDestroyEvent _event) {
        CountDownLatch released = _event.released();

        if (released.getCount() == 0) {
            return;
        }

        MengineNative.AndroidPlatform_surfaceDestroyedEvent();
        released.countDown();
    }

    public static boolean processEvents(@NonNull MengineApplication _application) {
        synchronized (m_syncEvents) {
            if (m_closed == true) {
                return true;
            }

            m_eventsAux.addAll(m_events);
            m_events.clear();
        }

        while (m_eventsAux.isEmpty() == false) {
            PlatformEvent event = m_eventsAux.get(0);

            if (BuildConfig.MENGINE_RUNTIME_NATIVE == false
                && (event instanceof FreezeEvent) == false
                && (event instanceof UnfreezeEvent) == false
                && (event instanceof QuitEvent) == false) {
                m_eventsAux.remove(0);

                continue;
            }

            if (_application.isQuitRequested() == true
                && (event instanceof QuitEvent) == false
                && (event instanceof SurfaceDestroyEvent) == false) {
                m_eventsAux.remove(0);

                if (event instanceof FreezeEvent freezeEvent) {
                    Consumer<Boolean> completion = freezeEvent.completion();

                    if (completion != null) {
                        MengineUtils.performOnMainThread(() -> {
                            completion.accept(false);
                        });
                    }
                }

                continue;
            }

            Class<? extends PlatformEvent> eventClass = event.getClass();
            String eventName = eventClass.getSimpleName();

            if (event instanceof SurfaceDestroyEvent surfaceDestroyEvent) {
                // SurfaceHolder waits on the UI thread. Release the window before notifying listeners.
                MenginePlatformEventQueue.releaseSurface(surfaceDestroyEvent);
            } else if (BuildConfig.MENGINE_RUNTIME_NATIVE == true && event instanceof QuitEvent) {
                for (PlatformEvent pendingEvent : m_eventsAux) {
                    if (pendingEvent instanceof SurfaceDestroyEvent surfaceDestroyEvent) {
                        MenginePlatformEventQueue.releaseSurface(surfaceDestroyEvent);
                    }
                }
            }

            _application.setState("event.call", eventName);

            m_eventsAux.remove(0);

            if (event instanceof PauseEvent pauseEvent) {
                float pauseX = pauseEvent.x();
                float pauseY = pauseEvent.y();
                MengineNative.AndroidPlatform_pauseEvent(pauseX, pauseY);
            } else if (event instanceof ResumeEvent resumeEvent) {
                float resumeX = resumeEvent.x();
                float resumeY = resumeEvent.y();
                MengineNative.AndroidPlatform_resumeEvent(resumeX, resumeY);
            } else if (event instanceof StopEvent) {
                MengineNative.AndroidPlatform_stopEvent();
            } else if (event instanceof StartEvent) {
                MengineNative.AndroidPlatform_startEvent();
            } else if (event instanceof RestartEvent) {
                MengineNative.AndroidPlatform_restartEvent();
            } else if (event instanceof DestroyEvent) {
                MengineNative.AndroidPlatform_destroyEvent();
            } else if (event instanceof FreezeEvent freezeEvent) {
                boolean applied = m_quitEventQueued == false;

                if (applied == true && BuildConfig.MENGINE_RUNTIME_NATIVE == true) {
                    int freezeFlags = freezeEvent.flags();

                    MengineNative.AndroidPlatform_freezeEvent(freezeFlags);
                }

                Consumer<Boolean> completion = freezeEvent.completion();

                if (completion != null) {
                    MengineUtils.performOnMainThread(() -> {
                        if (m_closed == true) {
                            completion.accept(false);

                            return;
                        }

                        if (m_quitEventQueued == true) {
                            completion.accept(false);

                            return;
                        }

                        completion.accept(applied);
                    });
                }
            } else if (event instanceof UnfreezeEvent unfreezeEvent) {
                if (m_quitEventQueued == false && BuildConfig.MENGINE_RUNTIME_NATIVE == true) {
                    int freezeFlags = unfreezeEvent.flags();

                    MengineNative.AndroidPlatform_unfreezeEvent(freezeFlags);
                }
            } else if (event instanceof ClipboardChangedEvent) {
                MengineNative.AndroidPlatform_clipboardChangedEvent();
            } else if (event instanceof WindowFocusChangedEvent focusEvent) {
                boolean focusValue = focusEvent.focus();
                MengineNative.AndroidPlatform_windowFocusChangedEvent(focusValue);
            } else if (event instanceof QuitEvent) {
                if (BuildConfig.MENGINE_RUNTIME_NATIVE == true) {
                    MengineNative.AndroidPlatform_quitEvent();
                }

                return true;
            } else if (event instanceof LowMemoryEvent) {
                MengineNative.AndroidPlatform_lowMemory();
            } else if (event instanceof TrimMemoryEvent trimEvent) {
                int trimMemoryLevel = trimEvent.level();
                MengineNative.AndroidPlatform_trimMemory(trimMemoryLevel);
            } else if (event instanceof ChangeLocaleEvent localeEvent) {
                String localeValue = localeEvent.locale();
                MengineNative.AndroidPlatform_changeLocale(localeValue);
            } else if (event instanceof IntentStartEvent intentStartEvent) {
                String intentAction = intentStartEvent.action();
                String intentData = intentStartEvent.data();
                String intentType = intentStartEvent.type();
                int intentFlags = intentStartEvent.flags();
                Map<String, Object> intentExtras = intentStartEvent.extras();
                MengineNative.AndroidPlatform_intentStart(
                    intentAction,
                    intentData,
                    intentType,
                    intentFlags,
                    intentExtras
                );
            } else if (event instanceof IntentNewEvent intentNewEvent) {
                String intentAction = intentNewEvent.action();
                String intentData = intentNewEvent.data();
                String intentType = intentNewEvent.type();
                int intentFlags = intentNewEvent.flags();
                Map<String, Object> intentExtras = intentNewEvent.extras();
                MengineNative.AndroidPlatform_intentNew(
                    intentAction,
                    intentData,
                    intentType,
                    intentFlags,
                    intentExtras
                );
            } else if (event instanceof SurfaceCreateEvent surfaceCreateEvent) {
                Surface surfaceCreated = surfaceCreateEvent.surface();

                if (surfaceCreated.isValid() == false) {
                    continue;
                }

                MengineNative.AndroidPlatform_surfaceCreatedEvent(surfaceCreated);
            } else if (event instanceof SurfaceDestroyEvent) {
                continue;
            } else if (event instanceof SurfaceChangedEvent surfaceChangedEvent) {
                Surface surfaceChanged = surfaceChangedEvent.surface();

                if (surfaceChanged.isValid() == false) {
                    continue;
                }

                int surfaceWidth = surfaceChangedEvent.surfaceWidth();
                int surfaceHeight = surfaceChangedEvent.surfaceHeight();
                int deviceWidth = surfaceChangedEvent.deviceWidth();
                int deviceHeight = surfaceChangedEvent.deviceHeight();
                float rate = surfaceChangedEvent.rate();
                MengineNative.AndroidPlatform_surfaceChangedEvent(
                    surfaceChanged,
                    surfaceWidth,
                    surfaceHeight,
                    deviceWidth,
                    deviceHeight,
                    rate
                );
            } else if (event instanceof WindowInsetsEvent windowInsetsEvent) {
                Rect safeArea = windowInsetsEvent.safeArea();
                Rect displayCutout = windowInsetsEvent.displayCutout();
                MengineNative.AndroidPlatform_windowInsetsEvent(safeArea, displayCutout);
            } else {
                MengineLog.logError(TAG, "unknown platform event type: %s", event);
            }
        }

        return false;
    }
}
