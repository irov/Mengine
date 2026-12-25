package org.Mengine.Base;

import android.graphics.Rect;
import android.view.Surface;

import java.io.Writer;
import java.nio.ByteBuffer;
import java.util.Map;

public class MengineNative {
    public static final MengineTag TAG = MengineTag.of("MNGNative");

    public static native boolean AndroidMain_main(Object _application);
    public static native Object AndroidMain_bootstrap(String _nativeLibraryDir, String[] _args);
    public static native void AndroidMain_destroy(Object _application);

    public static native void AndroidMain_crash(String _reason);

    public static native boolean AndroidEnvironmentService_isDevelopmentMode();
    public static native String AndroidEnvironmentService_getCompanyName();
    public static native String AndroidEnvironmentService_getProjectName();
    public static native String AndroidEnvironmentService_getExtraPreferencesFolderName();
    public static native boolean AndroidEnvironmentService_hasCurrentAccount();
    public static native void AndroidEnvironmentService_deleteCurrentAccount();
    public static native String AndroidEnvironmentService_getCurrentAccountFolderName();
    public static native boolean AndroidEnvironmentService_writeCurrentLogToFile(Writer _writer);
    public static native boolean AndroidEnvironmentService_writeOldLogToFile(Writer _writer);
    public static native int AndroidEnvironmentService_getProjectVersion();

    public static native void AndroidKernelService_addPlugin(String _plugin, Object _module);
    public static native void AndroidKernelService_removePlugin(String _plugin);
    public static native void AndroidKernelService_call(String _plugin, String _method, Object []_args);
    public static native void AndroidKernelService_activateSemaphore(String _semaphore, Object _value);

    public static native void AndroidPlatform_surfaceCreatedEvent(Surface _surface);
    public static native void AndroidPlatform_surfaceDestroyedEvent();
    public static native void AndroidPlatform_surfaceChangedEvent(Surface _surface, int _surfaceWidth, int _surfaceHeight, int _deviceWidth, int _deviceHeight, float _rate);
    public static native void AndroidPlatform_keyEvent(long _eventTime, boolean _isDown, int _keyCode, int _repeatCount);
    public static native void AndroidPlatform_controllerConnectEvent(long _eventTime, int _deviceId, boolean _connected);
    public static native void AndroidPlatform_controllerButtonEvent(long _eventTime, int _deviceId, int _keyCode, float _value, boolean _isDown);
    public static native void AndroidPlatform_controllerAxisEvent(long _eventTime, int _deviceId, int _axis, float _value);
    public static native void AndroidPlatform_windowInsetsEvent(Rect _safeArea, Rect _displayCutout);
    public static native void AndroidPlatform_textEvent(long _eventTime, int _unicode);
    public static native void AndroidPlatform_touchEvent(long _eventTime, int _action, int _pointerId, float _x, float _y, float _pressure, boolean _isTouch);
    public static native void AndroidPlatform_touchMoveEndEvent(long _eventTime);
    public static native void AndroidPlatform_accelerationEvent(long _eventTime, float _x, float _y, float _z);
    public static native void AndroidPlatform_pauseEvent(float _x, float _y);
    public static native void AndroidPlatform_resumeEvent(float _x, float _y);
    public static native float AndroidPlatform_getLastFingerX();
    public static native float AndroidPlatform_getLastFingerY();
    public static native float AndroidPlatform_getLastFingerPressure();
    public static native void AndroidPlatform_stopEvent();
    public static native void AndroidPlatform_startEvent();
    public static native void AndroidPlatform_restartEvent();
    public static native void AndroidPlatform_destroyEvent();
    public static native void AndroidPlatform_freezeEvent(int _flags);
    public static native void AndroidPlatform_unfreezeEvent(int _flags);
    public static native void AndroidPlatform_clipboardChangedEvent();
    public static native void AndroidPlatform_windowFocusChangedEvent(boolean _focus);
    public static native void AndroidPlatform_deleteAccountAccepted();
    public static native void AndroidPlatform_deleteAccountCanceled();
    public static native void AndroidPlatform_invokeNativeRunnable(ByteBuffer _nativeRunnable);
    public static native void AndroidPlatform_releaseNativeRunnable(ByteBuffer _nativeRunnable);
    public static native void AndroidPlatform_quitEvent();
    public static native void AndroidPlatform_lowMemory();
    public static native void AndroidPlatform_trimMemory(int _level);
    public static native void AndroidPlatform_changeLocale(String _locale);
    public static native void AndroidPlatform_intentStart(String _action, String _data, String _type, int _flags, Map<String, Object> _extras);
    public static native void AndroidPlatform_intentNew(String _action, String _data, String _type, int _flags, Map<String, Object> _extras);

    public static native void AndroidPlatform_lockActivity();
    public static native void AndroidPlatform_unlockActivity();

    public static native void AndroidEnv_setMengineAndroidClassLoaderJNI(ClassLoader _cl);
    public static native void AndroidEnv_removeMengineAndroidClassLoaderJNI();
    public static native boolean AndroidEnv_isMasterRelease();
    public static native String AndroidEnv_getEngineGITSHA1();
    public static native String AndroidEnv_getEngineVersion();
    public static native String AndroidEnv_getBuildDate();
    public static native String AndroidEnv_getBuildUsername();

    public static native long AndroidStatistic_getRenderFrameCount();
    public static native long AndroidStatistic_getAllocatorSize();
    public static native long AndroidStatistic_getRenderTextureAllocSize();
}
