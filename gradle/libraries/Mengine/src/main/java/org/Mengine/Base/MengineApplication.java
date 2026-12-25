package org.Mengine.Base;

import android.app.Application;
import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build;
import android.os.StrictMode;
import android.provider.Settings;

import androidx.annotation.AnyRes;
import androidx.annotation.BoolRes;
import androidx.annotation.IntegerRes;
import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Size;
import androidx.annotation.StringRes;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TimeZone;
import java.util.concurrent.ConcurrentHashMap;

public abstract class MengineApplication extends Application {
    private static final MengineTag TAG = MengineTag.of("MNGApplication");
    private static final String PREFERENCE_ACCOUNT_DELETION_RESTART = "account_deletion_restart";
    private static final String PREFERENCE_EXPECTED_PROCESS_EXIT = "expected_process_exit";
    private static final String PREFERENCE_PLAY_TIME = "play_time";

    static {
        System.loadLibrary(BuildConfig.MENGINE_NATIVE_APPLICATION);
    }

    public static MengineApplication INSTANCE = null;

    private String m_androidId;

    private long m_saveVersion = -1;
    private String m_installId;
    private long m_installTimestamp = -1;
    private String m_installVersion;
    private long m_installRND = -1;
    private long m_sessionIndex = -1;
    private long m_sessionTimestamp = -1;
    private long m_sessionRND = -1;
    private String m_sessionId;
    private Calendar m_sessionDate;
    private long m_sessionGap = 0;

    private long m_playTime;
    private long m_playTimeStarted = -1;

    protected String m_userId;

    //ToDo sync acquisition
    protected String m_adid;
    protected String m_acquisitionNetwork;
    protected String m_acquisitionCampaign;

    private boolean m_invalidInitialize = false;
    private Throwable m_invalidInitializeException = null;

    private volatile MengineParamTransparencyConsent m_transparencyConsent;

    private MengineMain m_main;

    private Object m_nativeApplication;

    private final List<MengineServiceInterface> m_services = new ArrayList<>();
    private final Map<String, MengineService> m_dictionaryServices = new HashMap<>();
    private final Map<String, Object> m_states = new ConcurrentHashMap<>();

    private static final Object m_syncronizationSemaphores = new Object();
    private final Map<String, MengineSemaphore> m_semaphores = new HashMap<>();

    private final List<MengineFragmentInterface> m_fragments = new ArrayList<>();

    private final List<MengineListenerApplication> m_applicationListeners = new ArrayList<>();

    private final Object m_syncState = new Object();

    public static boolean isMasterRelease() {
        return MengineNative.AndroidEnv_isMasterRelease();
    }

    public static String getEngineGITSHA1() {
        return MengineNative.AndroidEnv_getEngineGITSHA1();
    }

    public static String getEngineVersion() {
        return MengineNative.AndroidEnv_getEngineVersion();
    }

    public static String getBuildDate() {
        return MengineNative.AndroidEnv_getBuildDate();
    }

    public static String getBuildUsername() {
        return MengineNative.AndroidEnv_getBuildUsername();
    }

    public abstract String[] getAndroidPlugins();
    public abstract String[] getAndroidActivities();
    public abstract String[] getAndroidExtensions();
    public abstract String getApplicationId();
    public abstract int getVersionCode();
    public abstract String getVersionName();
    public abstract boolean isBuildPublish();
    public abstract String getApplicationOptions();

    public void createFragment(Class<?> _cls) {
        MengineFragmentInterface fragment = (MengineFragmentInterface) MengineUtils.newInstance(TAG, _cls, true);

        if (fragment == null) {
            MengineLog.logError(TAG, "invalid create instance fragment: %s"
                , _cls.getName()
            );

            return;
        }

        m_fragments.add(fragment);
    }

    public void createProcedure(Class<? extends MengineProcedureInterface> _cls) {
        try {
            Class.forName(_cls.getName(), true, _cls.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new RuntimeException(e);
        }
    }

    public MengineApplication() {
        super();

        MengineApplication.INSTANCE = this;

        this.createFragment(MengineFragmentAdRevenue.class);
        this.createFragment(MengineFragmentAcquisition.class);
        this.createFragment(MengineFragmentAdvertisingId.class);
        this.createFragment(MengineFragmentAnalytics.class);
        this.createFragment(MengineFragmentAttribution.class);
        this.createFragment(MengineFragmentConnectivity.class);
        this.createFragment(MengineFragmentEngine.class);
        this.createFragment(MengineFragmentGame.class);
        this.createFragment(MengineFragmentInAppPurchase.class);
        this.createFragment(MengineFragmentKeyEvent.class);
        this.createFragment(MengineFragmentLogger.class);
        this.createFragment(MengineFragmentPerformance.class);
        this.createFragment(MengineFragmentPushToken.class);
        this.createFragment(MengineFragmentRemoteConfig.class);
        this.createFragment(MengineFragmentRemoteMessage.class);
        this.createFragment(MengineFragmentUser.class);
        this.createFragment(MengineFragmentTransparencyConsent.class);

        this.createProcedure(MengineProcedureOpenUrl.class);
        this.createProcedure(MengineProcedureSendMail.class);
        this.createProcedure(MengineProcedureDeleteAccount.class);

        String applicationId = this.getApplicationId();
        String versionName = this.getVersionName();
        int versionCode = this.getVersionCode();

        MengineLog.logInfo(TAG, "app id: %s version: %s [%d]"
            , applicationId
            , versionName
            , versionCode
        );

        String[] plugins = this.getAndroidPlugins();

        for (String namePlugin : plugins) {
            if (this.createService(namePlugin) == false) {
                this.invalidInitialize(new MengineServiceInvalidInitializeException("invalid create plugin"), Map.of("service", namePlugin));

                return;
            }
        }

        String[] extensions = this.getAndroidExtensions();

        MenginePluginExtensionManager.loadExtensions(extensions);
    }

    public String getAndroidId() {
        return m_androidId;
    }

    public long getSaveVersion() {
        return m_saveVersion;
    }

    public String getInstallId() {
        return m_installId;
    }

    public long getInstallTimestamp() {
        return m_installTimestamp;
    }

    public String getInstallVersion() {
        return m_installVersion;
    }

    public long getInstallRND() {
        return m_installRND;
    }

    public long getSessionIndex() {
        return m_sessionIndex;
    }

    public long getSessionTimestamp() {
        return m_sessionTimestamp;
    }

    public long getSessionRND() {
        return m_sessionRND;
    }

    public String getSessionId() {
        return m_sessionId;
    }

    public long getSessionDateYear() {
        return m_sessionDate.get(Calendar.YEAR);
    }

    public long getSessionDateMonth() {
        return m_sessionDate.get(Calendar.MONTH) + 1L;
    }

    public long getSessionDateDay() {
        return m_sessionDate.get(Calendar.DAY_OF_MONTH);
    }

    public long getSessionDateHour() {
        return m_sessionDate.get(Calendar.HOUR_OF_DAY);
    }

    public long getSessionDateWeekday() {
        return (m_sessionDate.get(Calendar.DAY_OF_WEEK) + 5L) % 7L + 1L;
    }

    public long getSessionGap() {
        return m_sessionGap;
    }

    @MainThread
    public long getPlayTime() {
        if (m_playTimeStarted == -1) {
            return m_playTime;
        }

        long now = MengineUtils.getUptimeTimestamp();
        long elapsedTime = now - m_playTimeStarted;
        long playTime = m_playTime + elapsedTime;

        return playTime;
    }

    @MainThread
    void startPlayTime() {
        if (m_playTimeStarted != -1) {
            return;
        }

        m_playTimeStarted = MengineUtils.getUptimeTimestamp();
    }

    @MainThread
    void stopPlayTime() {
        if (m_playTimeStarted == -1) {
            return;
        }

        long now = MengineUtils.getUptimeTimestamp();
        long elapsedTime = now - m_playTimeStarted;
        m_playTimeStarted = -1;

        m_playTime = MenginePreferences.addPreferenceLong(PREFERENCE_PLAY_TIME, elapsedTime);
    }

    public String getDeviceManufacturer() {
        String deviceManufacturer = android.os.Build.MANUFACTURER;

        return deviceManufacturer;
    }

    public String getDeviceBrand() {
        String deviceBrand = android.os.Build.BRAND;

        return deviceBrand;
    }

    public String getDeviceModel() {
        String deviceName = android.os.Build.MODEL;

        return deviceName;
    }

    public String getDeviceLanguage() {
        Locale locale = Locale.getDefault();
        String language = locale.toLanguageTag();

        return language;
    }

    public int getSDKVersion() {
        int SDKVersion = Build.VERSION.SDK_INT;

        return SDKVersion;
    }

    public String getOSVersion() {
        String OSVersion = Build.VERSION.RELEASE;

        return OSVersion;
    }

    private String getSecureAndroidId() {
        Context context = this.getApplicationContext();

        ContentResolver resolver = context.getContentResolver();
        String androidId = Settings.Secure.getString(resolver, Settings.Secure.ANDROID_ID);

        if (androidId == null) {
            return "0000000000000000";
        }

        return androidId;
    }

    public void setState(@NonNull @Size(min = 1L, max = 1024L) String _name, Object _value) {
        MengineLog.logDebug(TAG, "setState: %s = %s"
            , _name
            , _value
        );

        m_states.put(_name, _value);

        List<MengineListenerApplication> applicationListeners = this.getApplicationListeners();

        synchronized (m_syncState) {
            for (MengineListenerApplication listener : applicationListeners) {
                if (listener.onAvailable(this) == false) {
                    continue;
                }

                listener.onAppState(this, m_states, _name, _value);
            }
        }
    }

    public Map<String, Object> getStates() {
        return m_states;
    }

    public List<MengineServiceInterface> getServices() {
        return m_services;
    }

    public List<MengineListenerApplication> getApplicationListeners() {
        return m_applicationListeners;
    }

    static protected String getServiceClassName(Class<?> _cls) {
        String name;

        try {
            Field SERVICE_NAME = _cls.getField("SERVICE_NAME");

            name = (String)SERVICE_NAME.get(null);
        } catch (final NoSuchFieldException ex) {
            MengineLog.logError(TAG, "[ERROR] service [%s] not found field SERVICE_NAME" );

            return null;
        } catch (IllegalAccessException ex) {
            MengineLog.logError(TAG, "[ERROR] service [%s] invalid field SERVICE_NAME" );

            return null;
        }

        if (name == null) {
            MengineLog.logError(TAG, "[ERROR] service [%s] invalid name" );

            return null;
        }

        if (name.length() > 23) {
            MengineLog.logError(TAG, "[ERROR] service [%s] invalid name: %s [length > 23]"
                , name
            );

            return null;
        }

        return name;
    }

    static protected boolean getServiceClassEmbedding(Class<?> _cls) {
        try {
            Field SERVICE_EMBEDDING = _cls.getField("SERVICE_EMBEDDING");

            if (SERVICE_EMBEDDING.getBoolean(null) == false) {
                return false;
            }
        } catch (final NoSuchFieldException e) {
            return false;
        } catch (final IllegalAccessException e) {
            return false;
        }

        return true;
    }

    public MengineService findService(String _name) {
        MengineService service = m_dictionaryServices.get(_name);

        return service;
    }

    @SuppressWarnings("unchecked")
    public <T> T getService(Class<T> _cls) {
        String name = MengineApplication.getServiceClassName(_cls);

        if (name == null) {
            return null;
        }

        MengineService service = this.findService(name);

        return (T)service;
    }

    protected boolean createService(String _type) {
        ClassLoader cl = MengineApplication.class.getClassLoader();

        if (cl == null) {
            MengineLog.logError(TAG, "invalid get class loader: %s"
                , _type
            );

            return false;
        }

        MengineService service = (MengineService)MengineUtils.newInstance(cl, TAG, _type, true);

        if (service == null) {
            MengineLog.logError(TAG, "invalid create instance service: %s"
                , _type
            );

            return false;
        }

        Class<?> cls = service.getClass();

        String name = MengineApplication.getServiceClassName(cls);

        if (name == null) {
            return false;
        }

        boolean embedding = MengineApplication.getServiceClassEmbedding(cls);

        service.onAppInitialize(this, name, embedding);

        for (MengineFragmentInterface fragment : m_fragments) {
            fragment.explainServiceListeners(service);
        }

        if (service instanceof MengineListenerApplication listener) {
            m_applicationListeners.add(listener);
        }

        m_services.add(service);
        m_dictionaryServices.put(name, service);

        MengineLog.logMessage(TAG, "create service: %s [%s]"
            , _type
            , name
        );

        return true;
    }

    private static String getProcessName(@NonNull Context _context) {
        String processName;

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            processName = Application.getProcessName();
        } else {
            processName = MengineUtils.getProcessNameBeforeVersionP(_context);
        }

        return processName;
    }

    private boolean isMainProcess() {
        String packageName = this.getPackageName();

        String processName = MengineApplication.getProcessName(this);

        if (processName == null) {
            return false;
        }

        if (Objects.equals(packageName, processName) == false) {
            return false;
        }

        return true;
    }

    public MengineParamTransparencyConsent getTransparencyConsent() {
        return m_transparencyConsent;
    }

    public boolean hasTransparencyConsentProvider() {
        for (MengineServiceInterface service : m_services) {
            if ((service instanceof MengineTransparencyConsentProviderInterface) == false) {
                continue;
            }

            MengineTransparencyConsentProviderInterface provider = (MengineTransparencyConsentProviderInterface)service;

            if (provider.isTransparencyConsentProvider() == true) {
                return true;
            }
        }

        return false;
    }

    private MengineParamTransparencyConsent createTransparencyConsent(@NonNull MengineParamTransparencyConsent.EConsentState _state) {
        MengineConsentFlowUserGeography previous = MenginePreferences.getPreferenceEnum("mengine.consent.user_geography", MengineConsentFlowUserGeography.class, MengineConsentFlowUserGeography.MengineConsentFlowUserGeography_Unknown);
        MengineParamTransparencyConsent consent = new MengineParamTransparencyConsent(this, _state, previous);
        MengineConsentFlowUserGeography geography = consent.getConsentFlowUserGeography();

        if (geography != previous) {
            MenginePreferences.setPreferenceEnum("mengine.consent.user_geography", geography);
        }

        return consent;
    }

    public void updateCachedTransparencyConsent(@NonNull MengineParamTransparencyConsent.EConsentState _state) {
        MengineParamTransparencyConsent current = m_transparencyConsent;

        if (current.isPending() == false) {
            return;
        }

        if (_state == MengineParamTransparencyConsent.EConsentState.NOT_REQUIRED && current.isEEA() == true) {
            _state = MengineParamTransparencyConsent.EConsentState.ADS_ONLY;
        }

        this.updateTransparencyConsent(_state);
    }

    public void updateTransparencyConsent(@NonNull MengineParamTransparencyConsent.EConsentState _state) {
        MengineParamTransparencyConsent consent = this.createTransparencyConsent(_state);
        m_transparencyConsent = consent;

        MengineFragmentTransparencyConsent.INSTANCE.transparencyConsent(consent);
    }

    public boolean isInvalidInitialize() {
        return m_invalidInitialize;
    }

    public Throwable getInvalidInitializeException() {
        return m_invalidInitializeException;
    }

    protected Object createNativeApplication() {
        MengineLog.logDebug(TAG, "[BEGIN] bootstrap native application");

        ApplicationInfo applicationInfo = this.getApplicationInfo();
        String nativeLibraryDir = applicationInfo.nativeLibraryDir;
        String options = this.getApplicationOptions();

        List<String> optionsList = MengineUtils.splitToList(options, " ");
        String[] optionsArgs = optionsList.toArray(new String[0]);

        Object nativeApplication = MengineNative.AndroidMain_bootstrap(nativeLibraryDir, optionsArgs);

        if (nativeApplication == null) {
            MengineAnalytics.buildEvent("mng_app_create_failed")
                .addParameterString("reason", "bootstrap failed")
                .logAndFlush();

            this.invalidInitialize(new MengineServiceInvalidInitializeException("bootstrap failed"), Map.of());

            return null;
        }

        MengineLog.logDebug(TAG, "[END] bootstrap native application");

        return nativeApplication;
    }

    protected void destroyNativeApplication() {
        if (m_nativeApplication == null) {
            return;
        }

        MengineLog.logDebug(TAG, "[BEGIN] destroy native application");

        MengineNative.AndroidMain_destroy(m_nativeApplication);
        m_nativeApplication = null;

        MengineLog.logDebug(TAG, "[END] destroy native application");
    }

    protected Object getNativeApplication() {
        return m_nativeApplication;
    }

    public void setUserId(String _userId) {
        if (Objects.equals(m_userId, _userId) == true) {
            return;
        }

        String old_userId = m_userId;

        m_userId = _userId;

        MenginePreferences.setPreferenceString("user_id", m_userId);

        MengineFragmentUser.INSTANCE.changeUserId(old_userId, _userId);
    }

    public String getUserId() {
        return m_userId;
    }

    public boolean quit() {
        if (m_main == null) {
            return false;
        }

        m_main.quit();

        return true;
    }

    public boolean isQuitRequested() {
        if (m_main == null) {
            return false;
        }

        return m_main.isQuitRequested();
    }

    public void removeUserData() {
        m_playTime = 0;
        m_playTimeStarted = -1;

        MenginePreferences.clearPreferences();

        MengineFragmentAttribution.INSTANCE.clearProject();
        MengineFragmentUser.INSTANCE.removeUserData();

        MengineNative.AndroidEnvironmentService_deleteCurrentAccount();
    }

    public void removeUserDataForAccountDeletion() {
        this.removeUserData();

        if (MenginePreferences.setPreferenceBooleanImmediately(PREFERENCE_ACCOUNT_DELETION_RESTART, true) == false) {
            MengineLog.logError(TAG, "failed to persist account deletion restart marker");
        }
    }

    public boolean hasAccountDeletionRestart() {
        return MenginePreferences.getPreferenceBoolean(PREFERENCE_ACCOUNT_DELETION_RESTART, false);
    }

    public void clearAccountDeletionRestart() {
        MenginePreferences.removePreference(PREFERENCE_ACCOUNT_DELETION_RESTART);
    }

    public void setExpectedProcessExit() {
        if (MenginePreferences.setPreferenceBooleanImmediately(PREFERENCE_EXPECTED_PROCESS_EXIT, true) == false) {
            MengineLog.logError(TAG, "failed to persist expected process exit marker");
        }
    }

    public void terminateProcess() {
        this.stopPlayTime();
        this.setExpectedProcessExit();

        System.exit(0);
    }

    public boolean consumeExpectedProcessExit() {
        if (MenginePreferences.getPreferenceBoolean(PREFERENCE_EXPECTED_PROCESS_EXIT, false) == false) {
            return false;
        }

        if (MenginePreferences.removePreferenceImmediately(PREFERENCE_EXPECTED_PROCESS_EXIT) == false) {
            MengineLog.logError(TAG, "failed to clear expected process exit marker");
        }

        return true;
    }

    public void setADID(String _adid) {
        if (m_transparencyConsent.getConsentAttribution() == false) {
            return;
        }

        if (Objects.equals(m_adid, _adid) == true) {
            return;
        }

        m_adid = Objects.requireNonNullElse(_adid, "");

        MenginePreferences.setPreferenceString("adid", m_adid);

        MengineFragmentAcquisition.INSTANCE.changeADID(m_adid);
    }

    public String getADID() {
        if (m_transparencyConsent.getConsentAttribution() == false) {
            return "";
        }

        return m_adid;
    }

    public void setAcquisitionCampaign(String _network, String _campaign) {
        if (m_transparencyConsent.getConsentAttribution() == false) {
            return;
        }

        if (Objects.equals(m_acquisitionNetwork, _network) == true && Objects.equals(m_acquisitionCampaign, _campaign) == true) {
            return;
        }

        m_acquisitionNetwork = Objects.requireNonNullElse(_network, "");
        m_acquisitionCampaign = Objects.requireNonNullElse(_campaign, "");

        MenginePreferences.setPreferenceString("acquisition_network", m_acquisitionNetwork);
        MenginePreferences.setPreferenceString("acquisition_campaign", m_acquisitionCampaign);

        MengineParamAcquisition acquisition = new MengineParamAcquisition();
        acquisition.ACQUISITION_NETWORK = m_acquisitionNetwork;
        acquisition.ACQUISITION_CAMPAIGN = m_acquisitionCampaign;

        MengineFragmentAcquisition.INSTANCE.changeAcquisition(acquisition);
    }

    public String getAcquisitionNetwork() {
        if (m_transparencyConsent.getConsentAttribution() == false) {
            return "";
        }

        return m_acquisitionNetwork;
    }

    public String getAcquisitionCampaign() {
        if (m_transparencyConsent.getConsentAttribution() == false) {
            return "";
        }

        return m_acquisitionCampaign;
    }

    public String getResourceName(@AnyRes int _resId) {
        Resources resources = this.getResources();

        String name = resources.getResourceEntryName(_resId);

        return name;
    }

    public boolean getResourceBoolean(@BoolRes int _resId) {
        Resources resources = this.getResources();

        boolean value = resources.getBoolean(_resId);

        return value;
    }

    public int getResourceInteger(@IntegerRes int _resId) {
        Resources resources = this.getResources();

        int value = resources.getInteger(_resId);

        return value;
    }

    public String getResourceString(@StringRes int _resId) {
        Resources resources = this.getResources();

        String value = resources.getString(_resId);

        return value;
    }

    @Override
    public void onCreate() {
        MengineLog.logDebug(TAG, "[BEGIN] onCreate");

        if (m_invalidInitialize == false) {
            List<MengineListenerApplication> applicationListeners = this.getApplicationListeners();

            for (MengineListenerApplication l : applicationListeners) {
                try {
                    if (l.onAvailable(this) == false) {
                        continue;
                    }

                    MengineLog.logDebug(TAG, "onAppInit service: %s"
                        , l.getServiceName()
                    );

                    l.onAppPreInit(this);
                } catch (final MengineServiceInvalidInitializeException e) {
                    this.invalidInitialize(e, Map.of("service", l.getServiceName()));

                    return;
                }
            }
        }

        super.onCreate();

        if (m_invalidInitialize == true) {
            MengineLog.logError(TAG, "[ERROR] invalid initialize application, skip onCreate");

            return;
        }

        boolean isMainProcess = this.isMainProcess();

        MengineLog.logDebug(TAG, "isMainProcess: %b"
            , isMainProcess
        );

        if (isMainProcess == true) {
            MenginePreferences.initialize(this, TAG);
        }

        MengineParamTransparencyConsent.EConsentState consentState = this.hasTransparencyConsentProvider() == true
            ? MengineParamTransparencyConsent.EConsentState.PENDING
            : MengineParamTransparencyConsent.EConsentState.NO_PROVIDER;
        m_transparencyConsent = this.createTransparencyConsent(consentState);

        List<MengineListenerApplication> applicationListeners = this.getApplicationListeners();

        if (isMainProcess == false) {
            for (MengineListenerApplication l : applicationListeners) {
                try {
                    if (l.onAvailable(this) == false) {
                        continue;
                    }

                    MengineLog.logDebug(TAG, "onAppInit service: %s isMainProcess: %b"
                        , l.getServiceName()
                        , isMainProcess
                    );

                    l.onAppInit(this, false);
                } catch (final MengineServiceInvalidInitializeException e) {
                    this.invalidInitialize(e, Map.of("service", l.getServiceName()));

                    return;
                }
            }

            return;
        }

        m_playTime = MenginePreferences.getPreferenceLong(PREFERENCE_PLAY_TIME, 0);

        if (BuildConfig.DEBUG == true) {
            String deviceInfo = MengineUtils.getPrintDeviceInfo();

            MengineLog.logMessage(TAG, deviceInfo);
        }

        if (BuildConfig.MENGINE_APP_ENABLE_STRICT_MODE == true) {
            StrictMode.setThreadPolicy(
                new StrictMode.ThreadPolicy.Builder()
                    .detectAll()
                    .penaltyLog()
                    .build());

            StrictMode.setVmPolicy(
                new StrictMode.VmPolicy.Builder()
                    .detectAll()
                    .penaltyLog()
                    .build());
        }

        for (MengineListenerApplication l : applicationListeners) {
            try {
                if (l.onAvailable(this) == false) {
                    continue;
                }

                MengineLog.logDebug(TAG, "onAppInit service: %s isMainProcess: %b"
                    , l.getServiceName()
                    , isMainProcess
                );

                l.onAppInit(this, true);
            } catch (final MengineServiceInvalidInitializeException e) {
                this.invalidInitialize(e, Map.of("service", l.getServiceName()));

                return;
            }
        }

        long currentTimestamp = MengineUtils.getTimestamp();

        this.setState("application.init", "started");

        this.setState("application.init", "load_preferences");

        long MENGINE_APPLICATION_SAVE_VERSION = 1L;

        long saveVersion = MenginePreferences.getPreferenceLong("save_version", MENGINE_APPLICATION_SAVE_VERSION);
        String old_installId = MenginePreferences.getPreferenceString("install_id", null); //Deprecated
        String installId = MenginePreferences.getPreferenceString("install_id", old_installId);
        long installTimestamp = MenginePreferences.getPreferenceLong("install_timestamp", -1);
        String installVersion = MenginePreferences.getPreferenceString("install_version", null);
        long installRND = MenginePreferences.getPreferenceLong("install_rnd", -1);
        long sessionIndex = MenginePreferences.getPreferenceLong("session_index", 0);
        long sessionTimestamp = MenginePreferences.getPreferenceLong("session_timestamp", -1);

        String old_userId = MenginePreferences.getPreferenceString("session_id", null); //Deprecated
        String userId = MenginePreferences.getPreferenceString("user_id", old_userId);

        String adid = MenginePreferences.getPreferenceString("adid", "");
        String acquisitionNetwork = MenginePreferences.getPreferenceString("acquisition_network", "");
        String acquisitionCampaign = MenginePreferences.getPreferenceString("acquisition_campaign", "");

        MengineBundle preferences = new MengineBundle();

        preferences.putLong("save_version", MENGINE_APPLICATION_SAVE_VERSION);

        if (installId == null) {
            installId = (BuildConfig.DEBUG == true ? "MDID" : "MRID") + MengineUtils.getSecureRandomHexString(32).toUpperCase(Locale.US);
            installTimestamp = MengineUtils.getTimestamp();
            installVersion = this.getVersionName();

            preferences.putString("install_id", installId);
            preferences.putLong("install_timestamp", installTimestamp);
            preferences.putString("install_version", installVersion);

            installRND = MengineUtils.getSecureRandomNumber();

            preferences.putLong("install_rnd", installRND);
        }

        boolean mengine_session_use_install_id = this.getResourceBoolean(R.bool.mengine_session_use_install_id);

        if (userId == null && mengine_session_use_install_id == true) {
            userId = installId;

            preferences.putString("user_id", userId);
        }

        preferences.putLong("session_index", sessionIndex + 1);
        preferences.putLong("session_timestamp", currentTimestamp);

        MenginePreferences.setPreferences(preferences);

        m_saveVersion = saveVersion;
        m_installId = installId;
        m_installTimestamp = installTimestamp;
        m_installVersion = installVersion;
        m_installRND = installRND;
        m_sessionIndex = sessionIndex;
        m_sessionTimestamp = currentTimestamp;
        m_sessionRND = MengineUtils.getSecureRandomNumber();
        m_sessionId = MengineUtils.getSecureRandomHexString(32);

        long sessionGap = 0;
        if (sessionTimestamp != -1) {
            sessionGap = MengineUtils.getTimestampOffsetSeconds(currentTimestamp, sessionTimestamp);
        }

        Calendar sessionDate = new GregorianCalendar(TimeZone.getTimeZone("UTC"), Locale.ROOT);
        sessionDate.setTimeInMillis(currentTimestamp);

        m_sessionDate = sessionDate;
        m_sessionGap = sessionGap;

        m_userId = userId;

        m_adid = adid;
        m_acquisitionNetwork = acquisitionNetwork;
        m_acquisitionCampaign = acquisitionCampaign;

        MengineStatistic.load(this);

        boolean is_publish = this.isBuildPublish();

        MengineAnalytics.addContextParameterBoolean("is_publish", is_publish);
        MengineAnalytics.addContextParameterBoolean("is_debug", BuildConfig.DEBUG);
        MengineAnalytics.addContextParameterString("install_id", m_installId);
        MengineAnalytics.addContextParameterLong("install_timestamp", m_installTimestamp);
        MengineAnalytics.addContextParameterString("install_version", m_installVersion);
        MengineAnalytics.addContextParameterLong("install_rnd", m_installRND);
        MengineAnalytics.addContextParameterLong("session_index", m_sessionIndex);
        MengineAnalytics.addContextParameterLong("session_timestamp", m_sessionTimestamp);
        MengineAnalytics.addContextParameterLong("session_rnd", m_sessionRND);
        MengineAnalytics.addContextParameterString("session_id", m_sessionId);
        MengineAnalytics.addContextGetterParameterString("adid", this::getADID);
        MengineAnalytics.addContextGetterParameterString("acquisition_network", this::getAcquisitionNetwork);
        MengineAnalytics.addContextGetterParameterString("acquisition_campaign", this::getAcquisitionCampaign);

        MengineAnalytics.addContextGetterParameterBoolean("network_available", () -> {
            boolean networkAvailable = MengineNetwork.isNetworkAvailable();

            return networkAvailable;
        });

        MengineAnalytics.addContextGetterParameterBoolean("network_unmetered", () -> {
            boolean networkUnmetered = MengineNetwork.isNetworkUnmetered();

            return networkUnmetered;
        });

        MengineAnalytics.addContextGetterParameterLong("network_transport", () -> {
            MengineNetworkTransport networkTransport = MengineNetwork.getNetworkTransport();

            if (networkTransport == MengineNetworkTransport.NETWORKTRANSPORT_CELLULAR) {
                return 1L;
            }

            if (networkTransport == MengineNetworkTransport.NETWORKTRANSPORT_WIFI) {
                return 2L;
            }

            if (networkTransport == MengineNetworkTransport.NETWORKTRANSPORT_BLUETOOTH) {
                return 3L;
            }

            if (networkTransport == MengineNetworkTransport.NETWORKTRANSPORT_ETHERNET) {
                return 4L;
            }

            if (networkTransport == MengineNetworkTransport.NETWORKTRANSPORT_VPN) {
                return 5L;
            }

            if (networkTransport == MengineNetworkTransport.NETWORKTRANSPORT_WIFI_AWARE) {
                return 6L;
            }

            if (networkTransport == MengineNetworkTransport.NETWORKTRANSPORT_LOWPAN) {
                return 7L;
            }

            if (networkTransport == MengineNetworkTransport.NETWORKTRANSPORT_USB) {
                return 8L;
            }

            if (networkTransport == MengineNetworkTransport.NETWORKTRANSPORT_THREAD) {
                return 9L;
            }

            if (networkTransport == MengineNetworkTransport.NETWORKTRANSPORT_SATELLITE) {
                return 10L;
            }

            return -1L;
        });

        this.setState("application.init", "get_android_id");

        if (this.getResourceBoolean(R.bool.mengine_secure_allow_android_id) == true) {
            m_androidId = this.getSecureAndroidId();
        } else {
            m_androidId = "0000000000000000";
        }

        ClassLoader cl = MengineApplication.class.getClassLoader();

        MengineNative.AndroidEnv_setMengineAndroidClassLoaderJNI(cl);

        this.setState("application.init", "services_prepare");

        for (MengineListenerApplication l : applicationListeners) {
            try {
                if (l.onAvailable(this) == false) {
                    continue;
                }

                long service_timestamp = MengineUtils.getTimestamp();

                l.onAppPrepare(this);

                MengineLog.logDebug(TAG, "onAppPrepare service: %s time: %d"
                    , l.getServiceName()
                    , MengineUtils.getTimestamp() - service_timestamp
                );
            } catch (final MengineServiceInvalidInitializeException e) {
                MengineAnalytics.buildEvent("mng_app_create_failed")
                    .addParameterException("exception", e)
                    .logAndFlush();

                this.invalidInitialize(e, Map.of("service", l.getServiceName()));

                return;
            }
        }

        this.setState("application.init", "services_load");

        this.onServicesLoad();

        this.setState("application.init", "services_create");

        for (MengineListenerApplication l : applicationListeners) {
            try {
                if (l.onAvailable(this) == false) {
                    continue;
                }

                String serviceName = l.getServiceName();

                long service_timestamp = MengineUtils.getTimestamp();

                l.onAppCreate(this);

                MengineLog.logInfo(TAG, "onAppCreate service: %s time: %d"
                    , serviceName
                    , MengineUtils.getTimestamp() - service_timestamp
                );
            } catch (final MengineServiceInvalidInitializeException e) {
                MengineAnalytics.buildEvent("mng_app_create_failed")
                    .addParameterException("exception", e)
                    .logAndFlush();

                this.invalidInitialize(e, Map.of("service", l.getServiceName()));

                return;
            }
        }

        this.setState("application.init", "services_post");

        for (MengineListenerApplication l : applicationListeners) {
            try {
                if (l.onAvailable(this) == false) {
                    continue;
                }

                String serviceName = l.getServiceName();

                long service_timestamp = MengineUtils.getTimestamp();

                l.onAppPost(this);

                MengineLog.logInfo(TAG, "onAppPost service: %s time: %d"
                    , serviceName
                    , MengineUtils.getTimestamp() - service_timestamp
                );
            } catch (final MengineServiceInvalidInitializeException e) {
                MengineAnalytics.buildEvent("mng_app_create_failed")
                    .addParameterException("exception", e)
                    .logAndFlush();

                this.invalidInitialize(e, Map.of("service", l.getServiceName()));

                return;
            }
        }

        this.setState("application.init", "native_app_create");

        Object nativeApplication = this.createNativeApplication();

        if (nativeApplication == null) {
            return;
        }

        m_nativeApplication = nativeApplication;

        for (MengineServiceInterface p : m_services) {
            if (p.onAvailable(this) == false) {
                continue;
            }

            if (p.isEmbedding() == false) {
                continue;
            }

            String name = p.getEmbeddingName();

            MengineNative.AndroidKernelService_addPlugin(name, p);
        }

        MengineNative.AndroidKernelService_addPlugin("Application", this);

        this.setState("application.init", "native_app_run");

        m_main = new MengineMain(m_nativeApplication);

        if (BuildConfig.MENGINE_RUNTIME_WEBVIEW == true) {
            MengineMain.runLatch();
        }

        m_main.start();

        this.setState("application.init", "completed");

        MengineLog.logDebug(TAG, "[END] onCreate time: %d", MengineUtils.getTimestamp() - currentTimestamp);
    }

    public void onServicesLoad() {
        MengineLog.logDebug(TAG, "[BEGIN] onServicesLoad");

        List<MengineServiceInterface> services = this.getServices();

        for (MengineServiceInterface s : services) {
            if (s.onAvailable(this) == false) {
                continue;
            }

            String serviceName = s.getServiceName();

            MengineBundle bundle = MenginePreferences.getPreferenceBundle("service." + serviceName, null);

            if (bundle == null) {
                continue;
            }

            MengineLog.logInfo(TAG, "onLoad service: %s bundle: %s"
                , serviceName
                , bundle
            );

            s.onLoad(this, bundle);
        }

        MengineLog.logDebug(TAG, "[END] onServicesLoad");
    }

    public void onServicesSave() {
        MengineLog.logDebug(TAG, "[BEGIN] onServicesSave");

        List<MengineServiceInterface> services = this.getServices();

        for (MengineServiceInterface s : services) {
            if (s.onAvailable(this) == false) {
                continue;
            }

            String serviceName = s.getServiceName();

            MengineBundle bundle;

            try {
                bundle = s.onSave(this);
            } catch (final Exception e) {
                MengineLog.logError(TAG, "onSave service: %s exception: %s"
                    , serviceName
                    , e.getMessage()
                );

                continue;
            }

            if (bundle == null) {
                continue;
            }

            this.forceSaveService(s, bundle);
        }

        MengineLog.logDebug(TAG, "[END] onServicesSave");
    }

    public void forceSaveService(@NonNull MengineServiceInterface _s, MengineBundle _bundle) {
        String serviceName = _s.getServiceName();

        if (BuildConfig.DEBUG == true) {
            if (_bundle.containsKey("version") == false) {
                MengineLog.logFatal(TAG, "onSave service: %s missing version"
                    , serviceName
                );

                return;
            }
        }

        MengineLog.logInfo(TAG, "onSave service: %s bundle: %s"
            , serviceName
            , _bundle
        );

        MenginePreferences.setPreferenceBundle("service." + serviceName, _bundle);
    }

    @Override
    public void onTerminate() {
        MengineLog.logDebug(TAG, "[BEGIN] onTerminate");

        this.stopPlayTime();
        this.onServicesSave();

        List<MengineListenerApplication> applicationListeners = this.getApplicationListeners();

        for (MengineListenerApplication l : applicationListeners) {
            if (l.onAvailable(this) == false) {
                continue;
            }

            l.onAppTerminate(this);
        }

        MenginePlatformEventQueue.pushQuitEvent();

        if (m_main != null) {
            m_main.stop();
            m_main = null;
        }

        for (MengineServiceInterface p : m_services) {
            if (p.onAvailable(this) == false) {
                continue;
            }

            if (p.isEmbedding() == false) {
                continue;
            }

            String name = p.getEmbeddingName();

            MengineNative.AndroidKernelService_removePlugin(name);
        }

        for (MengineServiceInterface service : m_services) {
            service.onAppFinalize(this);
        }

        MengineNative.AndroidKernelService_removePlugin("Application");

        this.destroyNativeApplication();

        MengineNative.AndroidEnv_removeMengineAndroidClassLoaderJNI();

        MengineLog.logDebug(TAG, "[END] onTerminate");

        super.onTerminate();
    }

    @Override
    public void attachBaseContext(Context _base) {
        super.attachBaseContext(_base);

        MengineLog.logDebug(TAG, "[BEGIN] attachBaseContext");

        List<MengineListenerApplication> applicationListeners = this.getApplicationListeners();

        for (MengineListenerApplication l : applicationListeners) {
            l.onAppAttachBaseContext(this, _base);
        }

        MengineLog.logDebug(TAG, "[END] attachBaseContext");
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration _newConfig) {
        super.onConfigurationChanged(_newConfig);

        MengineLog.logDebug(TAG, "[BEGIN] onConfigurationChanged config: %s"
            , _newConfig.toString()
        );

        List<MengineListenerApplication> applicationListeners = this.getApplicationListeners();

        for (MengineListenerApplication l : applicationListeners) {
            if (l.onAvailable(this) == false) {
                continue;
            }

            l.onAppConfigurationChanged(this, _newConfig);
        }

        MengineLog.logDebug(TAG, "[END] onConfigurationChanged");
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();

        MengineLog.logDebug(TAG, "[BEGIN] onLowMemory");

        List<MengineListenerApplication> applicationListeners = this.getApplicationListeners();

        for (MengineListenerApplication l : applicationListeners) {
            if (l.onAvailable(this) == false) {
                continue;
            }

            l.onAppLowMemory(this);
        }

        this.setState("activity.low_memory", true);

        if (BuildConfig.MENGINE_RUNTIME_NATIVE == true) {
            MenginePlatformEventQueue.pushLowMemoryEvent();
        }

        MengineLog.logDebug(TAG, "[END] onLowMemory");
    }

    @Override
    public void onTrimMemory(int _level) {
        super.onTrimMemory(_level);

        MengineLog.logDebug(TAG, "[BEGIN] onTrimMemory level: %d", _level);

        List<MengineListenerApplication> applicationListeners = this.getApplicationListeners();

        for (MengineListenerApplication l : applicationListeners) {
            if (l.onAvailable(this) == false) {
                continue;
            }

            l.onAppTrimMemory(this, _level);
        }

        this.setState("activity.trim_memory", _level);

        if (BuildConfig.MENGINE_RUNTIME_NATIVE == true) {
            MenginePlatformEventQueue.pushTrimMemoryEvent(_level);
        }

        MengineLog.logDebug(TAG, "[END] onTrimMemory");
    }

    public void activateSemaphore(String _name) {
        this.activateSemaphore(_name, null);
    }

    public void activateSemaphore(String _name, Object _value) {
        MengineLog.logInfo(TAG, "activateSemaphore semaphore: %s"
            , _name
        );

        this.setState("native.semaphore", _name);

        synchronized (m_syncronizationSemaphores) {
            MengineSemaphore semaphore = m_semaphores.get(_name);

            if (semaphore == null) {
                semaphore = new MengineSemaphore(true, _value);

                m_semaphores.put(_name, semaphore);

                return;
            }

            if (semaphore.isActivated() == true) {
                return;
            }

            semaphore.activate(_value);
        }

        MengineNative.AndroidKernelService_activateSemaphore(_name, _value);
    }

    public void deactivateSemaphore(String _name) {
        MengineLog.logInfo(TAG, "deactivateSemaphore semaphore: %s"
            , _name
        );

        synchronized (m_syncronizationSemaphores) {
            m_semaphores.remove(_name);
        }
    }

    public MengineSemaphore waitSemaphore(String _name) {
        synchronized (m_syncronizationSemaphores) {
            MengineSemaphore semaphore = m_semaphores.get(_name);

            if (semaphore == null) {
                semaphore = new MengineSemaphore(false, null);

                m_semaphores.put(_name, semaphore);

                return null;
            }

            if (semaphore.isActivated() == false) {
                return null;
            }

            return semaphore;
        }
    }

    public void invalidInitialize(@NonNull MengineServiceInvalidInitializeException _e, @NonNull Map<String, Object> _attributes) {
        MengineLog.logException(TAG, _e, _attributes);

        m_invalidInitialize = true;
        m_invalidInitializeException = _e;
    }
}
