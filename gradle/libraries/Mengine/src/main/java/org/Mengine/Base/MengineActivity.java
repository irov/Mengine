package org.Mengine.Base;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build;
import android.os.Bundle;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.RelativeLayout;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.ActivityResultRegistry;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContract;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.List;
import java.util.Objects;

public class MengineActivity extends AppCompatActivity {
    public static final MengineTag TAG = MengineTag.of("MNGActivity");

    private static final int DELETE_ACCOUNT_RESULT_ACCEPTED = 0;
    private static final int DELETE_ACCOUNT_RESULT_OFFLINE = 1;
    private static final int DELETE_ACCOUNT_RESULT_AMBIGUOUS = 2;
    private static final int DELETE_ACCOUNT_RESULT_SERVER_ERROR = 3;
    private static final int DELETE_ACCOUNT_RESULT_PENDING = 4;
    private static final int DELETE_ACCOUNT_RESULT_COMPLETED = 5;
    private static final long ACCOUNT_DELETION_PROCESS_EXIT_DELAY_MS = 100L;

    public enum ELifecycleState {
        ACTIVITY_INITIALIZE,
        ACTIVITY_CREATE,
        ACTIVITY_POST_CREATE,
        ACTIVITY_START,
        ACTIVITY_RESUME,
        ACTIVITY_PAUSE,
        ACTIVITY_STOP,
        ACTIVITY_DESTROY,
        ACTIVITY_RESTART,
    }

    private static class PermissionRequestCallbacks {
        final List<Runnable> successCallbacks = new ArrayList<>();
        final List<Runnable> failureCallbacks = new ArrayList<>();
    }

    public static MengineActivity INSTANCE = null;

    private volatile ELifecycleState m_lifecycleState = ELifecycleState.ACTIVITY_INITIALIZE;

    private final List<MengineListenerActivity> m_activityListeners = new ArrayList<>();
    private final Map<String, PermissionRequestCallbacks> m_permissionRequestCallbacks = new HashMap<>();

    private Locale m_currentLocale;

    private MengineCommandHandler m_commandHandler;

    private RelativeLayout m_contentView;
    private final MengineActivityContent m_activityContent;

    private MengineClipboard m_clipboard;

    private volatile boolean m_deleteAccountFlowActive = false;
    private AlertDialog m_deleteAccountProgressDialog;
    private boolean m_engineActivityInitialized = false;
    private boolean m_quitApplicationAfterDestroy = false;

    public MengineActivity() {
        super();

        String contentClass = BuildConfig.MENGINE_ACTIVITY_CONTENT;
        ClassLoader cl = MengineActivity.class.getClassLoader();
        Objects.requireNonNull(cl);
        MengineActivityContent content = (MengineActivityContent)MengineUtils.newInstance(this, cl, TAG, contentClass, true);

        if (content == null) {
            throw new IllegalStateException("Cannot create Activity content: " + contentClass);
        }

        m_activityContent = content;
    }

    public boolean isDevelopmentMode() {
        if (m_activityContent.isDevelopmentMode() == false) {
            return false;
        }

        return true;
    }

    public String getCompanyName() {
        String companyName = m_activityContent.getCompanyName();

        return companyName;
    }

    public String getProjectName() {
        String projectName = m_activityContent.getProjectName();

        return projectName;
    }

    public int getProjectVersion() {
        int projectVersion = m_activityContent.getProjectVersion();

        return projectVersion;
    }

    protected List<MengineListenerActivity> getActivityListeners() {
        return m_activityListeners;
    }

    @SuppressWarnings("unchecked")
    public <T> T getService(Class<T> _cls) {
        MengineApplication application = MengineApplication.INSTANCE;

        T plugin = application.getService(_cls);

        return plugin;
    }

    public ViewGroup getContentViewGroup() {
        ViewGroup viewGroup = m_contentView;

        return viewGroup;
    }

    public Surface getSurface() {
        Surface surface = m_activityContent.getSurface();

        return surface;
    }

    @Override
    public void onContentChanged() {
        super.onContentChanged();

        if (m_activityContent == null) {
            return;
        }

        m_activityContent.onContentChanged();
    }

    protected void finishWithAlertDialog(String _format, Object ... _args) {
        m_activityContent.finishWithAlertDialog(_format, _args);
    }

    public void checkPermission(String _permission) {
        this.checkPermission(_permission, null, null);
    }

    public void checkPermission(String _permission, Runnable _onSuccess, Runnable _onFailure) {
        this.checkPermissionRationale(_permission, _onSuccess, _onFailure, null, null);
    }

    public void checkPermissionPostNotifications(Runnable _onSuccess, Runnable _onFailure) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            this.checkPermission(Manifest.permission.POST_NOTIFICATIONS, _onSuccess, _onFailure);
        } else {
            if (_onSuccess != null) {
                _onSuccess.run();
            }
        }
    }

    public void checkPermissionPostNotifications() {
        this.checkPermissionPostNotifications(null, null);
    }

    public void checkPermissionRationale(String _permission, Runnable _onSuccess, Runnable _onFailure, String _title, String _format, Object ... _args) {
        if (ContextCompat.checkSelfPermission(this, _permission) == PackageManager.PERMISSION_GRANTED) {
            MengineLog.logDebug(TAG, "checkPermission: %s already granted"
                , _permission
            );

            if (_onSuccess != null) {
                _onSuccess.run();
            }

            return;
        }

        PermissionRequestCallbacks pendingCallbacks = m_permissionRequestCallbacks.get(_permission);

        if (pendingCallbacks != null) {
            if (_onSuccess != null) {
                pendingCallbacks.successCallbacks.add(_onSuccess);
            }

            if (_onFailure != null) {
                pendingCallbacks.failureCallbacks.add(_onFailure);
            }

            MengineLog.logDebug(TAG, "checkPermission: %s join pending request"
                , _permission
            );

            return;
        }

        PermissionRequestCallbacks callbacks = new PermissionRequestCallbacks();

        if (_onSuccess != null) {
            callbacks.successCallbacks.add(_onSuccess);
        }

        if (_onFailure != null) {
            callbacks.failureCallbacks.add(_onFailure);
        }

        m_permissionRequestCallbacks.put(_permission, callbacks);

        ActivityResultRegistry registry = this.getActivityResultRegistry();

        final String name = _permission + MengineUtils.getRandomUUIDString();

        @SuppressWarnings("unchecked")
        final ActivityResultLauncher<String>[] launcher = new ActivityResultLauncher[1];

        launcher[0] = registry.register(name
            , new ActivityResultContracts.RequestPermission()
            , _isGranted -> {
                if (_isGranted == true) {
                    MengineLog.logInfo(TAG, "checkPermission: %s granted"
                        , _permission
                    );

                    launcher[0].unregister();

                    this.completePermissionRequest(_permission, true);
                } else {
                    MengineLog.logInfo(TAG, "checkPermission: %s denied"
                        , _permission
                    );

                    launcher[0].unregister();

                    this.completePermissionRequest(_permission, false);
                }
            });

        if (_title != null && _format != null && this.shouldShowRequestPermissionRationale(_permission) == true) {
            MengineLog.logInfo(TAG, "checkPermission: %s show rationale"
                , _permission
            );

            MengineUI.showAllowPermissionAlertDialog(this
                , () -> {
                    MengineLog.logInfo(TAG, "checkPermission: %s show rationale [granted]"
                        , _permission
                    );

                    launcher[0].launch(_permission);
                }
                , () -> {
                    MengineLog.logInfo(TAG, "checkPermission: %s show rationale [denied]"
                        , _permission
                    );

                    launcher[0].unregister();

                    this.completePermissionRequest(_permission, false);
                }
                , _title
                , _format
                , _args
            );
        } else {
            MengineLog.logInfo(TAG, "checkPermission: %s request"
                , _permission
            );

            launcher[0].launch(_permission);
        }
    }

    private void completePermissionRequest(String _permission, boolean _granted) {
        PermissionRequestCallbacks callbacks = m_permissionRequestCallbacks.remove(_permission);

        if (callbacks == null) {
            return;
        }

        List<Runnable> resultCallbacks = _granted == true
            ? callbacks.successCallbacks
            : callbacks.failureCallbacks;

        for (Runnable callback : resultCallbacks) {
            try {
                callback.run();
            } catch (final RuntimeException e) {
                MengineLog.logException(TAG, e, Map.of("permission", _permission));
            }
        }
    }

    public ActivityResultLauncher<Intent> registerForActivityResultIntent(@NonNull ActivityResultCallback<ActivityResult> _callback) {
        ActivityResultContract<Intent, ActivityResult> contract = new ActivityResultContracts.StartActivityForResult();

        ActivityResultLauncher<Intent> launcher = this.registerForActivityResult(contract, _callback);

        return launcher;
    }

    public ActivityResultLauncher<IntentSenderRequest> registerForActivityResultIntentSender(@NonNull ActivityResultCallback<ActivityResult> _callback) {
        ActivityResultContract<IntentSenderRequest, ActivityResult> contract = new ActivityResultContracts.StartIntentSenderForResult();

        ActivityResultLauncher<IntentSenderRequest> launcher = this.registerForActivityResult(contract, _callback);

        return launcher;
    }

    public ELifecycleState getLifecycleState() {
        return m_lifecycleState;
    }

    @Override
    protected void onCreate(Bundle _savedInstanceState) {
        super.onCreate(_savedInstanceState);

        m_lifecycleState = ELifecycleState.ACTIVITY_CREATE;

        MengineLog.logDebug(TAG, "[BEGIN] onCreate savedInstanceState: %s"
            , _savedInstanceState
        );

        long activity_timestamp = MengineUtils.getTimestamp();

        try {
            Thread.currentThread().setName("MNGActivity");
        } catch (final Exception e) {
            MengineLog.logMessage(TAG, "modify activity thread name exception: %s"
                , e.getMessage()
            );
        }

        MengineApplication application = (MengineApplication)this.getApplication();

        if (application.isInvalidInitialize() == true) {
            Throwable e = application.getInvalidInitializeException();

            MengineAnalytics.buildEvent("mng_activity_create_failed")
                .addParameterThrowable("reason", e)
                .logAndFlush();

            MengineLog.logException(TAG, e, Map.of());

            this.finishWithAlertDialog("Activity failed to initialize because the application encountered an error");

            return;
        }

        if (application.isQuitRequested() == true) {
            MengineLog.logMessage(TAG, "onCreate: application quit already requested");

            this.finishAndRemoveTask();

            return;
        }

        INSTANCE = this;
        m_engineActivityInitialized = true;

        List<MengineServiceInterface> services = application.getServices();

        for (MengineServiceInterface s : services) {
            s.onActivityInitialize(this);

            if (s instanceof MengineListenerActivity listener) {
                m_activityListeners.add(listener);
            }
        }

        application.setState("activity.lifecycle", "create");
        application.setState("activity.init", "begin");

        Resources resources = getResources();
        Configuration configuration = resources.getConfiguration();

        m_currentLocale = MengineUtils.getConfigurationLocale(configuration);

        Looper mainLooper = Looper.getMainLooper();
        m_commandHandler = new MengineCommandHandler(mainLooper, this);

        application.setState("activity.init", "setup_relativelayout");

        RelativeLayout contentView = new RelativeLayout(this);

        m_contentView = contentView;

        m_activityContent.onActivityCreate(contentView);

        application.setState("activity.init", "setup_contentview");

        this.setContentView(m_contentView);

        application.setState("activity.init", "setup_clipboard");

        MengineClipboard clipboard = new MengineClipboard(this);

        m_clipboard = clipboard;

        application.setState("activity.init", "bootstrap");

        MengineNative.AndroidKernelService_addPlugin("Activity", this);

        application.setState("activity.init", "plugin_create");

        List<MengineListenerActivity> listeners = this.getActivityListeners();

        for (MengineListenerActivity l : listeners) {
            if (l.onAvailable(application) == false) {
                continue;
            }

            long service_timestamp = MengineUtils.getTimestamp();

            try {
                l.onCreate(this, _savedInstanceState);
            } catch (final MengineServiceInvalidInitializeException e) {
                application.setState("activity.init", "plugin_create_exception." + l.getServiceName());

                MengineAnalytics.buildEvent("mng_activity_create_failed")
                    .addParameterException("reason", e)
                    .logAndFlush();

                MengineLog.logException(TAG, e, Map.of("plugin", l.getServiceName()));

                this.finishWithAlertDialog("Activity failed to initialize because the invalid create plugin %s"
                    , l.getServiceName()
                );

                return;
            }

            MengineLog.logDebug(TAG, "onCreate plugin: %s time: %d"
                , l.getServiceName()
                , MengineUtils.getTimestamp() - service_timestamp
            );
        }

        Intent intent = this.getIntent();
        m_activityContent.onPlatformIntent(intent, true);

        application.setState("activity.init", "end");

        application.setState("activity.lifecycle", "created");

        MengineLog.logDebug(TAG, "[END] onCreate time: %d"
            , MengineUtils.getTimestamp() - activity_timestamp
        );
    }

    @Override
    protected void onPostCreate(@Nullable Bundle _savedInstanceState) {
        super.onPostCreate(_savedInstanceState);

        m_lifecycleState = ELifecycleState.ACTIVITY_POST_CREATE;

        MengineLog.logDebug(TAG, "[BEGIN] onPostCreate savedInstanceState: %s"
            , _savedInstanceState
        );

        MengineApplication application = (MengineApplication)this.getApplication();

        if (application.isInvalidInitialize() == true) {
            MengineLog.logMessage(TAG, "onPostCreate: application invalid initialize");

            return;
        }

        application.setState("activity.lifecycle", "post_create");

        List<MengineListenerActivity> listeners = this.getActivityListeners();

        for (MengineListenerActivity l : listeners) {
            if (l.onAvailable(application) == false) {
                continue;
            }

            MengineLog.logDebug(TAG, "onPostCreate plugin: %s"
                , l.getServiceName()
            );

            try {
                l.onPostCreate(this, _savedInstanceState);
            } catch (final MengineServiceInvalidInitializeException e) {
                application.setState("activity.init", "plugin_create_exception." + l.getServiceName());

                MengineAnalytics.buildEvent("mng_activity_create_failed")
                    .addParameterException("reason", e)
                    .logAndFlush();

                MengineLog.logException(TAG, e, Map.of("plugin", l.getServiceName()));

                this.finishWithAlertDialog("Activity failed to initialize because the invalid post create plugin %s"
                    , l.getServiceName()
                );

                return;
            }
        }

        MengineLog.logDebug(TAG, "[END] onPostCreate");
    }

    @SuppressWarnings("deprecation")
    private void setupFullscreenModeListener(Window _window) {
        if (_window == null) {
            MengineLog.logError(TAG, "setupFullscreenModeListener invalid window");

            return;
        }

        View decorView = _window.getDecorView();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            decorView.setOnApplyWindowInsetsListener((_v, _insets) -> {
                boolean isSystemBarsVisible = _insets.isVisible(WindowInsets.Type.systemBars());

                if (isSystemBarsVisible == true) {
                    this.syncFullscreenWindow(_window);
                }

                return _insets;
            });
        } else {
            decorView.setOnSystemUiVisibilityChangeListener(_visibility -> {
                boolean isFullscreenEnable = (_visibility & View.SYSTEM_UI_FLAG_FULLSCREEN) != 0;
                boolean isNavigationHidden = (_visibility & View.SYSTEM_UI_FLAG_HIDE_NAVIGATION) != 0;

                if (isFullscreenEnable == false || isNavigationHidden == false) {
                    this.syncFullscreenWindow(_window);
                }
            });
        }
    }

    @SuppressWarnings("deprecation")
    private void releaseFullscreenModeListener(Window _window) {
        if (_window == null) {
            MengineLog.logError(TAG, "releaseFullscreenModeListener invalid window");

            return;
        }

        View decorView = _window.getDecorView();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            decorView.setOnApplyWindowInsetsListener(null);
        } else {
            decorView.setOnSystemUiVisibilityChangeListener(null);
        }
    }

    @SuppressWarnings("deprecation")
    private void syncFullscreenWindowQ(Window _window) {
        int flags = View.SYSTEM_UI_FLAG_FULLSCREEN |
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY |
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION |
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE;

        View decorView = _window.getDecorView();
        decorView.setSystemUiVisibility(flags);

        _window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        _window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        _window.clearFlags(WindowManager.LayoutParams.FLAG_FORCE_NOT_FULLSCREEN);
    }

    @SuppressWarnings("deprecation")
    private void syncFullscreenWindow(Window _window) {
        if (_window == null) {
            MengineLog.logError(TAG, "syncFullscreenWindow invalid window");

            return;
        }

        MengineLog.logDebug(TAG, "sync fullscreen mode");

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            _window.setDecorFitsSystemWindows(false);

            WindowInsetsController insetsController = _window.getInsetsController();

            if (insetsController == null) {
                this.syncFullscreenWindowQ(_window);
            } else {
                insetsController.hide(WindowInsets.Type.systemBars());
                insetsController.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            this.syncFullscreenWindowQ(_window);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams params = _window.getAttributes();
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            _window.setAttributes(params);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean _hasFocus) {
        super.onWindowFocusChanged(_hasFocus);

        MengineLog.logDebug(TAG, "[BEGIN] onWindowFocusChanged focus: %s"
            , _hasFocus
        );

        MengineApplication application = (MengineApplication)this.getApplication();

        if (application.isInvalidInitialize() == true) {
            MengineLog.logMessage(TAG, "onWindowFocusChanged: application invalid initialize");

            return;
        }

        application.setState("activity.lifecycle", "window_focus_changed:" + (_hasFocus == true ? "true" : "false"));

        if (_hasFocus == true) {
            Window window = this.getWindow();

            this.syncFullscreenWindow(window);
        }

        m_activityContent.onPlatformFocus(_hasFocus);

        MengineLog.logDebug(TAG, "[END] onWindowFocusChanged focus: %s"
            , _hasFocus
        );
    }

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();

        MengineLog.logDebug(TAG, "[BEGIN] onAttachedToWindow");

        MengineApplication application = (MengineApplication)this.getApplication();

        if (application.isInvalidInitialize() == true) {
            MengineLog.logMessage(TAG, "onAttachedToWindow: application invalid initialize");

            return;
        }

        application.setState("activity.lifecycle", "attached_to_window");

        Window window = this.getWindow();

        this.setupFullscreenModeListener(window);

        this.syncFullscreenWindow(window);

        MengineLog.logDebug(TAG, "[END] onAttachedToWindow");
    }

    @Override
    public void onDetachedFromWindow() {
        super.onDetachedFromWindow();

        MengineLog.logDebug(TAG, "[BEGIN] onDetachedFromWindow");

        MengineApplication application = (MengineApplication)this.getApplication();

        if (application.isInvalidInitialize() == true) {
            MengineLog.logMessage(TAG, "onDetachedFromWindow: application invalid initialize");

            return;
        }

        application.setState("activity.lifecycle", "detached_from_window");

        Window window = this.getWindow();

        this.releaseFullscreenModeListener(window);

        MengineLog.logDebug(TAG, "[END] onDetachedFromWindow");
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle _outState) {
        super.onSaveInstanceState(_outState);

        MengineLog.logDebug(TAG, "[BEGIN] onSaveInstanceState: %s"
            , _outState
        );

        MengineApplication application = (MengineApplication)this.getApplication();

        if (application.isInvalidInitialize() == true) {
            MengineLog.logMessage(TAG, "onSaveInstanceState: application invalid initialize");

            return;
        }

        application.setState("activity.lifecycle", "save_instance_state");

        MengineLog.logDebug(TAG, "[END] onSaveInstanceState");
    }

    @Override
    public void onRestoreInstanceState(@NonNull Bundle _savedInstanceState) {
        super.onRestoreInstanceState(_savedInstanceState);

        MengineLog.logDebug(TAG, "[BEGIN] onRestoreInstanceState: %s"
            , _savedInstanceState
        );

        MengineApplication application = (MengineApplication)this.getApplication();

        if (application.isInvalidInitialize() == true) {
            MengineLog.logMessage(TAG, "onRestoreInstanceState: application invalid initialize");

            return;
        }

        application.setState("activity.lifecycle", "restore_instance_state");

        MengineLog.logDebug(TAG, "[END] onRestoreInstanceState");
    }

    @Override
    public void onActivityResult(int _requestCode, int _resultCode, Intent _data) {
        MengineApplication application = (MengineApplication)this.getApplication();

        MengineLog.logDebug(TAG, "[BEGIN] onActivityResult request: %d result: %d"
            , _requestCode
            , _resultCode
        );

        if (application.isInvalidInitialize() == true) {
            MengineLog.logMessage(TAG, "onActivityResult: application invalid initialize");

            return;
        }

        application.setState("activity.result", "request." + _requestCode + ".result." + _resultCode );

        List<MengineListenerActivity> listeners = this.getActivityListeners();

        for (MengineListenerActivity l : listeners) {
            if (l.onAvailable(application) == false) {
                continue;
            }

            MengineLog.logDebug(TAG, "onActivityResultBefore plugin: %s request: %d result: %d"
                , l.getServiceName()
                , _requestCode
                , _resultCode
            );

            l.onActivityResultBefore(this, _requestCode, _resultCode, _data);
        }

        super.onActivityResult(_requestCode, _resultCode, _data);

        for (MengineListenerActivity l : listeners) {
            if (l.onAvailable(application) == false) {
                continue;
            }

            MengineLog.logDebug(TAG, "onActivityResult plugin: %s request: %d result: %d"
                , l.getServiceName()
                , _requestCode
                , _resultCode
            );

            l.onActivityResult(this, _requestCode, _resultCode, _data);
        }

        MengineLog.logDebug(TAG, "[END] onActivityResult");
    }

    @Override
    public void onStart() {
        super.onStart();

        m_lifecycleState = ELifecycleState.ACTIVITY_START;

        MengineLog.logDebug(TAG, "[BEGIN] onStart");

        MengineApplication application = (MengineApplication)this.getApplication();

        if (application.isInvalidInitialize() == true) {
            MengineLog.logMessage(TAG, "onStart: application invalid initialize");

            return;
        }

        application.setState("activity.lifecycle", "start");

        m_activityContent.onContentLifecycle(ELifecycleState.ACTIVITY_START);

        List<MengineListenerActivity> listeners = this.getActivityListeners();

        for (MengineListenerActivity l : listeners) {
            if (l.onAvailable(application) == false) {
                continue;
            }

            MengineLog.logDebug(TAG, "onStart plugin: %s"
                , l.getServiceName()
            );

            l.onStart(this);
        }

        application.setState("activity.lifecycle", "started");

        m_activityContent.onPlatformLifecycle(ELifecycleState.ACTIVITY_START);

        MengineLog.logDebug(TAG, "[END] onStart");
    }

    @Override
    public void onStop() {
        super.onStop();

        m_lifecycleState = ELifecycleState.ACTIVITY_STOP;

        MengineLog.logDebug(TAG, "[BEGIN] onStop");

        MengineApplication application = (MengineApplication)this.getApplication();

        if (application.isInvalidInitialize() == true) {
            MengineLog.logMessage(TAG, "onStop: application invalid initialize");

            return;
        }

        application.setState("activity.lifecycle", "stop");

        m_activityContent.onContentLifecycle(ELifecycleState.ACTIVITY_STOP);

        List<MengineListenerActivity> listeners = this.getActivityListeners();

        for (MengineListenerActivity l : listeners) {
            if (l.onAvailable(application) == false) {
                continue;
            }

            MengineLog.logDebug(TAG, "onStop plugin: %s"
                , l.getServiceName()
            );

            l.onStop(this);
        }

        application.setState("activity.lifecycle", "stopped");

        m_activityContent.onPlatformLifecycle(ELifecycleState.ACTIVITY_STOP);

        MengineLog.logDebug(TAG, "[END] onStop");
    }

    @Override
    public void onPause() {
        super.onPause();

        m_lifecycleState = ELifecycleState.ACTIVITY_PAUSE;

        MengineLog.logDebug(TAG, "[BEGIN] onPause");

        MengineApplication application = (MengineApplication)this.getApplication();

        application.stopPlayTime();

        if (application.isInvalidInitialize() == true) {
            MengineLog.logMessage(TAG, "onPause: application invalid initialize");

            return;
        }

        application.setState("activity.lifecycle", "pause");

        application.onServicesSave();

        MengineStatistic.save(application);

        m_activityContent.onContentLifecycle(ELifecycleState.ACTIVITY_PAUSE);

        List<MengineListenerActivity> listeners = this.getActivityListeners();

        for (MengineListenerActivity l : listeners) {
            if (l.onAvailable(application) == false) {
                continue;
            }

            MengineLog.logDebug(TAG, "onPause plugin: %s"
                , l.getServiceName()
            );

            l.onPause(this);
        }

        application.setState("activity.lifecycle", "paused");

        m_activityContent.onPlatformLifecycle(ELifecycleState.ACTIVITY_PAUSE);

        MengineLog.logDebug(TAG, "[END] onPause");
    }

    @Override
    public void onResume() {
        super.onResume();

        m_lifecycleState = ELifecycleState.ACTIVITY_RESUME;

        MengineLog.logDebug(TAG, "[BEGIN] onResume");

        MengineApplication application = (MengineApplication)this.getApplication();

        if (application.isInvalidInitialize() == true) {
            MengineLog.logMessage(TAG, "onResume: application invalid initialize");

            return;
        }

        application.startPlayTime();

        application.setState("activity.lifecycle", "resume");

        m_activityContent.onContentLifecycle(ELifecycleState.ACTIVITY_RESUME);

        List<MengineListenerActivity> listeners = this.getActivityListeners();

        for (MengineListenerActivity l : listeners) {
            if (l.onAvailable(application) == false) {
                continue;
            }

            MengineLog.logDebug(TAG, "onResume plugin: %s"
                , l.getServiceName()
            );

            l.onResume(this);
        }

        application.setState("activity.lifecycle", "resumed");

        m_activityContent.onPlatformLifecycle(ELifecycleState.ACTIVITY_RESUME);

        MengineLog.logDebug(TAG, "[END] onResume");
    }

    @Override
    public void onNewIntent(Intent _intent) {
        super.onNewIntent(_intent);

        MengineLog.logDebug(TAG, "[BEGIN] onNewIntent intent: %s"
            , _intent
        );

        MengineApplication application = (MengineApplication)this.getApplication();

        if (application.isInvalidInitialize() == true) {
            MengineLog.logMessage(TAG, "onNewIntent: application invalid initialize");

            return;
        }

        String action = _intent.getAction();

        action = Objects.requireNonNullElse(action, "");

        application.setState("activity.intent_action", action);

        m_activityContent.onPlatformIntent(_intent, false);

        List<MengineListenerActivity> listeners = this.getActivityListeners();

        for (MengineListenerActivity l : listeners) {
            if (l.onAvailable(application) == false) {
                continue;
            }

            MengineLog.logDebug(TAG, "onNewIntent plugin: %s"
                , l.getServiceName()
            );

            l.onNewIntent(this, _intent);
        }

        MengineLog.logDebug(TAG, "[END] onNewIntent intent");
    }

    @Override
    public void onDestroy() {
        m_lifecycleState = ELifecycleState.ACTIVITY_DESTROY;

        MengineLog.logDebug(TAG, "[BEGIN] onDestroy");

        m_deleteAccountFlowActive = false;
        this.dismissDeleteAccountProgressDialog();

        if (m_engineActivityInitialized == false) {
            super.onDestroy();

            m_activityContent.onActivityPostDestroy();

            return;
        }

        MengineApplication application = (MengineApplication)this.getApplication();

        if (application.isInvalidInitialize() == true) {
            MengineLog.logMessage(TAG, "onDestroy: application invalid initialize");

            super.onDestroy();

            m_activityContent.onActivityPostDestroy();

            return;
        }

        application.setState("activity.lifecycle", "destroy");

        List<MengineListenerActivity> listeners = this.getActivityListeners();

        for (MengineListenerActivity l : listeners) {
            if (l.onAvailable(application) == false) {
                continue;
            }

            MengineLog.logDebug(TAG, "onDestroy plugin: %s"
                , l.getServiceName()
            );

            l.onDestroy(this);
        }

        List<MengineServiceInterface> services = application.getServices();

        for (MengineServiceInterface s : services) {
            s.onActivityFinalize(this);
        }

        if (m_clipboard != null) {
            m_clipboard.handleDestroy();
            m_clipboard = null;
        }

        m_activityContent.onActivityDestroy();

        if (m_contentView != null) {
            m_contentView.removeAllViews();
            m_contentView = null;
        }

        if (m_commandHandler != null) {
            m_commandHandler.removeCallbacksAndMessages(null);
            m_commandHandler = null;
        }

        MengineNative.AndroidKernelService_removePlugin("Activity");

        m_activityContent.onPlatformLifecycle(ELifecycleState.ACTIVITY_DESTROY);

        m_activityListeners.clear();

        MengineLog.logDebug(TAG, "[END] onDestroy");

        if (INSTANCE == this) {
            INSTANCE = null;
        }

        super.onDestroy();

        m_activityContent.onActivityPostDestroy();

        if (m_quitApplicationAfterDestroy == true) {
            application.quit();
        }
    }

    @Override
    public void onRestart() {
        super.onRestart();

        m_lifecycleState = ELifecycleState.ACTIVITY_RESTART;

        MengineLog.logDebug(TAG, "[BEGIN] onRestart");

        MengineApplication application = (MengineApplication)this.getApplication();

        if (application.isInvalidInitialize() == true) {
            MengineLog.logMessage(TAG, "onRestart: application invalid initialize");

            return;
        }

        application.setState("activity.lifecycle", "restart");

        List<MengineListenerActivity> listeners = this.getActivityListeners();

        for (MengineListenerActivity l : listeners) {
            if (l.onAvailable(application) == false) {
                continue;
            }

            MengineLog.logDebug(TAG, "onRestart plugin: %s"
                , l.getServiceName()
            );

            l.onRestart(this);
        }

        application.setState("activity.lifecycle", "restarted");

        m_activityContent.onPlatformLifecycle(ELifecycleState.ACTIVITY_RESTART);

        MengineLog.logDebug(TAG, "[END] onRestart");
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration _newConfig) {
        super.onConfigurationChanged(_newConfig);

        MengineLog.logDebug(TAG, "[BEGIN] onConfigurationChanged config: %s"
            , _newConfig
        );

        MengineApplication application = (MengineApplication)this.getApplication();

        if (application.isInvalidInitialize() == true) {
            MengineLog.logMessage(TAG, "onConfigurationChanged: application invalid initialize");

            return;
        }

        application.setState("configuration.orientation", _newConfig.orientation);

        List<MengineListenerActivity> listeners = this.getActivityListeners();

        for (MengineListenerActivity l : listeners) {
            if (l.onAvailable(application) == false) {
                continue;
            }

            MengineLog.logDebug(TAG, "onConfigurationChanged plugin: %s"
                , l.getServiceName()
            );

            l.onConfigurationChanged(this, _newConfig);
        }

        Locale newLocale = MengineUtils.getConfigurationLocale(_newConfig);

        if (Objects.equals(m_currentLocale, newLocale) == false) {
            m_currentLocale = newLocale;

            String language = m_currentLocale.getLanguage();

            m_activityContent.onPlatformLocale(language);
        }

        MengineLog.logDebug(TAG, "[END] onConfigurationChanged");
    }

    @Override
    public void onRequestPermissionsResult(int _requestCode, @NonNull String[] _permissions, @NonNull int[] _grantResults) {
        super.onRequestPermissionsResult(_requestCode, _permissions, _grantResults);

        MengineLog.logDebug(TAG, "[BEGIN] onRequestPermissionsResult request: %d permissions: %s grantResults: %s"
            , _requestCode
            , Arrays.toString(_permissions)
            , Arrays.toString(_grantResults)
        );

        MengineApplication application = (MengineApplication)this.getApplication();

        if (application.isInvalidInitialize() == true) {
            MengineLog.logMessage(TAG, "onRequestPermissionsResult: application invalid initialize");

            return;
        }

        List<MengineListenerActivity> listeners = this.getActivityListeners();

        for (MengineListenerActivity l : listeners) {
            if (l.onAvailable(application) == false) {
                continue;
            }

            MengineLog.logDebug(TAG, "onRequestPermissionsResult plugin: %s request: %d"
                , l.getServiceName()
                , _requestCode
            );

            l.onRequestPermissionsResult(this, _requestCode, _permissions, _grantResults);
        }

        MengineLog.logDebug(TAG, "[END] onRequestPermissionsResult");
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent _event) {
        MengineApplication application = (MengineApplication)this.getApplication();

        MengineLog.logDebug(TAG, "[BEGIN] dispatchKeyEvent action: %d key: %d scan: %d"
            , _event.getAction()
            , _event.getKeyCode()
            , _event.getScanCode()
        );

        if (application.isInvalidInitialize() == true) {
            MengineLog.logMessage(TAG, "dispatchKeyEvent: application invalid initialize");

            return super.dispatchKeyEvent(_event);
        }

        if (MengineFragmentKeyEvent.INSTANCE.dispatchKeyEvent(this, _event) == true) {
            return true;
        }

        MengineLog.logDebug(TAG, "[END] dispatchKeyEvent");

        return super.dispatchKeyEvent(_event);
    }

    public void postCommand(Runnable _command) {
        m_commandHandler.post(_command);
    }

    /***********************************************************************************************
     * Activity Listeners
     **********************************************************************************************/

    public void showAlertDialog(String _caption, String _message) {
        MengineUI.showOkAlertDialog(this, null, _caption, _message);
    }

    public boolean showSystemDialog(String _title, String _message, @NonNull MengineNativeRunnable _callback) {
        if (MengineUI.showOkAlertDialog(this, _callback, _callback::close, _title, _message) == false) {
            _callback.close();

            return false;
        }

        return true;
    }

    /***********************************************************************************************
     * Keyboard Methods
     **********************************************************************************************/

    public void showKeyboard() {
        m_activityContent.showKeyboard();
    }

    public void hideKeyboard() {
        m_activityContent.hideKeyboard();
    }

    public boolean isShowKeyboard() {
        if (m_activityContent.isShowKeyboard() == false) {
            return false;
        }

        return true;
    }

    /***********************************************************************************************
     * Clipboard Methods
     **********************************************************************************************/

    public boolean hasClipboardText() {
        boolean result = m_clipboard.hasText();

        return result;
    }

    public String getClipboardText() {
        String text = m_clipboard.getText();

        return text;
    }

    public void setClipboardText(String _text) {
        m_clipboard.setText(_text);
    }

    /***********************************************************************************************
     * Linking Methods
     **********************************************************************************************/

    public boolean linkingOpenURL(String _url) {
        boolean result = MengineProcedureManager.execute(this, "openUrl", _url);

        return result;
    }

    public boolean linkingOpenMail(String _email, String _subject, String _body, String _technically) {
        boolean result = MengineProcedureManager.execute(this, "sendMail", _email, _subject, _body, _technically);

        return result;
    }

    public boolean linkingOpenDeleteAccount() {
        if (BuildConfig.MENGINE_RUNTIME_NATIVE == false) {
            return false;
        }

        if (m_deleteAccountFlowActive == true) {
            return false;
        }

        m_deleteAccountFlowActive = true;

        boolean result = MengineProcedureManager.execute(this, "deleteAccount");

        if (result == false) {
            m_deleteAccountFlowActive = false;
        }

        return result;
    }

    public void linkingQuitApplication() {
        this.runOnUiThread(this::quitApplication);
    }

    private void quitApplication() {
        m_quitApplicationAfterDestroy = true;

        this.finishAndRemoveTask();
    }

    private void terminateApplicationAfterAccountDeletion() {
        this.finishAndRemoveTask();

        MengineUtils.performOnMainThreadDelayed(
            MengineApplication.INSTANCE::terminateProcess,
            ACCOUNT_DELETION_PROCESS_EXIT_DELAY_MS
        );
    }

    public void showDeleteAccountProgressDialog() {
        m_deleteAccountFlowActive = true;

        if (m_deleteAccountProgressDialog != null) {
            return;
        }

        m_deleteAccountProgressDialog = MengineUI.showProgressAlertDialogRes(this
            , R.string.mengine_delete_account_wait_title
            , R.string.mengine_delete_account_wait_message
        );
    }

    public void cancelDeleteAccountFlow() {
        m_deleteAccountFlowActive = false;
        this.dismissDeleteAccountProgressDialog();
    }

    public boolean linkingCompleteDeleteAccount(int _result) {
        if (_result < DELETE_ACCOUNT_RESULT_ACCEPTED || _result > DELETE_ACCOUNT_RESULT_COMPLETED) {
            return false;
        }

        if (MengineUtils.isActivityAvailable(this) == false) {
            return false;
        }

        m_deleteAccountFlowActive = false;

        this.runOnUiThread(() -> {
            this.dismissDeleteAccountProgressDialog();

            switch (_result) {
            case DELETE_ACCOUNT_RESULT_ACCEPTED:
                MengineApplication.INSTANCE.removeUserDataForAccountDeletion();

                MengineUI.showOkAlertDialogRes(this, this::terminateApplicationAfterAccountDeletion
                    , R.string.mengine_delete_account_success_title
                    , R.string.mengine_delete_account_success_message
                );
                break;
            case DELETE_ACCOUNT_RESULT_OFFLINE:
                MengineUI.showOkAlertDialogRes(this, null
                    , R.string.mengine_delete_account_error_title
                    , R.string.mengine_delete_account_error_offline_message
                );
                break;
            case DELETE_ACCOUNT_RESULT_AMBIGUOUS:
                MengineUI.showOkAlertDialogRes(this, null
                    , R.string.mengine_delete_account_error_title
                    , R.string.mengine_delete_account_error_ambiguous_message
                );
                break;
            case DELETE_ACCOUNT_RESULT_SERVER_ERROR:
                MengineUI.showOkAlertDialogRes(this, null
                    , R.string.mengine_delete_account_error_title
                    , R.string.mengine_delete_account_error_server_message
                );
                break;
            case DELETE_ACCOUNT_RESULT_PENDING:
                MengineUI.showOkAlertDialogRes(this, this::terminateApplicationAfterAccountDeletion
                    , R.string.mengine_delete_account_pending_title
                    , R.string.mengine_delete_account_pending_message
                );
                break;
            case DELETE_ACCOUNT_RESULT_COMPLETED:
                MengineApplication.INSTANCE.removeUserDataForAccountDeletion();

                MengineUI.showOkAlertDialogRes(this, this::terminateApplicationAfterAccountDeletion
                    , R.string.mengine_delete_account_completed_title
                    , R.string.mengine_delete_account_completed_message
                );
                break;
            }
        });

        return true;
    }

    private void dismissDeleteAccountProgressDialog() {
        if (m_deleteAccountProgressDialog == null) {
            return;
        }

        m_deleteAccountProgressDialog.dismiss();
        m_deleteAccountProgressDialog = null;
    }

    public boolean isNetworkAvailable() {
        return MengineNetwork.isNetworkAvailable();
    }
}
