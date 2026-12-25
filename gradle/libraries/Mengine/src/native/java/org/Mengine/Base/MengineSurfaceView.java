package org.Mengine.Base;

import android.content.Context;
import android.graphics.Insets;
import android.graphics.Rect;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.input.InputManager;
import android.os.Build;
import android.util.SparseBooleanArray;
import android.util.SparseIntArray;
import android.view.Display;
import android.view.DisplayCutout;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowInsets;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class MengineSurfaceView extends SurfaceView implements SurfaceHolder.Callback, View.OnKeyListener, View.OnTouchListener, SensorEventListener, InputManager.InputDeviceListener {
    public static final MengineTag TAG = MengineTag.of("MNGSurfaceView");

    private static final long SURFACE_RELEASE_TIMEOUT_MS = 500;

    private SensorManager m_sensorManager;
    private InputManager m_inputManager;
    private Sensor m_accelerometer;
    private Sensor m_linearAccelerometer;

    private Display m_display;

    private float m_surfaceWidthF;
    private float m_surfaceHeightF;

    private boolean m_paused;
    private final SparseBooleanArray m_controllerDevices = new SparseBooleanArray();
    private final SparseIntArray m_controllerHatStates = new SparseIntArray();

    public MengineSurfaceView(Context _context) {
        super(_context);

        this.getHolder().addCallback(this);

        m_display = MengineUtils.getDefaultDisplay(_context);
        m_inputManager = (InputManager)_context.getSystemService(Context.INPUT_SERVICE);

        if (BuildConfig.ANDROID_APP_REQUIRED_HARDWARE_SENSOR_ACCELEROMETER == true) {
            m_sensorManager = _context.getSystemService(SensorManager.class);

            if (m_sensorManager != null) {
                m_accelerometer = m_sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
                m_linearAccelerometer = m_sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION);
            }
        }

        m_surfaceWidthF = 1.f;
        m_surfaceHeightF = 1.f;
        m_paused = true;

        this.setOnApplyWindowInsetsListener(this::onApplyWindowInsets);
    }

    private WindowInsets onApplyWindowInsets(View _view, WindowInsets _windowInsets) {
        Rect cutout = this.getDisplayCutoutRect(_windowInsets);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            this.dispatchWindowInsetsR(_view, _windowInsets, cutout);
        } else {
            this.dispatchWindowInsetsLegacy(_view, _windowInsets, cutout);
        }

        return _windowInsets;
    }

    private Rect getDisplayCutoutRect(WindowInsets _windowInsets) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return null;
        }

        DisplayCutout displayCutout = _windowInsets.getDisplayCutout();

        if (displayCutout == null) {
            return null;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Rect cutout = displayCutout.getBoundingRectTop();

            if (cutout.isEmpty() == true) {
                return null;
            }

            return cutout;
        }

        int top = displayCutout.getSafeInsetTop();
        List<Rect> cutouts = displayCutout.getBoundingRects();

        for (Rect cutout : cutouts) {
            if (cutout.bottom > top) {
                continue;
            }

            return cutout;
        }

        return null;
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private void dispatchWindowInsetsR(View _view, WindowInsets _windowInsets, Rect _cutout) {
        int systemBars = WindowInsets.Type.systemBars();
        int displayCutout = WindowInsets.Type.displayCutout();
        int types = systemBars | displayCutout;
        Insets insets = _windowInsets.getInsets(types);
        this.dispatchWindowInsets(_view, insets.left, insets.top, insets.right, insets.bottom, _cutout);
    }

    @SuppressWarnings("deprecation")
    private void dispatchWindowInsetsLegacy(View _view, WindowInsets _windowInsets, Rect _cutout) {
        int left = _windowInsets.getSystemWindowInsetLeft();
        int top = _windowInsets.getSystemWindowInsetTop();
        int right = _windowInsets.getSystemWindowInsetRight();
        int bottom = _windowInsets.getSystemWindowInsetBottom();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && _windowInsets.getDisplayCutout() != null) {
            DisplayCutout displayCutout = _windowInsets.getDisplayCutout();
            int cutoutLeft = displayCutout.getSafeInsetLeft();
            int cutoutTop = displayCutout.getSafeInsetTop();
            int cutoutRight = displayCutout.getSafeInsetRight();
            int cutoutBottom = displayCutout.getSafeInsetBottom();

            left = Math.max(left, cutoutLeft);
            top = Math.max(top, cutoutTop);
            right = Math.max(right, cutoutRight);
            bottom = Math.max(bottom, cutoutBottom);
        }

        this.dispatchWindowInsets(_view, left, top, right, bottom, _cutout);
    }

    private void dispatchWindowInsets(View _view, int _left, int _top, int _right, int _bottom, Rect _cutout) {
        int width = _view.getWidth();
        int height = _view.getHeight();

        if (width == 0 || height == 0) {
            return;
        }

        int safeRight = Math.max(_left, width - _right);
        int safeBottom = Math.max(_top, height - _bottom);
        Rect safeArea = new Rect(_left, _top, safeRight, safeBottom);

        MenginePlatformEventQueue.pushWindowInsetsEvent(safeArea, _cutout);
    }

    public void handleStart() {
        if (m_paused == false) {
            return;
        }

        MengineLog.logInfo(TAG, "handleStart");

        this.handleResume();
    }

    public void handleStop() {
        if (m_paused == true) {
            return;
        }

        MengineLog.logInfo(TAG, "handleStop");

        this.handlePause();
    }

    public void handleResume() {
        if (m_paused == false) {
            return;
        }

        MengineLog.logInfo(TAG, "handleResume");

        m_paused = false;

        this.setVisibility(View.VISIBLE);
        this.setFocusable(true);
        this.setFocusableInTouchMode(true);
        this.requestFocus();
        this.setOnKeyListener(this);
        this.setOnTouchListener(this);

        if (m_sensorManager != null) {
            if (m_accelerometer != null) {
                m_sensorManager.registerListener(this, m_accelerometer, SensorManager.SENSOR_DELAY_GAME);
            }

            if (m_linearAccelerometer != null) {
                m_sensorManager.registerListener(this, m_linearAccelerometer, SensorManager.SENSOR_DELAY_GAME);
            }
        }

        if (m_inputManager != null) {
            m_inputManager.registerInputDeviceListener(this, null);

            int[] deviceIds = m_inputManager.getInputDeviceIds();

            for (int deviceId : deviceIds) {
                this.updateControllerDevice(deviceId);
            }
        }

        this.requestApplyInsets();
    }

    public void handlePause() {
        if (m_paused == true) {
            return;
        }

        MengineLog.logDebug(TAG, "handlePause");

        m_paused = true;

        this.setVisibility(View.INVISIBLE);
        this.setFocusable(false);
        this.setFocusableInTouchMode(false);
        this.setOnKeyListener(null);
        this.setOnTouchListener(null);

        if (m_sensorManager != null) {
            if (m_accelerometer != null) {
                m_sensorManager.unregisterListener(this, m_accelerometer);
            }

            if (m_linearAccelerometer != null) {
                m_sensorManager.unregisterListener(this, m_linearAccelerometer);
            }
        }

        if (m_inputManager != null) {
            m_inputManager.unregisterInputDeviceListener(this);
        }

        for (int index = 0; index != m_controllerDevices.size(); ++index) {
            int deviceId = m_controllerDevices.keyAt(index);
            long eventTime = MengineUtils.getUptimeTimestamp();

            MengineNative.AndroidPlatform_controllerConnectEvent(eventTime, deviceId + 1, false);
        }

        m_controllerDevices.clear();
        m_controllerHatStates.clear();
    }

    public void handleDestroy() {
        MengineLog.logInfo(TAG, "handleDestroy");

        this.handleStop();

        this.getHolder().removeCallback(this);

        m_display = null;
        m_inputManager = null;
        m_sensorManager = null;
        m_accelerometer = null;
        m_linearAccelerometer = null;
    }

    Surface getSurface() {
        SurfaceHolder holder = this.getHolder();
        Surface surface = holder.getSurface();

        return surface;
    }

    @Override
    public void surfaceCreated(SurfaceHolder _holder) {
        MengineLog.logInfo(TAG, "surfaceCreated");

        Surface surface = _holder.getSurface();

        if (surface == null) {
            MengineLog.logError(TAG, "surfaceCreated invalid surface");

            return;
        }

        MenginePlatformEventQueue.pushSurfaceCreatedEvent(surface);
    }

    @Override
    public void surfaceDestroyed(@NonNull SurfaceHolder _holder) {
        MengineLog.logInfo(TAG, "surfaceDestroyed");

        CountDownLatch released = MenginePlatformEventQueue.pushSurfaceDestroyedEvent();

        this.waitSurfaceReleased(released);
    }

    private void waitSurfaceReleased(@NonNull CountDownLatch _released) {
        MengineApplication application = MengineApplication.INSTANCE;

        if (application == null) {
            return;
        }

        if (application.isQuitRequested() == true) {
            return;
        }

        try {
            if (_released.await(SURFACE_RELEASE_TIMEOUT_MS, TimeUnit.MILLISECONDS) == false) {
                MengineLog.logWarning(TAG, "surfaceDestroyed render thread did not release surface in %d ms"
                    , SURFACE_RELEASE_TIMEOUT_MS
                );
            }
        } catch (final InterruptedException e) {
            Thread thread = Thread.currentThread();
            thread.interrupt();
        }
    }

    @Override
    public void surfaceChanged(@NonNull SurfaceHolder _holder, int _format, int _width, int _height) {
        MengineLog.logInfo(TAG, "surfaceChanged format: %d width: %d height: %d"
            , _format
            , _width
            , _height
        );

        m_surfaceWidthF = _width > 0 ? (float)_width : 1.f;
        m_surfaceHeightF = _height > 0 ? (float)_height : 1.f;

        int deviceWidth = _width;
        int deviceHeight = _height;

        try {
            Context context = this.getContext();

            Rect windowRect = MengineUtils.getDeviceWindowRect(context, m_display);

            deviceWidth = windowRect.width();
            deviceHeight = windowRect.height();
        } catch (final Exception e) {
            MengineLog.logMessage(TAG, "surfaceChanged invalid get device window rect");
        }

        float refreshRate = m_display.getRefreshRate();

        Surface surface = _holder.getSurface();

        MenginePlatformEventQueue.pushSurfaceChangedEvent(surface, _width, _height, deviceWidth, deviceHeight, refreshRate);

        MengineMain.runLatch();
    }

    public static boolean isKeyEventHasText(KeyEvent _event) {
        if (_event.isCtrlPressed() == true) {
            return false;
        }

        if (_event.isPrintingKey() == true) {
            return true;
        }

        if (_event.getKeyCode() == KeyEvent.KEYCODE_SPACE) {
            return true;
        }

        return false;
    }

    @Override
    public boolean onKey(View _v, int _keyCode, KeyEvent _event) {
        if (_event.isSystem() == true) {
            return false;
        }

        int action = _event.getAction();
        int repeatCount = _event.getRepeatCount();
        long eventTime = _event.getEventTime();

        int source = _event.getSource();

        if (MengineSurfaceView.isControllerSource(source) == true) {
            boolean isDown = action == KeyEvent.ACTION_DOWN;

            if (action == KeyEvent.ACTION_DOWN || action == KeyEvent.ACTION_UP) {
                int deviceId = _event.getDeviceId() + 1;
                float value = isDown == true ? 1.f : 0.f;

                MengineNative.AndroidPlatform_controllerButtonEvent(eventTime, deviceId, _keyCode, value, isDown);

                return true;
            }
        }

        if (action == KeyEvent.ACTION_DOWN) {
            MengineNative.AndroidPlatform_keyEvent(eventTime, true, _keyCode, repeatCount);

            if (MengineSurfaceView.isKeyEventHasText(_event) == true) {
                int unicode = _event.getUnicodeChar();

                MengineNative.AndroidPlatform_textEvent(eventTime, unicode);
            }

            return true;
        } else if (action == KeyEvent.ACTION_UP) {
            MengineNative.AndroidPlatform_keyEvent(eventTime, false, _keyCode, repeatCount);

            return true;
        }

        return false;
    }

    private static boolean isControllerSource(int _source) {
        if ((_source & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD) {
            return true;
        }

        if ((_source & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK) {
            return true;
        }

        return false;
    }

    private static boolean isControllerDevice(InputDevice _device) {
        if (_device == null) {
            return false;
        }

        int source = _device.getSources();
        if (MengineSurfaceView.isControllerSource(source) == false) {
            return false;
        }

        return true;
    }

    private void updateControllerDevice(int _deviceId) {
        InputDevice device = InputDevice.getDevice(_deviceId);
        boolean controller = MengineSurfaceView.isControllerDevice(device);
        boolean registered = m_controllerDevices.get(_deviceId, false);

        if (controller == registered) {
            return;
        }

        if (controller == true) {
            m_controllerDevices.put(_deviceId, true);
        } else {
            m_controllerDevices.delete(_deviceId);
        }

        long eventTime = MengineUtils.getUptimeTimestamp();

        MengineNative.AndroidPlatform_controllerConnectEvent(eventTime, _deviceId + 1, controller);
    }

    @Override
    public void onInputDeviceAdded(int _deviceId) {
        this.updateControllerDevice(_deviceId);
    }

    @Override
    public void onInputDeviceRemoved(int _deviceId) {
        if (m_controllerDevices.get(_deviceId, false) == false) {
            return;
        }

        m_controllerDevices.delete(_deviceId);
        m_controllerHatStates.delete(_deviceId);
        long eventTime = MengineUtils.getUptimeTimestamp();

        MengineNative.AndroidPlatform_controllerConnectEvent(eventTime, _deviceId + 1, false);
    }

    @Override
    public void onInputDeviceChanged(int _deviceId) {
        this.updateControllerDevice(_deviceId);
    }

    @Override
    public boolean onGenericMotionEvent(MotionEvent _event) {
        if (_event.getAction() != MotionEvent.ACTION_MOVE) {
            if (super.onGenericMotionEvent(_event) == false) {
                return false;
            }

            return true;
        }

        int source = _event.getSource();

        if (MengineSurfaceView.isControllerSource(source) == false) {
            if (super.onGenericMotionEvent(_event) == false) {
                return false;
            }

            return true;
        }

        int rawDeviceId = _event.getDeviceId();
        int deviceId = rawDeviceId + 1;
        long eventTime = _event.getEventTime();
        InputDevice inputDevice = _event.getDevice();
        int rightXAxis = inputDevice != null && inputDevice.getMotionRange(MotionEvent.AXIS_Z, source) != null
            ? MotionEvent.AXIS_Z
            : MotionEvent.AXIS_RX;
        int rightYAxis = inputDevice != null && inputDevice.getMotionRange(MotionEvent.AXIS_RZ, source) != null
            ? MotionEvent.AXIS_RZ
            : MotionEvent.AXIS_RY;
        int leftTriggerAxis = inputDevice != null && inputDevice.getMotionRange(MotionEvent.AXIS_LTRIGGER, source) != null
            ? MotionEvent.AXIS_LTRIGGER
            : MotionEvent.AXIS_BRAKE;
        int rightTriggerAxis = inputDevice != null && inputDevice.getMotionRange(MotionEvent.AXIS_RTRIGGER, source) != null
            ? MotionEvent.AXIS_RTRIGGER
            : MotionEvent.AXIS_GAS;

        int[] axes = {MotionEvent.AXIS_X, MotionEvent.AXIS_Y, rightXAxis, rightYAxis, leftTriggerAxis, rightTriggerAxis};

        for (int axis : axes) {
            float value = _event.getAxisValue(axis);

            MengineNative.AndroidPlatform_controllerAxisEvent(eventTime, deviceId, axis, value);
        }

        float hatX = _event.getAxisValue(MotionEvent.AXIS_HAT_X);
        float hatY = _event.getAxisValue(MotionEvent.AXIS_HAT_Y);

        this.dispatchControllerHat(eventTime, rawDeviceId, hatX, hatY);

        return true;
    }

    private void dispatchControllerHat(long _eventTime, int _rawDeviceId, float _x, float _y) {
        final int LEFT = 1;
        final int RIGHT = 2;
        final int UP = 4;
        final int DOWN = 8;
        int state = (_x < -0.5f ? LEFT : _x > 0.5f ? RIGHT : 0) | (_y < -0.5f ? UP : _y > 0.5f ? DOWN : 0);
        int previous = m_controllerHatStates.get(_rawDeviceId, 0);

        if (state == previous) {
            return;
        }

        int[] masks = {LEFT, RIGHT, UP, DOWN};
        int[] keyCodes = {KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN};

        for (int index = 0; index != masks.length; ++index) {
            boolean wasDown = (previous & masks[index]) != 0;
            boolean isDown = (state & masks[index]) != 0;

            if (wasDown != isDown) {
                MengineNative.AndroidPlatform_controllerButtonEvent(_eventTime, _rawDeviceId + 1, keyCodes[index], isDown ? 1.f : 0.f, isDown);
            }
        }

        m_controllerHatStates.put(_rawDeviceId, state);
    }

    protected void nativeTouchEvent(MotionEvent _event, int _index, int _action) {
        long eventTime = _event.getEventTime();

        this.nativeTouchEvent(eventTime, _event, _index, _action);
    }

    protected void nativeTouchEvent(long _eventTime, MotionEvent _event, int _index, int _action) {
        int pointerId = _event.getPointerId(_index);
        float x = _event.getX(_index);
        float y = _event.getY(_index);
        float p = _event.getPressure(_index);

        int toolType = _event.getToolType(_index);
        boolean isTouch = MengineSurfaceView.isTouchToolType(toolType);

        this.nativeTouchEvent(_eventTime, pointerId, x, y, p, _action, isTouch);
    }

    protected void nativeTouchEvent(long _eventTime, int _pointerId, float _x, float _y, float _p, int _action, boolean _isTouch) {
        float xn = _x / m_surfaceWidthF;
        float yn = _y / m_surfaceHeightF;
        float pn = Math.min(_p, 1.f);

        MengineNative.AndroidPlatform_touchEvent(_eventTime, _action, _pointerId, xn, yn, pn, _isTouch);
    }

    private static boolean isTouchToolType(int _toolType) {
        return _toolType == MotionEvent.TOOL_TYPE_FINGER
            || _toolType == MotionEvent.TOOL_TYPE_STYLUS
            || _toolType == MotionEvent.TOOL_TYPE_ERASER;
    }

    protected void nativeTouchMove(MotionEvent _event, int _pointerCount, int _historyIndex) {
        boolean historical = _historyIndex >= 0;
        long eventTime = historical == true ? _event.getHistoricalEventTime(_historyIndex) : _event.getEventTime();
        boolean touchMoved = false;

        for (int pointerIndex = 0; pointerIndex != _pointerCount; ++pointerIndex) {
            float x;
            float y;
            float pressure;

            if (historical == true) {
                x = _event.getHistoricalX(pointerIndex, _historyIndex);
                y = _event.getHistoricalY(pointerIndex, _historyIndex);
                pressure = _event.getHistoricalPressure(pointerIndex, _historyIndex);
            } else {
                x = _event.getX(pointerIndex);
                y = _event.getY(pointerIndex);
                pressure = _event.getPressure(pointerIndex);
            }

            int pointerId = _event.getPointerId(pointerIndex);
            int toolType = _event.getToolType(pointerIndex);
            boolean isTouch = MengineSurfaceView.isTouchToolType(toolType);

            this.nativeTouchEvent(eventTime, pointerId, x, y, pressure, MotionEvent.ACTION_MOVE, isTouch);

            touchMoved |= isTouch;
        }

        if (touchMoved == true) {
            MengineNative.AndroidPlatform_touchMoveEndEvent(eventTime);
        }
    }

    @Override
    public boolean onTouch(View _v, MotionEvent _event) {
        int action = _event.getActionMasked();

        switch (action) {
            case MotionEvent.ACTION_MOVE: {
                int pointerCount = _event.getPointerCount();
                int historySize = _event.getHistorySize();

                for (int historyIndex = 0; historyIndex != historySize; ++historyIndex) {
                    this.nativeTouchMove(_event, pointerCount, historyIndex);
                }

                this.nativeTouchMove(_event, pointerCount, -1);
                break;
            }
            case MotionEvent.ACTION_UP: {
                int idx = _event.getActionIndex();
                this.nativeTouchEvent(_event, idx, action);
                _v.performClick();
                break;
            }
            case MotionEvent.ACTION_DOWN: {
                int idx = _event.getActionIndex();
                this.nativeTouchEvent(_event, idx, action);
                break;
            }
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_POINTER_DOWN: {
                int index = _event.getActionIndex();

                int pointerAction = action;
                if (action == MotionEvent.ACTION_POINTER_UP) {
                    int flags = _event.getFlags();

                    if ((flags & MotionEvent.FLAG_CANCELED) != 0) {
                        pointerAction = MotionEvent.ACTION_CANCEL;
                    }
                }

                this.nativeTouchEvent(_event, index, pointerAction);
                break;
            }
            case MotionEvent.ACTION_CANCEL: {
                long eventTime = _event.getEventTime();

                MengineNative.AndroidPlatform_touchEvent(eventTime, action, -1, 0.f, 0.f, 0.f, false);
                break;
            }
        }

        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();

        return true;
    }

    @Override
    public void onSensorChanged(SensorEvent _event) {
        int type = _event.sensor.getType();

        switch (type) {
            case Sensor.TYPE_ACCELEROMETER: {
                long eventTime = _event.timestamp;

                float x = _event.values[0];
                float y = _event.values[1];
                float z = _event.values[2];

                float xn = x / SensorManager.GRAVITY_EARTH;
                float yn = y / SensorManager.GRAVITY_EARTH;
                float zn = z / SensorManager.GRAVITY_EARTH;

                MengineNative.AndroidPlatform_accelerationEvent(eventTime, xn, yn, zn);
                break;
            }
            case Sensor.TYPE_LINEAR_ACCELERATION: {
                break;
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor _sensor, int _accuracy) {
        MengineLog.logMessage(TAG, "onAccuracyChanged sensor: %s accuracy: %d"
            , _sensor.getName()
            , _accuracy
        );

        //ToDo
    }
}
