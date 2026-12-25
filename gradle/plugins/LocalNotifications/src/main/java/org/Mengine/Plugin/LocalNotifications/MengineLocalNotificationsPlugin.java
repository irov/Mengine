package org.Mengine.Plugin.LocalNotifications;

import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineFragmentEngine;
import org.Mengine.Base.MengineListenerActivity;
import org.Mengine.Base.MengineListenerApplication;
import org.Mengine.Base.MengineListenerEngine;
import org.Mengine.Base.MengineListenerRemoteConfig;
import org.Mengine.Base.MengineUtils;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParserException;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.graphics.Color;
import android.os.Build;
import android.os.PersistableBundle;
import android.os.Bundle;
import android.service.notification.StatusBarNotification;

import java.io.IOException;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalTime;
import java.time.MonthDay;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;

public class MengineLocalNotificationsPlugin extends MengineService implements MengineListenerActivity, MengineListenerApplication, MengineListenerEngine, MengineListenerRemoteConfig {
    public static final String SERVICE_NAME = "LNotifications";
    public static final boolean SERVICE_EMBEDDING = true;

    private static final String CHANNEL_ID = "mengine_channel_id";
    private static final CharSequence CHANNEL_NAME = "Mengine Channel";
    static final String NOTIFICATION_TAG = "mengine_local_notification";
    private static final String PREFERENCES_NAME = "mengine.local_notifications";
    private static final String PREFERENCES_SCHEDULED_ALARM_IDS = "scheduled_alarm_ids";
    private static final String REMOTE_CONFIG_NAME = "local_notifications";
    private static final String RESOURCE_REQUEST_LAUNCH = "mengine_local_notifications_request_launch";
    private static final String RESOURCE_REQUEST_TIME = "mengine_local_notifications_request_time";

    static class LocalNotificationDesc {
        public int id;
        public String name;
        public String title;
        public String content;
        public long delay;
        public int month;
        public int day;
        public int hour;
        public int minute;
        public boolean script;
        public boolean yearly;
        public Set<String> languages;
    }

    private static class ScheduledNotification {
        public final LocalNotificationDesc notification;
        public final long delay;

        ScheduledNotification(LocalNotificationDesc _notification, long _delay) {
            this.notification = _notification;
            this.delay = _delay;
        }
    }

    private long m_launchCount;
    private long m_requestLaunch;
    private long m_requestTime;

    private List<LocalNotificationDesc> m_internalLocalNotifications = new ArrayList<>();
    private final Set<Integer> m_scheduledAlarmNotificationIds = new HashSet<>();
    private final Map<String, Long> m_notificationTimes = new HashMap<>();

    private boolean m_notificationPermissionGranted = false;
    private boolean m_notificationPermissionRequested = false;

    @Override
    public void onAppCreate(@NonNull MengineApplication _application) {
        m_launchCount = _application.getSessionIndex() + 1;

        m_requestLaunch = MengineLocalNotificationsPlugin.getPermissionResource(_application, RESOURCE_REQUEST_LAUNCH, 1);
        m_requestTime = MengineLocalNotificationsPlugin.getPermissionResource(_application, RESOURCE_REQUEST_TIME, 0);
    }

    @Override
    public void onMengineRemoteConfigFetch(@NonNull MengineApplication _application, boolean _updated, @NonNull Map<String, JSONObject> _configs, @NonNull Map<String, Integer> _ids) {
        JSONObject config = _configs.get(REMOTE_CONFIG_NAME);

        if (config == null) {
            return;
        }

        m_requestLaunch = config.optLong("offset_session");
        m_requestTime = config.optLong("offset_time");
    }

    @Override
    public void onCreate(@NonNull MengineActivity _activity, Bundle _savedInstanceState) {
        if (MengineLocalNotificationsPlugin.hasPostNotificationsPermission(_activity) == false) {
            return;
        }

        this.startLocalNotifications(_activity);
    }

    @Override
    public void onResume(@NonNull MengineActivity _activity) {
        if (org.Mengine.Base.BuildConfig.MENGINE_RUNTIME_NATIVE == true) {
            if (MengineFragmentEngine.INSTANCE.isMenginePlatformRun() == false) {
                return;
            }
        }

        this.requestNotificationPermission(_activity);
    }

    @Override
    public void onMenginePlatformRun(@NonNull MengineApplication _application) {
        MengineUtils.performOnMainThread(() -> {
            MengineActivity activity = this.getMengineActivity();

            if (activity == null) {
                return;
            }

            MengineActivity.ELifecycleState lifecycleState = activity.getLifecycleState();

            if (lifecycleState != MengineActivity.ELifecycleState.ACTIVITY_RESUME) {
                return;
            }

            this.requestNotificationPermission(activity);
        });
    }

    private void requestNotificationPermission(@NonNull MengineActivity _activity) {
        if (m_notificationPermissionGranted == true) {
            return;
        }

        if (MengineLocalNotificationsPlugin.hasPostNotificationsPermission(_activity) == true) {
            this.startLocalNotifications(_activity);

            return;
        }

        if (m_notificationPermissionRequested == true) {
            return;
        }

        long requestLaunch = m_requestLaunch;
        long requestTime = m_requestTime;

        if (requestLaunch <= 0) {
            this.logInfo("notification permission is not requested on launch");

            return;
        }

        if (m_launchCount < requestLaunch) {
            this.logInfo("notification permission is requested from launch %d, current launch %d"
                , requestLaunch
                , m_launchCount
            );

            return;
        }

        if (requestTime > 0) {
            MengineApplication application = this.getMengineApplication();
            long playTime = application.getPlayTime();
            long playedSeconds = TimeUnit.MILLISECONDS.toSeconds(playTime);

            if (playedSeconds < requestTime) {
                this.logInfo("notification permission requires %d seconds of play time, got %d"
                    , requestTime
                    , playedSeconds
                );

                return;
            }
        }

        m_notificationPermissionRequested = true;

        _activity.checkPermissionPostNotifications(() -> {
                this.startLocalNotifications(_activity);
            }
            , () -> {}
        );
    }

    private static int getPermissionResource(@NonNull Context _context, @NonNull String _name, int _defaultValue) {
        Resources resources = _context.getResources();
        String packageName = _context.getPackageName();
        int id = resources.getIdentifier(_name, "integer", packageName);

        if (id == 0) {
            return _defaultValue;
        }

        int value = resources.getInteger(id);

        return value;
    }

    private static boolean hasPostNotificationsPermission(@NonNull Context _context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true;
        }

        if (ContextCompat.checkSelfPermission(_context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return false;
        }

        return true;
    }

    @Override
    public void onStart(@NonNull MengineActivity _activity) {
        if (m_notificationPermissionGranted == false) {
            return;
        }

        this.cancelAll();
    }

    @Override
    public void onStop(@NonNull MengineActivity _activity) {
        if (m_notificationPermissionGranted == false) {
            return;
        }

        if (MengineUtils.isAppInForeground(_activity) == true) {
            return;
        }

        this.scheduleNotifications();
    }

    private List<ScheduledNotification> makeScheduledNotifications() {
        Locale locale = Locale.getDefault();
        String language = locale.getLanguage();
        long now = MengineUtils.getTimestamp();
        List<ScheduledNotification> notifications = new ArrayList<>();

        for (LocalNotificationDesc desc : m_internalLocalNotifications) {
            if (desc.languages != null) {
                if (desc.languages.contains(language) == false) {
                    continue;
                }
            }

            long delay = this.calculateNotificationDelay(desc, now);

            if (delay <= 0) {
                continue;
            }

            ScheduledNotification notification = new ScheduledNotification(desc, delay);
            notifications.add(notification);
        }

        notifications.sort((_left, _right) -> {
            int order = Long.compare(_left.delay, _right.delay);

            if (order != 0) {
                return order;
            }

            int identifierOrder = Integer.compare(_left.notification.id, _right.notification.id);

            return identifierOrder;
        });

        return notifications;
    }

    public void queueNotifications(int _intervalSeconds) {
        if (_intervalSeconds <= 0) {
            return;
        }

        List<ScheduledNotification> notifications = this.makeScheduledNotifications();
        long intervalMillis = TimeUnit.SECONDS.toMillis(_intervalSeconds);
        long index = 0;

        for (ScheduledNotification notification : notifications) {
            ++index;
            long delayMillis = index * intervalMillis;
            String name = notification.notification.name;
            this.setNotificationDelayMillis(name, delayMillis);
        }

        this.scheduleNotifications();
    }

    private void scheduleNotifications() {
        if (m_notificationPermissionGranted == false) {
            return;
        }

        List<ScheduledNotification> notifications = this.makeScheduledNotifications();

        for (ScheduledNotification notification : notifications) {
            LocalNotificationDesc desc = notification.notification;
            long delay = notification.delay;
            PersistableBundle bundle = MengineLocalNotificationsJobService.notificationBundle(desc.id, desc.title, desc.content);

            boolean overridden;
            synchronized (m_notificationTimes) {
                overridden = m_notificationTimes.containsKey(desc.name);
            }

            if (desc.yearly == true) {
                if (overridden == false) {
                    bundle.putInt(MengineLocalNotificationsConstants.KEY_MONTH, desc.month);
                    bundle.putInt(MengineLocalNotificationsConstants.KEY_DAY, desc.day);
                    bundle.putInt(MengineLocalNotificationsConstants.KEY_HOUR, desc.hour);
                    bundle.putInt(MengineLocalNotificationsConstants.KEY_MINUTE, desc.minute);
                }
            }

            this.scheduleJobNotification(delay, bundle);
        }
    }

    private static boolean isValidNotificationDate(int _month, int _day, int _hour, int _minute) {
        try {
            MonthDay.of(_month, _day);
            LocalTime.of(_hour, _minute);
        } catch (final DateTimeException e) {
            return false;
        }

        return true;
    }

    private long calculateNotificationDelay(@NonNull LocalNotificationDesc _desc, long _now) {
        synchronized (m_notificationTimes) {
            Long notificationTime = m_notificationTimes.get(_desc.name);

            if (notificationTime != null) {
                long delay = notificationTime - _now;

                if (delay > 0) {
                    return delay;
                }

                m_notificationTimes.remove(_desc.name);
            }
        }

        if (_desc.script == true) {
            return 0;
        }

        if (_desc.month > 0) {
            long delay = MengineLocalNotificationsPlugin.calculateCalendarDelay(_desc.month, _desc.day, _desc.hour, _desc.minute, _now);

            return delay;
        }

        return _desc.delay;
    }

    static long calculateCalendarDelay(int _month, int _day, int _hour, int _minute, long _now) {
        MonthDay monthDay = MonthDay.of(_month, _day);
        ZoneId zone = ZoneId.systemDefault();
        Instant nowInstant = Instant.ofEpochMilli(_now);
        ZonedDateTime nowDate = nowInstant.atZone(zone);
        int year = nowDate.getYear();

        for (;; ++year) {
            if (monthDay.isValidYear(year) == false) {
                continue;
            }

            ZonedDateTime triggerDate = ZonedDateTime.of(year, _month, _day, _hour, _minute, 0, 0, zone);
            triggerDate = triggerDate.withLaterOffsetAtOverlap();

            Instant triggerInstant = triggerDate.toInstant();
            long triggerTime = triggerInstant.toEpochMilli();

            if (triggerTime <= _now) {
                continue;
            }

            long delay = triggerTime - _now;

            return delay;
        }
    }

    public void setNotificationDelay(String _name, int _delaySeconds) {
        this.logInfo("setNotificationDelay name: %s delay: %d"
            , _name
            , _delaySeconds
        );

        long delayMillis = _delaySeconds * 1000L;

        this.setNotificationDelayMillis(_name, delayMillis);
    }

    public void setNotificationDelay(String _name, float _delaySeconds) {
        this.logInfo("setNotificationDelay name: %s delay: %f"
            , _name
            , _delaySeconds
        );

        long delayMillis = (long)(_delaySeconds * 1000.0);

        this.setNotificationDelayMillis(_name, delayMillis);
    }

    private void setNotificationDelayMillis(String _name, long _delayMillis) {
        synchronized (m_notificationTimes) {
            if (_delayMillis <= 0) {
                m_notificationTimes.remove(_name);

                return;
            }

            long time = MengineUtils.getTimestamp() + _delayMillis;

            m_notificationTimes.put(_name, time);
        }
    }

    public void requestPermission() {
        this.logInfo("requestPermission");

        MengineUtils.performOnMainThread(() -> {
            MengineActivity activity = this.getMengineActivity();

            if (activity == null) {
                this.logWarning("requestPermission invalid activity");

                this.nativeCall("onLocalNotificationsPermission", false);

                return;
            }

            m_notificationPermissionRequested = true;

            activity.checkPermissionPostNotifications(() -> {
                    if (m_notificationPermissionGranted == false) {
                        this.startLocalNotifications(activity);
                    }

                    this.nativeCall("onLocalNotificationsPermission", true);
                }
                , () -> {
                    this.nativeCall("onLocalNotificationsPermission", false);
                }
            );
        });
    }

    @Override
    public void onNewIntent(@NonNull MengineActivity _activity, Intent _intent) {
        if (m_notificationPermissionGranted == false) {
            return;
        }

        if (_intent.hasExtra(MengineLocalNotificationsPublisher.NOTIFICATION_ID) == false) {
            return;
        }

        int id = _intent.getIntExtra(MengineLocalNotificationsPublisher.NOTIFICATION_ID, 0);

        this.logInfo("onNewIntent has notification: %d"
            , id
        );

        this.nativeCall("onLocalNotificationsPress", id);
    }

    public void scheduleJobServiceNotification(int _id, String _title, String _content, long _delay) {
        this.logInfo("scheduleJobServiceNotification id: %d title: %s content: %s delay: %d"
            , _id
            , _title
            , _content
            , _delay
        );

        if (m_notificationPermissionGranted == false) {
            return;
        }

        PersistableBundle bundle = MengineLocalNotificationsJobService.notificationBundle(_id, _title, _content);

        this.scheduleJobNotification(_delay, bundle);
    }

    public void scheduleNotification(Notification _notification, int _id, long _delay) {
        this.logInfo("scheduleNotification id: %d delay: %d"
            , _id
            , _delay
        );

        if (m_notificationPermissionGranted == false) {
            return;
        }

        MengineActivity activity = this.getMengineActivity();

        if (activity == null) {
            this.logWarning("scheduleNotification invalid activity");

            return;
        }
        
        PendingIntent pendingIntent = this.makePublisherPendingIntent(activity, _id, _notification, PendingIntent.FLAG_UPDATE_CURRENT);

        AlarmManager alarmManager = activity.getSystemService(AlarmManager.class);

        if (alarmManager == null) {
            return;
        }

        long futureInMillis = MengineUtils.getBootTimestamp() + _delay;

        alarmManager.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, futureInMillis, pendingIntent);

        m_scheduledAlarmNotificationIds.add(_id);
        this.saveScheduledAlarmNotificationIds(activity);
    }

    public void instantlyPresentNotification(Notification _notification, int _id) {
        this.logInfo("instantlyPresentNotification id: %d"
            , _id
        );

        if (m_notificationPermissionGranted == false) {
            return;
        }

        MengineActivity activity = this.getMengineActivity();

        if (activity == null) {
            this.logWarning("instantlyPresentNotification invalid activity");

            return;
        }
        
        NotificationManager notificationManager = activity.getSystemService(NotificationManager.class);

        if (notificationManager == null) {
            return;
        }

        notificationManager.notify(NOTIFICATION_TAG, _id, _notification);
    }
    
    public void startLocalNotifications(MengineActivity _activity) {
        this.loadScheduledAlarmNotificationIds(_activity);
        this.cancelAll();

        m_notificationPermissionGranted = true;

        NotificationManager notificationManager = _activity.getSystemService(NotificationManager.class);

        if (notificationManager == null) {
            return;
        }

        int importance = NotificationManager.IMPORTANCE_HIGH;
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID, CHANNEL_NAME, importance);
        channel.enableLights(true);
        channel.setLightColor(Color.RED);
        channel.enableVibration(true);
        channel.setVibrationPattern(new long[]{1000, 2000});
        notificationManager.createNotificationChannel(channel);

        Intent intent = _activity.getIntent();

        if (intent.hasExtra(MengineLocalNotificationsPublisher.NOTIFICATION_ID)) {
            int id = intent.getIntExtra(MengineLocalNotificationsPublisher.NOTIFICATION_ID, 0);

            this.logInfo("start with notification: %d"
                , id
            );

            this.nativeCall("onLocalNotificationsPress", id);
        }

        this.parseInternalLocalNotifications(_activity);
    }
    
    public void cancelAll() {
        this.logInfo("cancelAll");

        MengineActivity activity = this.getMengineActivity();

        if (activity == null) {
            this.logWarning("cancelAll invalid activity");

            return;
        }

        NotificationManager notificationManager = activity.getSystemService(NotificationManager.class);

        if (notificationManager != null) {
            StatusBarNotification[] notifications = notificationManager.getActiveNotifications();
            for (StatusBarNotification notification : notifications) {
                String notificationTag = notification.getTag();

                if (Objects.equals(notificationTag, NOTIFICATION_TAG) == false) {
                    continue;
                }

                notificationManager.cancel(NOTIFICATION_TAG, notification.getId());
            }
        }

        AlarmManager alarmManager = activity.getSystemService(AlarmManager.class);

        if (alarmManager != null) {
            for (int id : m_scheduledAlarmNotificationIds) {
                PendingIntent pendingIntent = this.makePublisherPendingIntent(activity, id, null, PendingIntent.FLAG_NO_CREATE);

                if (pendingIntent != null) {
                    alarmManager.cancel(pendingIntent);
                    pendingIntent.cancel();
                }
            }
        }

        m_scheduledAlarmNotificationIds.clear();
        this.saveScheduledAlarmNotificationIds(activity);

        JobScheduler jobScheduler = activity.getSystemService(JobScheduler.class);

        if (jobScheduler != null) {
            ComponentName localNotificationsJobService = new ComponentName(activity, MengineLocalNotificationsJobService.class);

            List<JobInfo> jobs = jobScheduler.getAllPendingJobs();
            for (JobInfo job : jobs) {
                ComponentName jobService = job.getService();

                if (Objects.equals(jobService, localNotificationsJobService) == false) {
                    continue;
                }

                jobScheduler.cancel(job.getId());
            }
        }
    }

    private void loadScheduledAlarmNotificationIds(@NonNull Context _context) {
        SharedPreferences preferences = _context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
        Set<String> ids = preferences.getStringSet(PREFERENCES_SCHEDULED_ALARM_IDS, Set.of());

        m_scheduledAlarmNotificationIds.clear();

        for (String id : ids) {
            try {
                m_scheduledAlarmNotificationIds.add(Integer.parseInt(id));
            } catch (final NumberFormatException e) {
                this.logWarning("invalid persisted alarm notification id: %s", id);
            }
        }
    }

    private void saveScheduledAlarmNotificationIds(@NonNull Context _context) {
        Set<String> ids = new HashSet<>();

        for (int id : m_scheduledAlarmNotificationIds) {
            ids.add(String.valueOf(id));
        }

        SharedPreferences preferences = _context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
        preferences.edit().putStringSet(PREFERENCES_SCHEDULED_ALARM_IDS, ids).apply();
    }

    protected void parseInternalLocalNotifications(@NonNull MengineActivity _activity) {
        m_internalLocalNotifications.clear();

        String packageName = _activity.getPackageName();
        Resources resources = _activity.getResources();
        Set<Integer> notificationIds = new HashSet<>();

        try {
            XmlResourceParser parser = resources.getXml(R.xml.local_notifications);

            while (parser.next() != XmlResourceParser.END_DOCUMENT) {
                if (parser.getEventType() != XmlResourceParser.START_TAG) {
                    continue;
                }

                String name = parser.getName();

                if (Objects.equals(name, "notification") == false) {
                    continue;
                }

                int attributeCount = parser.getAttributeCount();

                int id = 0;
                String notificationName = null;
                long delay = 0;
                String repeat = "once";
                int month = 0;
                int day = 0;
                int hour = 0;
                int minute = 0;
                boolean script = false;
                Set<String> languages = null;
                String title = null;
                String content = null;

                try {
                    for (int index = 0; index != attributeCount; index++) {
                        String attributeName = parser.getAttributeName(index);
                        String attributeValue = parser.getAttributeValue(index);

                        switch (attributeName) {
                            case "id":
                                id = Integer.parseInt(attributeValue);
                                break;
                            case "name":
                                notificationName = attributeValue;
                                break;
                            case "delay":
                                delay = Long.parseLong(attributeValue);
                                break;
                            case "repeat":
                                repeat = attributeValue;
                                break;
                            case "month":
                                month = Integer.parseInt(attributeValue);
                                break;
                            case "day":
                                day = Integer.parseInt(attributeValue);
                                break;
                            case "hour":
                                hour = Integer.parseInt(attributeValue);
                                break;
                            case "minute":
                                minute = Integer.parseInt(attributeValue);
                                break;
                            case "script":
                                script = Boolean.parseBoolean(attributeValue);
                                break;
                            case "languages":
                                languages = new HashSet<>();
                                String[] values = attributeValue.split(",");

                                for (String language : values) {
                                    String trimmedLanguage = language.trim();
                                    languages.add(trimmedLanguage);
                                }
                                break;
                            case "title":
                                title = attributeValue;
                                break;
                            case "content":
                                content = attributeValue;
                                break;
                        }
                    }
                } catch (final NumberFormatException e) {
                    this.logWarning("local notification invalid numeric attribute: %s"
                        , e.getMessage()
                    );

                    continue;
                }

                if (id <= 0) {
                    this.logWarning("local notification invalid id: %d"
                        , id
                    );

                    continue;
                }

                if (notificationIds.contains(id) == true) {
                    this.logWarning("local notification duplicate id: %d"
                        , id
                    );

                    continue;
                }

                if (delay < 0) {
                    this.logWarning("local notification %d invalid delay: %d"
                        , id
                        , delay
                    );

                    continue;
                }

                if (delay > Long.MAX_VALUE / 1000) {
                    this.logWarning("local notification %d delay too large: %d"
                        , id
                        , delay
                    );

                    continue;
                }

                if (Objects.equals(repeat, "once") == false) {
                    if (Objects.equals(repeat, "yearly") == false) {
                        this.logWarning("local notification %d invalid repeat: %s"
                            , id
                            , repeat
                        );

                        continue;
                    }
                }

                boolean yearly = Objects.equals(repeat, "yearly");

                if (yearly == true) {
                    if (month <= 0) {
                        this.logWarning("local notification %d yearly repeat requires month/day"
                            , id
                        );

                        continue;
                    }
                }

                int triggers = (delay > 0 ? 1 : 0) + (month > 0 ? 1 : 0) + (script == true ? 1 : 0);

                if (triggers != 1) {
                    this.logWarning("local notification %d needs exactly one of delay, month/day or script"
                        , id
                    );

                    continue;
                }

                if (month > 0) {
                    if (MengineLocalNotificationsPlugin.isValidNotificationDate(month, day, hour, minute) == false) {
                        this.logWarning("local notification %d invalid date/time: %d/%d %d:%d"
                            , id
                            , day
                            , month
                            , hour
                            , minute
                        );

                        continue;
                    }
                }

                if (script == true) {
                    if (notificationName == null) {
                        this.logWarning("local notification %d script has no name"
                            , id
                        );

                        continue;
                    }

                    if (notificationName.isEmpty() == true) {
                        this.logWarning("local notification %d script has empty name"
                            , id
                        );

                        continue;
                    }
                }

                if (title == null) {
                    this.logWarning("local notification %d has no title"
                        , id
                    );

                    continue;
                }

                if (content == null) {
                    this.logWarning("local notification %d has no content"
                        , id
                    );

                    continue;
                }

                int title_id = resources.getIdentifier(title, "string", packageName);
                int content_id = resources.getIdentifier(content, "string", packageName);

                if (title_id == 0) {
                    this.logWarning("local notification %d title resource not found: %s"
                        , id
                        , title
                    );

                    continue;
                }

                if (content_id == 0) {
                    this.logWarning("local notification %d content resource not found: %s"
                        , id
                        , content
                    );

                    continue;
                }

                String title_text = resources.getString(title_id);
                String content_text = resources.getString(content_id);

                LocalNotificationDesc desc = new LocalNotificationDesc();
                desc.id = id;
                desc.name = notificationName;
                desc.title = title_text;
                desc.content = content_text;
                desc.delay = delay * 1000;
                desc.month = month;
                desc.day = day;
                desc.hour = hour;
                desc.minute = minute;
                desc.script = script;
                desc.yearly = yearly;
                desc.languages = languages;

                m_internalLocalNotifications.add(desc);
                notificationIds.add(id);
            }

            parser.close();
        } catch (final XmlPullParserException e) {
            this.logException(e, Map.of());
        } catch (final IOException e) {
            this.logException(e, Map.of());
        }
    }

    public static Notification getNotification(Context _context, int _id, String _title, String _content) {
        PendingIntent pendingIntent = MengineLocalNotificationsPlugin.makeContentPendingIntent(_context, _id, PendingIntent.FLAG_UPDATE_CURRENT);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(_context, CHANNEL_ID)
            .setContentTitle(_title)
            .setContentText(_content)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(_content))
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(_context, R.color.mengine_local_notification_color))  // <color name="mengine_local_notification_color">#422b00</color>
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT);

        Notification notification = builder.build();

        return notification;
    }

    private PendingIntent makePublisherPendingIntent(@NonNull Context _context, int _id, Notification _notification, int _pendingFlags) {
        Intent notificationIntent = new Intent(_context, MengineLocalNotificationsPublisher.class);
        notificationIntent.setAction(MengineLocalNotificationsPublisher.NOTIFICATION + ":" + _id);
        notificationIntent.putExtra(MengineLocalNotificationsPublisher.NOTIFICATION_ID, _id);

        if (_notification != null) {
            notificationIntent.putExtra(MengineLocalNotificationsPublisher.NOTIFICATION, _notification);
        }

        _pendingFlags |= PendingIntent.FLAG_IMMUTABLE;

        return PendingIntent.getBroadcast(_context, _id, notificationIntent, _pendingFlags);
    }

    private static PendingIntent makeContentPendingIntent(@NonNull Context _context, int _id, int _pendingFlags) {
        PackageManager packageManager = _context.getPackageManager();
        String packageName = _context.getPackageName();
        Intent intent = packageManager.getLaunchIntentForPackage(packageName);
        if (intent == null) {
            throw new IllegalStateException("application has no launcher activity");
        }
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.setAction(MengineLocalNotificationsPublisher.NOTIFICATION_ID + ":" + _id);
        intent.putExtra(MengineLocalNotificationsPublisher.NOTIFICATION_ID, _id);

        _pendingFlags |= PendingIntent.FLAG_IMMUTABLE;

        return PendingIntent.getActivity(_context, _id, intent, _pendingFlags);
    }

    private void scheduleJobNotification(long _delayMillis, PersistableBundle _bundle){
        this.logInfo("schedule notification with delay: %d", _delayMillis);

        if (m_notificationPermissionGranted == false) {
            return;
        }

        MengineActivity activity = this.getMengineActivity();

        if (activity == null) {
            this.logWarning("scheduleJobNotification invalid activity");

            return;
        }

        if (MengineLocalNotificationsJobService.scheduleNotification(activity, _delayMillis, _bundle) == false) {
            this.logWarning("scheduleJobNotification failed for id: %d"
                , _bundle.getInt(MengineLocalNotificationsConstants.KEY_ID)
            );
        }
    }
}
