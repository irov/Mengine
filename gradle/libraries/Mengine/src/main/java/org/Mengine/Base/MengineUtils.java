package org.Mengine.Base;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.Notification;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Rect;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.LocaleList;
import android.os.Looper;
import android.os.Parcelable;
import android.os.SystemClock;
import android.os.UserHandle;
import android.util.DisplayMetrics;
import android.util.JsonWriter;
import android.view.Display;
import android.view.WindowManager;
import android.view.WindowMetrics;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.core.os.BundleCompat;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.xml.sax.SAXException;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.Serializable;
import java.io.StringWriter;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TimeZone;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

public class MengineUtils {
    public static final MengineTag TAG = MengineTag.of("MNGUtils");

    public static Class<?> getClazz(@NonNull ClassLoader _cl, @NonNull MengineTag _tag, String _name, boolean _required) {
        try {
            Class<?> clazz = _cl.loadClass(_name);

            return clazz;
        } catch (final ClassNotFoundException e) {
            if (_required == true) {
                MengineLog.logError(_tag, "[ERROR] invalid create new instance: %s ClassNotFoundException: %s"
                    , _name
                    , e.getMessage()
                );
            }
        }

        return null;
    }

    public static Class<?> getPackageBuildConfig(@NonNull ClassLoader _cl, @NonNull MengineTag _tag, Package _p) {
        String packageName = _p.getName();
        String buildConfigName = packageName + ".BuildConfig";

        Class<?> clazz = MengineUtils.getClazz(_cl, _tag, buildConfigName, true);

        return clazz;
    }

    public static Object newInstance(@NonNull ClassLoader _cl, @NonNull MengineTag _tag, @NonNull String _name, boolean _required, Object ... _args) {
        Class<?> clazz = MengineUtils.getClazz(_cl, _tag, _name, _required);

        if (clazz == null) {
            return null;
        }

        Object ob = MengineUtils.newInstance(_tag, clazz, _required, _args);

        return ob;
    }

    public static Object newInstance(Object _arg, @NonNull ClassLoader _cl, @NonNull MengineTag _tag, @NonNull String _name, boolean _required) {
        Object ob = MengineUtils.newInstance(_cl, _tag, _name, _required, _arg);

        return ob;
    }

    public static Object newInstance(@NonNull MengineTag _tag, Class<?> _cls, boolean _required, Object ... _args) {
        try {
            Constructor<?>[] constructors = _cls.getDeclaredConstructors();
            for (Constructor<?> constructor : constructors) {
                Class<?>[] paramTypes = constructor.getParameterTypes();

                if (paramTypes.length != _args.length) {
                    continue;
                }

                boolean match = true;
                for (int i = 0; i != paramTypes.length; ++i) {
                    Class<?> paramType = paramTypes[i];
                    Class<?> argType = _args[i].getClass();

                    if (paramType.isAssignableFrom(argType) == false) {
                        match = false;
                        break;
                    }
                }

                if (match == false) {
                    continue;
                }

                constructor.setAccessible(true);

                Object ob = constructor.newInstance(_args);

                return ob;
            }
        } catch (final Exception e) {
            MengineLog.logException(_tag, e, Map.of("cls", _cls.getName()));
        }

        return null;
    }

    public static String getCurrentThreadName() {
        Thread thread = Thread.currentThread();

        String threadName = thread.getName();

        return threadName;
    }

    public static class Code {
        Code(@Nullable String _file, int _line, @Nullable String _function) {
            this.file = _file;
            this.line = _line;
            this.method = _function;
        }

        public final @Nullable String file;
        public final int line;
        public final @Nullable String method;
    }

    public static Code getCurrentThreadCode(int _index) {
        if (BuildConfig.DEBUG == false) {
            return new Code(null, 0, null);
        }

        StackTraceElement[] trace = Thread.currentThread().getStackTrace();

        if (trace.length < _index) {
            return new Code(null, 0, null);
        }

        StackTraceElement top = trace[_index];

        String file = top.getFileName();
        int line = top.getLineNumber();
        String method = top.getMethodName();

        Code code = new Code(file, line, method);

        return code;
    }

    public static boolean isActivityAvailable(@Nullable Activity _activity) {
        if (_activity == null) {
            return false;
        }

        if (_activity.isFinishing() == true) {
            return false;
        }

        if (_activity.isDestroyed() == true) {
            return false;
        }

        return true;
    }

    public static boolean isCurrentActivity(@Nullable Activity _activity, @Nullable Activity _currentActivity) {
        if (_activity != _currentActivity) {
            return false;
        }

        if (MengineUtils.isActivityAvailable(_activity) == false) {
            return false;
        }

        return true;
    }

    public static Handler performOnMainThread(@NonNull Runnable _runnable) {
        final Looper mainLooper = Looper.getMainLooper();

        if (Looper.myLooper() == mainLooper) {
            _runnable.run();

            return null;
        }

        Handler handler = new Handler(mainLooper);

        if (handler.post(_runnable) == false) {
            MengineLog.logError(TAG, "[ERROR] performOnMainThread runnable: %s failed to post to main thread"
                , _runnable
            );

            return null;
        }

        return handler;
    }

    public static Handler performOnMainThreadDelayed(@NonNull Runnable _runnable, long _delayMillis) {
        final Looper mainLooper = Looper.getMainLooper();
        final Handler handler = new Handler(mainLooper);

        if (handler.postDelayed(_runnable, _delayMillis) == false) {
            MengineLog.logError(TAG, "[ERROR] performOnMainThreadDelayed runnable: %s failed to post to main thread with delay: %d"
                , _runnable
                , _delayMillis
            );

            return null;
        }

        return handler;
    }

    public static MengineRunnablePeriodically scheduleOnMainThreadFixedRate(long _delay, long _period, @NonNull Runnable _runnable) {
        final Looper mainLooper = Looper.getMainLooper();
        final Handler handler = new Handler(mainLooper);

        MengineRunnablePeriodically runnablePeriodically = new MengineRunnablePeriodically(handler, _runnable, _period);

        runnablePeriodically.start(_delay);

        return runnablePeriodically;
    }

    public static Runnable createCountDownRunnable(int _count, @NonNull Runnable _completion) {
        if (_count < 0) {
            throw new IllegalArgumentException("Count must not be negative");
        }

        if (_count == 0) {
            _completion.run();

            Runnable emptyRunnable = () -> {};

            return emptyRunnable;
        }

        AtomicInteger remainingCount = new AtomicInteger(_count);

        Runnable countDownRunnable = () -> {
            int remaining = remainingCount.decrementAndGet();

            if (remaining != 0) {
                return;
            }

            _completion.run();
        };

        return countDownRunnable;
    }

    public static Runnable createCountDownRunnable(@NonNull Collection<?> _collection, @NonNull Runnable _completion) {
        int count = _collection.size();
        Runnable countDownRunnable = MengineUtils.createCountDownRunnable(count, _completion);

        return countDownRunnable;
    }

    public static Consumer<Boolean> createCountDownConsumer(int _count, @NonNull Consumer<Boolean> _completion) {
        if (_count < 0) {
            throw new IllegalArgumentException("Count must not be negative");
        }

        if (_count == 0) {
            _completion.accept(true);

            Consumer<Boolean> emptyConsumer = _successful -> {};

            return emptyConsumer;
        }

        AtomicBoolean allSuccessful = new AtomicBoolean(true);
        AtomicInteger remainingCount = new AtomicInteger(_count);

        Consumer<Boolean> countDownConsumer = _successful -> {
            if (_successful == false) {
                allSuccessful.set(false);
            }

            int remaining = remainingCount.decrementAndGet();

            if (remaining != 0) {
                return;
            }

            boolean completionSuccessful = allSuccessful.get();
            _completion.accept(completionSuccessful);
        };

        return countDownConsumer;
    }

    public static Consumer<Boolean> createCountDownConsumer(@NonNull Collection<?> _collection, @NonNull Consumer<Boolean> _completion) {
        int count = _collection.size();
        Consumer<Boolean> countDownConsumer = MengineUtils.createCountDownConsumer(count, _completion);

        return countDownConsumer;
    }

    public static Thread performOnNewThread(@NonNull Runnable _runnable, String _name) {
        Thread thread = new Thread(_runnable, _name);

        try {
            thread.start();
        } catch (final Exception e) {
            MengineLog.logError(TAG, "[ERROR] performOnNewThread runnable: %s failed to start thread exception: %s"
                , _runnable
                , e.getMessage()
            );

            return null;
        }

        return thread;
    }

    public static Thread performOnNewThreadDelay(long _delay, @NonNull Runnable _runnable, String _name) {
        Thread thread = new Thread(() -> {
            try {
                Thread.sleep(_delay);
            } catch (final InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }

            _runnable.run();
        }, _name);

        try {
            thread.start();
        } catch (final Exception e) {
            MengineLog.logError(TAG, "[ERROR] performOnNewThreadDelay runnable: %s failed to start thread exception: %s"
                , _runnable
                , e.getMessage()
            );

            return null;
        }

        return thread;
    }

    public static Object getDebugValue(Object _d, Object _r) {
        if (BuildConfig.DEBUG == true) {
            return _d;
        } else {
            return _r;
        }
    }

    public static Object getRedactedValue(Object _d) {
        if (BuildConfig.DEBUG == true) {
            return _d;
        } else {
            return "[REDACTED]";
        }
    }

    public static long getTimestamp() {
        long timestamp = System.currentTimeMillis();

        return timestamp;
    }

    public static long getUptimeTimestamp() {
        long timestamp = SystemClock.uptimeMillis();

        return timestamp;
    }

    public static long getBootTimestamp() {
        long timestamp = SystemClock.elapsedRealtime();

        return timestamp;
    }

    public static long getDurationTimestamp(long _begin) {
        long timestamp = MengineUtils.getTimestamp();

        long duration = timestamp - _begin;

        return duration;
    }

    public static long getTimestampOffsetSeconds(long _timestamp, long _baseTimestamp) {
        long offset = Math.max(0L, (_timestamp - _baseTimestamp) / 1000L);

        return offset;
    }

    public static long getThreadLocalRandomNumber() {
        long randomNumber = java.util.concurrent.ThreadLocalRandom.current().nextLong();

        return randomNumber;
    }

    public static long getSecureRandomNumber() {
        SecureRandom r = new SecureRandom();

        long randomNumber = r.nextLong();

        if (randomNumber == 0) {
            randomNumber = 1;
        } else if (randomNumber < 0) {
            randomNumber = -randomNumber;
        }

        return randomNumber;
    }

    public static String getRandomUUIDString() {
        UUID uuid = UUID.randomUUID();
        String rand = uuid.toString();

        return rand;
    }

    public static String getSecureRandomHexString(int _num) {
        SecureRandom r = new SecureRandom();
        StringBuilder sb = new StringBuilder();
        while(sb.length() < _num) {
            int n = r.nextInt();
            String h = Integer.toHexString(n);
            sb.append(h);
        }

        String rand = sb.toString();
        String randN = rand.substring(0, _num);

        return randN;
    }

    public static int getBatteryLevel(Context _context) {
        BatteryManager bm = _context.getSystemService(BatteryManager.class);

        if (bm == null) {
            return Integer.MIN_VALUE;
        }

        int batteryLevel = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);

        return batteryLevel;
    }

    private static int getBatteryStatus(Context _context) {
        BatteryManager bm = _context.getSystemService(BatteryManager.class);

        if (bm == null) {
            return BatteryManager.BATTERY_STATUS_UNKNOWN;
        }

        int batteryStatus = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_STATUS);

        return batteryStatus;
    }

    public static boolean isBatteryCharging(Context _context) {
        int batteryStatus = MengineUtils.getBatteryStatus(_context);

        if (batteryStatus != BatteryManager.BATTERY_STATUS_CHARGING) {
            return false;
        }

        return true;
    }

    public static boolean isBatteryDischarging(Context _context) {
        int batteryStatus = MengineUtils.getBatteryStatus(_context);

        if (batteryStatus != BatteryManager.BATTERY_STATUS_DISCHARGING) {
            return false;
        }

        return true;
    }

    public static boolean isBatteryNotCharging(Context _context) {
        int batteryStatus = MengineUtils.getBatteryStatus(_context);

        if (batteryStatus != BatteryManager.BATTERY_STATUS_NOT_CHARGING) {
            return false;
        }

        return true;
    }

    public static boolean isBatteryFull(Context _context) {
        int batteryStatus = MengineUtils.getBatteryStatus(_context);

        if (batteryStatus != BatteryManager.BATTERY_STATUS_FULL) {
            return false;
        }

        return true;
    }

    public static int getMemoryClass(Context _context) {
        ActivityManager activityManager = _context.getSystemService(ActivityManager.class);

        if (activityManager == null) {
            return 0;
        }

        int memoryClass = activityManager.getMemoryClass();

        return memoryClass;
    }

    public static long getMemoryRamTotal(Context _context) {
        ActivityManager activityManager = _context.getSystemService(ActivityManager.class);

        if (activityManager == null) {
            return 0;
        }

        ActivityManager.MemoryInfo memInfo = new ActivityManager.MemoryInfo();
        activityManager.getMemoryInfo(memInfo);

        long totalMemory = memInfo.totalMem;

        return totalMemory;
    }

    public static long getMemoryRamUsage(Context _context) {
        ActivityManager activityManager = _context.getSystemService(ActivityManager.class);

        if (activityManager == null) {
            return 0;
        }

        ActivityManager.MemoryInfo memInfo = new ActivityManager.MemoryInfo();
        activityManager.getMemoryInfo(memInfo);

        long totalMemory = memInfo.totalMem;
        long availMemory = memInfo.availMem;

        long usageMemory = totalMemory - availMemory;

        return usageMemory;
    }

    private static void zipFile(ZipOutputStream _out, File _file, int _basePathLength) throws IOException {
        final int BUFFER = 2048;

        String unmodifiedFilePath = _file.getPath();
        String relativePath = unmodifiedFilePath.substring(_basePathLength + 1);
        FileInputStream fi = new FileInputStream(unmodifiedFilePath);
        BufferedInputStream origin = new BufferedInputStream(fi, BUFFER);
        ZipEntry entry = new ZipEntry(relativePath);
        long modified = _file.lastModified();
        entry.setTime(modified);
        _out.putNextEntry(entry);

        byte[] data = new byte[BUFFER];
        int count;
        while ((count = origin.read(data, 0, BUFFER)) != -1) {
            _out.write(data, 0, count);
        }

        origin.close();
        fi.close();
    }

    private static void zipSubFolder(ZipOutputStream _out, File _folder, int _basePathLength) throws IOException {
        File[] fileList = _folder.listFiles();

        if (fileList == null) {
            return;
        }

        for (File file : fileList) {
            boolean isDirectory = file.isDirectory();

            if (isDirectory == true) {
                MengineUtils.zipSubFolder(_out, file, _basePathLength);
            } else {
                MengineUtils.zipFile(_out, file, _basePathLength);
            }
        }
    }

    public static boolean zipFiles(File _sourceFile, File _toLocation) {
        MengineLog.logInfo(TAG, "zip source '%s' to: %s"
            , _sourceFile.getPath()
            , _toLocation.getPath()
        );

        try {
            FileOutputStream dest = new FileOutputStream(_toLocation);
            ZipOutputStream out = new ZipOutputStream(new BufferedOutputStream(dest));

            String sourceFileParent = _sourceFile.getParent();

            if (sourceFileParent == null) {
                return false;
            }

            int basePathLength = sourceFileParent.length();

            boolean isDirectory = _sourceFile.isDirectory();

            if (isDirectory == true) {
                MengineUtils.zipSubFolder(out, _sourceFile, basePathLength);
            } else {
                MengineUtils.zipFile(out, _sourceFile, basePathLength);
            }

            out.close();
            dest.close();
        } catch (final Exception e) {
            MengineLog.logError(TAG, "[ERROR] zipFiles exception: %s"
                , e.getMessage()
            );

            return false;
        }

        return true;
    }

    public static List<String> splitToList(String _value, String _separator) {
        return Arrays.stream(_value.split(_separator))
            .filter(_s -> !_s.isEmpty())
            .collect(Collectors.toList());
    }

    public static String getLastPathComponent(String _filePath) {
        List<String> segments = MengineUtils.splitToList(_filePath, "/");

        if (segments.isEmpty() == true) {
            return "";
        }

        String lastPathComponent = segments.get(segments.size() - 1);

        return lastPathComponent;
    }

    public static File createTempFile(Context _context, String _prefix, String _suffix) {
        File cacheDir = _context.getCacheDir();

        File tempFile;

        try {
            tempFile = File.createTempFile(_prefix, _suffix, cacheDir);
        } catch (final IOException e) {
            MengineLog.logError(TAG, "[ERROR] failed create temp file %s***%s in dir: %s exception: %s"
                , _prefix
                , _suffix
                , cacheDir.getPath()
                , e.getMessage()
            );

            return null;
        }

        MengineLog.logInfo(TAG, "create temp file: %s in dir: %s"
            , tempFile.getAbsolutePath()
            , cacheDir.getPath()
        );

        return tempFile;
    }

    public static Uri getUriForFile(Context _context, File _file) {
        String packageName = _context.getPackageName();

        try {
            Uri uri = FileProvider.getUriForFile(_context, packageName + ".fileprovider", _file);

            return uri;
        } catch (final IllegalArgumentException e) {
            MengineLog.logError(TAG, "[ERROR] failed get uri for file: %s exception: %s"
                , _file.getPath()
                , e.getMessage()
            );
        }

        return null;
    }

    public static Calendar getCurrentCalendar(@NonNull String _timeZoneId) {
        long now = MengineUtils.getTimestamp();
        TimeZone timeZone = TimeZone.getTimeZone(_timeZoneId);
        Calendar calendar = Calendar.getInstance(timeZone);
        calendar.setTimeInMillis(now);

        return calendar;
    }

    public static String getDateFormat(long _timestamp, String _format) {
        Instant instant = Instant.ofEpochMilli(_timestamp);

        ZoneId zone = ZoneId.systemDefault();

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(_format)
            .withLocale(Locale.US)
            .withZone(zone);

        String date = formatter.format(instant);

        return date;
    }

    public static String getThrowableStackTrace(Throwable _e) {
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);

        _e.printStackTrace(pw);

        String stack = sw.toString(); // stack trace as a string

        return stack;
    }

    public static String getProcessNameBeforeVersionP(Context _context) {
        int mypid = android.os.Process.myPid();

        ActivityManager manager = _context.getSystemService(ActivityManager.class);

        if (manager == null) {
            return null;
        }

        List<ActivityManager.RunningAppProcessInfo> infos = manager.getRunningAppProcesses();

        if (infos == null) {
            return null;
        }

        for (ActivityManager.RunningAppProcessInfo info : infos) {
            if (info.pid != mypid) {
                continue;
            }

            return info.processName;
        }

        return null;
    }

    public static Document parseDocument(@NonNull InputStream _stream) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            DocumentBuilder builder = factory.newDocumentBuilder();

            Document document = builder.parse(_stream);

            return document;
        } catch (final ParserConfigurationException e) {
            MengineLog.logError(TAG, "parseDocument catch ParserConfigurationException: %s", e.getMessage());
        } catch (final SAXException e) {
            MengineLog.logError(TAG, "parseDocument catch SAXException: %s", e.getMessage());
        } catch (final IOException e) {
            MengineLog.logError(TAG, "parseDocument catch IOException: %s", e.getMessage());
        }

        return null;
    }

    public static boolean openUrl(@NonNull MengineActivity _activity, String _url) {
        Uri uri = Uri.parse(_url);
        Intent intent = new Intent(Intent.ACTION_VIEW, uri);
        intent.addCategory(Intent.CATEGORY_BROWSABLE);

        try {
            _activity.startActivity(intent);
        } catch (final ActivityNotFoundException e) {
            MengineLog.logWarning(TAG, "openUrl url: %s catch ActivityNotFoundException: %s"
                , _url
                , e.getMessage()
            );

            return false;
        }

        return true;
    }

    public static void sleep(long _millis) {
        try {
            Thread.sleep(_millis);
        } catch (final InterruptedException e) {
            // Ignore
        }
    }

    public static byte [] inputStreamToByteArray(InputStream _stream) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        byte [] buffer = new byte[1024];
        int len;
        while ((len = _stream.read(buffer)) != -1) {
            out.write(buffer, 0, len);
        }

        out.close();

        return out.toByteArray();
    }

    public static byte [] inputStreamToByteArraySize(InputStream _stream, int _size) throws IOException {
        byte [] buffer = new byte[_size];

        int bytesRead = 0;

        while (bytesRead < _size) {
            int read = _stream.read(buffer, bytesRead, _size - bytesRead);

            if (read == -1) {
                break;
            }

            bytesRead += read;
        }

        return buffer;
    }

    public static String inputStreamToString(InputStream _stream) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        byte [] buffer = new byte[1024];
        int len;
        while ((len = _stream.read(buffer)) != -1) {
            out.write(buffer, 0, len);
        }
        out.close();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return out.toString(StandardCharsets.UTF_8);
        } else {
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    public static boolean validateJSON(String _json) {
        try {
            new JSONObject(_json);
        } catch (final JSONException e) {
            return false;
        }

        return true;
    }

    public static Map<String, Object> jsonObjectToMap(@NonNull JSONObject _obj) {
        Map<String, Object> map = new HashMap<>();

        Iterator<String> keys = _obj.keys();
        while (keys.hasNext() == true) {
            String key = keys.next();

            try {
                Object value = _obj.get(key);
                Object parsedValue = MengineUtils.parseJsonValue(value);
                map.put(key, parsedValue);
            } catch (final JSONException e) {
                MengineLog.logError(TAG, "[ERROR] jsonObjectToMap exception: %s", e.getMessage());
            }
        }

        return map;
    }

    private static List<Object> jsonArrayToList(@NonNull JSONArray _array) {
        List<Object> list = new ArrayList<>();

        int array_length = _array.length();

        for (int index = 0; index != array_length; index++) {
            try {
                Object value = _array.get(index);
                Object parsedValue = MengineUtils.parseJsonValue(value);
                list.add(parsedValue);
            } catch (final JSONException e) {
                MengineLog.logError(TAG, "[ERROR] jsonArrayToList exception: %s", e.getMessage());
            }
        }

        return list;
    }

    private static Object parseJsonValue(@NonNull Object _value) {
        if (_value instanceof JSONArray) {
            return MengineUtils.jsonArrayToList((JSONArray) _value);
        } else if (_value instanceof JSONObject) {
            return MengineUtils.jsonObjectToMap((JSONObject) _value);
        } else if (_value == JSONObject.NULL) {
            return null;
        } else {
            return _value;
        }
    }

    public static JSONObject jsonObjectFromMap(@NonNull Map<String, Object> _map) {
        return new JSONObject(_map);
    }

    @NonNull
    public static String jsonStringQuote(@Nullable String _value) {
        String jsonString = JSONObject.quote(_value);

        return jsonString;
    }

    @Nullable
    public static String jsonStringFromMap(@NonNull Map<String, Object> _map) {
        JSONObject jsonObject = MengineUtils.jsonObjectFromMap(_map);
        String jsonString = MengineUtils.jsonStringFromJSONObject(jsonObject);

        return jsonString;
    }

    @Nullable
    public static String jsonStringFromJSONObject(@NonNull JSONObject _value) {
        String jsonString = MengineUtils.jsonStringFromJSONValue(_value);

        return jsonString;
    }

    @Nullable
    public static String jsonStringFromJSONArray(@NonNull JSONArray _value) {
        String jsonString = MengineUtils.jsonStringFromJSONValue(_value);

        return jsonString;
    }

    @Nullable
    private static String jsonStringFromJSONValue(@NonNull Object _value) {
        StringWriter output = new StringWriter();

        try (JsonWriter writer = new JsonWriter(output)) {
            MengineUtils.writeJSONValue(writer, _value);
        } catch (final IOException | IllegalArgumentException e) {
            MengineLog.logError(TAG, "[ERROR] Cannot serialize JSON (%s)", e.getMessage());

            return null;
        }

        String jsonString = output.toString();

        return jsonString;
    }

    private static void writeJSONValue(@NonNull JsonWriter _writer, @Nullable Object _value) throws IOException {
        if (_value instanceof JSONObject object) {
            _writer.beginObject();

            Iterator<String> keys = object.keys();

            while (keys.hasNext() == true) {
                String key = keys.next();
                Object member = object.opt(key);

                _writer.name(key);
                MengineUtils.writeJSONValue(_writer, member);
            }

            _writer.endObject();

            return;
        }

        if (_value instanceof JSONArray array) {
            _writer.beginArray();

            for (int index = 0; index < array.length(); ++index) {
                Object element = array.opt(index);

                MengineUtils.writeJSONValue(_writer, element);
            }

            _writer.endArray();

            return;
        }

        if (_value instanceof Number number) {
            // Keep values such as 1.0 recognizable as doubles when the JSON is read.
            _writer.value(number);

            return;
        }

        if (_value instanceof Boolean booleanValue) {
            _writer.value(booleanValue);

            return;
        }

        if (_value == JSONObject.NULL) {
            _writer.nullValue();

            return;
        }

        String string = Objects.toString(_value, null);

        _writer.value(string);
    }

    public static void loadLibrary(Context _context, String _libraryName) throws UnsatisfiedLinkError, SecurityException {
        try {
            Class<?> relinkClass = _context.getClassLoader().loadClass("com.getkeepsafe.relinker.ReLinker");
            Class<?> relinkListenerClass = _context.getClassLoader().loadClass("com.getkeepsafe.relinker.ReLinker$LoadListener");
            Class<?> contextClass = _context.getClassLoader().loadClass("android.content.Context");
            Class<?> stringClass = _context.getClassLoader().loadClass("java.lang.String");

            Method forceMethod = relinkClass.getDeclaredMethod("force");
            Object relinkInstance = forceMethod.invoke(null);

            if (relinkInstance == null) {
                throw new IllegalStateException("ReLinker.force() returned null");
            }

            Class<?> relinkInstanceClass = relinkInstance.getClass();

            Method loadMethod = relinkInstanceClass.getDeclaredMethod("loadLibrary", contextClass, stringClass, stringClass, relinkListenerClass);
            loadMethod.invoke(relinkInstance, _context, _libraryName, null, null);
        }
        catch (final Throwable e) {
            try {
                System.loadLibrary(_libraryName);
            } catch (final UnsatisfiedLinkError e2) {
                throw e2;
            } catch (final SecurityException e2) {
                throw e2;
            } catch (final NullPointerException e3) {
                throw e3;
            }
        }
    }

    public static Locale getConfigurationLocale(@NonNull Configuration _configuration) {
        LocaleList locales = _configuration.getLocales();

        if (locales.isEmpty() == true) {
            return Locale.getDefault();
        }

        Locale locale = locales.get(0);

        return locale;
    }

    @SuppressWarnings("deprecation")
    public static ApplicationInfo getPackageApplicationInfo(PackageManager _packageManager, String _packageName) throws PackageManager.NameNotFoundException {
        ApplicationInfo applicationInfo;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            PackageManager.ApplicationInfoFlags flags = PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA);

            applicationInfo = _packageManager.getApplicationInfo(_packageName, flags);
        } else {
            applicationInfo = _packageManager.getApplicationInfo(_packageName, PackageManager.GET_META_DATA);
        }

        return applicationInfo;
    }

    @SuppressWarnings("deprecation")
    public static PackageInfo getPackageInfo(PackageManager _manager, String _packageName) {
        PackageInfo packageInfo;

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageInfo = _manager.getPackageInfo(_packageName, PackageManager.PackageInfoFlags.of(0));
            } else {
                packageInfo = _manager.getPackageInfo(_packageName, 0);
            }
        } catch (final PackageManager.NameNotFoundException e) {
            return null;
        }

        return packageInfo;
    }

    @SuppressWarnings("deprecation")
    public static Notification getParcelableExtra(Intent _intent, String _name) {
        Notification notification;
        if (android.os.Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notification = _intent.getParcelableExtra(_name, Notification.class);
        } else {
            notification = _intent.getParcelableExtra(_name);
        }

        return notification;
    }

    @SuppressWarnings("deprecation")
    public static Display getDefaultDisplay(Context _context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return _context.getDisplay();
        } else {
            WindowManager windowManager = _context.getSystemService(WindowManager.class);

            if (windowManager == null) {
                return null;
            }

            return windowManager.getDefaultDisplay();
        }
    }

    @SuppressWarnings("deprecation")
    public static Rect getDeviceWindowRectQ(Context _context, Display _display) {
        DisplayMetrics realMetrics = new DisplayMetrics();
        _display.getRealMetrics( realMetrics );

        int width = realMetrics.widthPixels;
        int height = realMetrics.heightPixels;

        return new Rect(0, 0, width, height);
    }

    public static Rect getDeviceWindowRect(Context _context, Display _display)
    {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            WindowManager windowManager = _context.getSystemService(WindowManager.class);

            if (windowManager == null) {
                return MengineUtils.getDeviceWindowRectQ(_context, _display);
            }

            WindowMetrics windowMetrics = windowManager.getCurrentWindowMetrics();

            Rect bounds = windowMetrics.getBounds();

            return bounds;
        } else {
            return MengineUtils.getDeviceWindowRectQ(_context, _display);
        }
    }

    public static int getDeviceScreenSize(Context _context) {
        Resources resources = _context.getResources();
        Configuration configuration = resources.getConfiguration();
        int screenLayout = configuration.screenLayout;

        int screenLayoutSize = screenLayout & Configuration.SCREENLAYOUT_SIZE_MASK;

        return screenLayoutSize;
    }

    public static boolean isDeviceTablet(Context _context) {
        Resources resources = _context.getResources();
        Configuration configuration = resources.getConfiguration();

        int smallestWidthDp = configuration.smallestScreenWidthDp;

        if (smallestWidthDp >= 600) {
            return true;
        }

        return false;
    }

    public static boolean isDebuggerConnected() {
        return android.os.Debug.isDebuggerConnected();
    }

    public static boolean isAppInForeground(Context _context) {
        ActivityManager activityManager = _context.getSystemService(ActivityManager.class);

        if (activityManager == null) {
            return false;
        }

        List<ActivityManager.RunningAppProcessInfo> appProcesses = activityManager.getRunningAppProcesses();

        if (appProcesses == null) {
            return false;
        }

        String packageName = _context.getPackageName();

        for (ActivityManager.RunningAppProcessInfo appProcess : appProcesses) {
            if (appProcess.importance != ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND) {
                continue;
            }

            if (Objects.equals(appProcess.processName, packageName) == false) {
                continue;
            }

            return true;
        }

        return false;
    }

    public static long getUsedJVMMemory() {
        Runtime runtime = Runtime.getRuntime();

        long usedJVMMemory = runtime.totalMemory() - runtime.freeMemory();

        return usedJVMMemory;
    }

    public static void printCurrentStackTrace() {
        new Exception("StackTrace").printStackTrace();
    }

    public static void throwRuntimeException(String _message, Throwable _throwable) {
        throw new RuntimeException(_message, _throwable);
    }

    public static void throwAssertionError(@NonNull MengineTag _tag, Throwable _throwable, String _format, Object ... _args) {
        String message = MengineLog.buildTotalMsg(_format, _args);

        MengineActivity activity = MengineActivity.INSTANCE;

        if (MengineUtils.isActivityAvailable(activity) == false) {
            MengineUtils.throwRuntimeException(message, _throwable);

            return;
        }

        MengineUI.finishActivityWithAlertDialog(activity, "AssertionError", "[%s] %s", _tag, message);
    }

    public static Object getBundleValue(@NonNull Bundle _bundle, @NonNull String _key) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Object value = _bundle.getParcelable(_key, Object.class);

            return value;
        }

        Serializable serializable = BundleCompat.getSerializable(_bundle, _key, Serializable.class);

        if (serializable != null) {
            return serializable;
        }

        Parcelable parcelable = BundleCompat.getParcelable(_bundle, _key, Parcelable.class);

        return parcelable;
    }

    public static Map<String, Object> bundleToMap(@Nullable Bundle _bundle) {
        Map<String, Object> map = new HashMap<>();

        if (_bundle == null) {
            return map;
        }

        for (String key : _bundle.keySet()) {
            Object value;

            try {
                value = MengineUtils.getBundleValue(_bundle, key);
            } catch (RuntimeException e) {
                MengineLog.logWarning(TAG, "invalid bundle value key: %s error: %s"
                    , key
                    , e.getClass().getName()
                );

                continue;
            }

            if (value == null) {
                map.put(key, null);
            } else if (value instanceof Boolean) {
                map.put(key, value);
            } else if (value instanceof Byte || value instanceof Short || value instanceof Integer || value instanceof Long) {
                Number number = (Number)value;
                map.put(key, number.longValue());
            } else if (value instanceof Float || value instanceof Double) {
                Number number = (Number)value;
                map.put(key, number.doubleValue());
            } else if (value instanceof Character || value instanceof CharSequence) {
                map.put(key, value.toString());
            } else if (value instanceof UserHandle) {
                // Android profile metadata is outside the native intent extras contract.
                continue;
            } else {
                MengineLog.logWarning(TAG, "unsupported bundle value key: %s type: %s"
                    , key
                    , value.getClass().getName()
                );
            }
        }

        return map;
    }

    public static JSONArray jsonArrayFromArrayList(List _list) {
        JSONArray array = new JSONArray();
        for (Object object : _list) {
            if (object instanceof String) {
                array.put(object);
            } else if (object instanceof Integer) {
                array.put(object);
            } else if (object instanceof Long) {
                array.put(object);
            } else if (object instanceof Boolean) {
                array.put(object);
            } else if (object instanceof Double) {
                array.put(object);
            } else if (object instanceof Bundle) {
                JSONObject subObject = MengineUtils.jsonObjectFromBundle((Bundle) object);
                array.put(subObject);
            } else if (object instanceof List) {
                JSONArray subArray = MengineUtils.jsonArrayFromArrayList((List) object);
                array.put(subArray);
            }
        }

        return array;
    }

    public static JSONObject jsonObjectFromBundle(@NonNull Bundle _bundle) {
        JSONObject object = new JSONObject();
        for (String key : _bundle.keySet()) {
            Object value = MengineUtils.getBundleValue(_bundle, key);
            try {
                if (value instanceof String) {
                    object.put(key, value);
                } else if (value instanceof Integer) {
                    object.put(key, value);
                } else if (value instanceof Long) {
                    object.put(key, value);
                } else if (value instanceof Boolean) {
                    object.put(key, value);
                } else if (value instanceof Double) {
                    object.put(key, value);
                } else if (value instanceof Bundle) {
                    JSONObject subObject = MengineUtils.jsonObjectFromBundle((Bundle) value);

                    object.put(key, subObject);
                } else if (value instanceof List) {
                    JSONArray array = MengineUtils.jsonArrayFromArrayList((List) value);

                    object.put(key, array);
                }
            } catch (JSONException e) {
                MengineLog.logException(TAG, e, Map.of(
                    "key", key,
                    "value", value
                ));
            }
        }

        return object;
    }

    public static long [] longArrayFromList(@NonNull List<Long> _l) {
        int s = _l.size();
        long[] a = new long[s];

        for (int i = 0; i < s; i++) {
            a[i] = _l.get(i);
        }

        return a;
    }

    public static int [] intArrayFromList(@NonNull List<Integer> _l) {
        int s = _l.size();
        int[] a = new int[s];

        for (int i = 0; i < s; i++) {
            a[i] = _l.get(i);
        }

        return a;
    }

    public static double getMapDouble(@NonNull Map<String, Object> _params, @NonNull String _name) {
        Object value = _params.get(_name);

        if (value instanceof Double) {
            return (Double) value;
        }

        return 0.0;
    }

    private static char escapeJsonHEX(int _nibble) {
        final char[] HEX = "0123456789ABCDEF".toCharArray();

        return HEX[_nibble & 0xF];
    }

    public static String escapeJsonString(String _s) {
        StringBuilder sb = new StringBuilder(_s.length() + 16);

        for (int i = 0; i < _s.length(); ) {
            int cp = _s.codePointAt(i);

            i += Character.charCount(cp);

            switch (cp) {
                case '"':  sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b");  break;
                case '\f': sb.append("\\f");  break;
                case '\n': sb.append("\\n");  break;
                case '\r': sb.append("\\r");  break;
                case '\t': sb.append("\\t");  break;
                case '/':  sb.append("\\/");  break;
                case 0x2028: sb.append("\\u2028"); break;
                case 0x2029: sb.append("\\u2029"); break;
                default:
                    if (cp < 0x20 || cp > 0x7E) {
                        sb.append("\\u")
                                .append(MengineUtils.escapeJsonHEX(cp >> 12))
                                .append(MengineUtils.escapeJsonHEX(cp >>  8))
                                .append(MengineUtils.escapeJsonHEX(cp >>  4))
                                .append(MengineUtils.escapeJsonHEX(cp));
                    } else {
                        sb.appendCodePoint(cp);
                    }
            }
        }

        return sb.toString();
    }

    static public boolean hasOption(@NonNull MengineApplication _application, String _option) {
        if (BuildConfig.DEBUG == false) {
            return false;
        }

        String options_str = _application.getApplicationOptions();

        List<String> options = MengineUtils.splitToList(options_str, " ");

        if (options.isEmpty() == true) {
            return false;
        }

        String hyphen_option = "-" + _option;
        String double_hyphen_option = "--" + _option;

        String hyphen_option_value = hyphen_option + ":";
        String double_hyphen_option_value = double_hyphen_option + ":";

        for(String o : options) {
            if (o.equals(hyphen_option) == true) {
                return true;
            }

            if (o.equals(double_hyphen_option) == true) {
                return true;
            }

            if (o.startsWith(hyphen_option_value) == true) {
                return true;
            }

            if (o.startsWith(double_hyphen_option_value) == true) {
                return true;
            }
        }

        return false;
    }

    static public int getOptionValueInteger(@NonNull MengineApplication _application, String _option, int _defaultValue) {
        if (BuildConfig.DEBUG == false) {
            return _defaultValue;
        }

        String options_str = _application.getApplicationOptions();

        List<String> options = MengineUtils.splitToList(options_str, " ");

        if (options.isEmpty() == true) {
            return _defaultValue;
        }

        String hyphen_option = "-" + _option;
        String double_hyphen_option = "--" + _option;

        String hyphen_option_value = hyphen_option + ":";
        String double_hyphen_option_value = double_hyphen_option + ":";

        for(String o : options) {
            if (o.equals(hyphen_option) == true) {
                MengineLog.logSingleWarning(TAG, "option [%s] has no value", _option);

                return _defaultValue;
            }

            if (o.equals(double_hyphen_option) == true) {
                MengineLog.logSingleWarning(TAG, "option [%s] has no value", _option);

                return _defaultValue;
            }

            if (o.startsWith(hyphen_option_value) == true) {
                String value = o.substring(hyphen_option_value.length());

                try {
                    return Integer.parseInt(value);
                } catch (final NumberFormatException e) {
                    MengineLog.logSingleWarning(TAG, "option [%s] invalid integer value [%s]", _option, value);

                    return _defaultValue;
                }
            }

            if (o.startsWith(double_hyphen_option_value) == true) {
                String value = o.substring(double_hyphen_option_value.length());

                try {
                    return Integer.parseInt(value);
                } catch (final NumberFormatException e) {
                    MengineLog.logSingleWarning(TAG, "option [%s] invalid integer value [%s]", _option, value);

                    return _defaultValue;
                }
            }
        }

        return _defaultValue;
    }

    static public long getOptionValueLong(@NonNull MengineApplication _application, String _option, long _defaultValue) {
        if (BuildConfig.DEBUG == false) {
            return _defaultValue;
        }

        String options_str = _application.getApplicationOptions();

        List<String> options = MengineUtils.splitToList(options_str, " ");

        if (options.isEmpty() == true) {
            return _defaultValue;
        }

        String hyphen_option = "-" + _option;
        String double_hyphen_option = "--" + _option;

        String hyphen_option_value = hyphen_option + ":";
        String double_hyphen_option_value = double_hyphen_option + ":";

        for(String o : options) {
            if (o.equals(hyphen_option) == true) {
                MengineLog.logSingleWarning(TAG, "option [%s] has no value", _option);

                return _defaultValue;
            }

            if (o.equals(double_hyphen_option) == true) {
                MengineLog.logSingleWarning(TAG, "option [%s] has no value", _option);

                return _defaultValue;
            }

            if (o.startsWith(hyphen_option_value) == true) {
                String value = o.substring(hyphen_option_value.length());

                try {
                    return Long.parseLong(value);
                } catch (final NumberFormatException e) {
                    MengineLog.logSingleWarning(TAG, "option [%s] invalid long value [%s]", _option, value);

                    return _defaultValue;
                }
            }

            if (o.startsWith(double_hyphen_option_value) == true) {
                String value = o.substring(double_hyphen_option_value.length());

                try {
                    return Long.parseLong(value);
                } catch (final NumberFormatException e) {
                    MengineLog.logSingleWarning(TAG, "option [%s] invalid long value [%s]", _option, value);

                    return _defaultValue;
                }
            }
        }

        return _defaultValue;
    }

    static public String getOptionValueString(@NonNull MengineApplication _application, String _option, String _defaultValue) {
        if (BuildConfig.DEBUG == false) {
            return _defaultValue;
        }

        String options_str = _application.getApplicationOptions();

        List<String> options = MengineUtils.splitToList(options_str, " ");

        if (options.isEmpty() == true) {
            return _defaultValue;
        }

        String hyphen_option = "-" + _option;
        String double_hyphen_option = "--" + _option;

        String hyphen_option_value = hyphen_option + ":";
        String double_hyphen_option_value = double_hyphen_option + ":";

        for (String o : options) {
            if (o.equals(hyphen_option) == true) {
                MengineLog.logSingleWarning(TAG, "option [%s] has no value", _option);

                return _defaultValue;
            }

            if (o.equals(double_hyphen_option) == true) {
                MengineLog.logSingleWarning(TAG, "option [%s] has no value", _option);

                return _defaultValue;
            }

            if (o.startsWith(hyphen_option_value) == true) {
                String value = o.substring(hyphen_option_value.length());
                return value;
            }

            if (o.startsWith(double_hyphen_option_value) == true) {
                String value = o.substring(double_hyphen_option_value.length());
                return value;
            }
        }

        return _defaultValue;
    }

    static public void buildPrintApplicationInfo(@NonNull StringBuilder _sb, @NonNull String _indent, @NonNull MengineApplication _application) {
        String packageName = _application.getPackageName();
        String versionName = _application.getVersionName();
        int versionCode = _application.getVersionCode();

        String lineSeparator = System.lineSeparator();

        _sb.append(_indent).append("[Application Info]").append(lineSeparator);
        _sb.append(_indent).append("Package: ").append(packageName).append(lineSeparator);
        _sb.append(_indent).append("Version: ").append(versionName).append(lineSeparator);
        _sb.append(_indent).append("Code: ").append(versionCode).append(lineSeparator);
    }

    static public String getPrintApplicationInfo(@NonNull MengineApplication _application) {
        StringBuilder sb = new StringBuilder();

        MengineUtils.buildPrintApplicationInfo(sb, "", _application);

        return sb.toString();
    }

    static public void buildPrintAccountInfo(@NonNull StringBuilder _sb, @NonNull String _indent, @NonNull MengineApplication _application) {
        String installId = _application.getInstallId();
        String userId = _application.getUserId();
        String sessionId = _application.getSessionId();
        String installationId = MengineFragmentRemoteConfig.INSTANCE.getInstallationId();

        String lineSeparator = System.lineSeparator();

        _sb.append(_indent).append("[Account Info]").append(lineSeparator);
        _sb.append(_indent).append("Install Id: ").append(installId).append(lineSeparator);
        _sb.append(_indent).append("User Id: ").append(userId).append(lineSeparator);
        _sb.append(_indent).append("Session Id: ").append(sessionId).append(lineSeparator);
        _sb.append(_indent).append("Remote Id: ").append(installationId).append(lineSeparator);
    }

    static public String getPrintAccountInfo(@NonNull MengineApplication _application) {
        StringBuilder sb = new StringBuilder();

        MengineUtils.buildPrintAccountInfo(sb, "", _application);

        return sb.toString();
    }

    static public void buildPrintDeviceInfo(@NonNull StringBuilder _sb, @NonNull String _indent) {
        String manufacturer = Build.MANUFACTURER;
        String model = Build.MODEL;
        String brand = Build.BRAND;
        String device = Build.DEVICE;
        String hardware = Build.HARDWARE;
        String product = Build.PRODUCT;
        String board = Build.BOARD;
        String androidVersion = Build.VERSION.RELEASE;
        int sdkInt = Build.VERSION.SDK_INT;
        String id = Build.ID;

        String lineSeparator = System.lineSeparator();

        _sb.append(_indent).append("[Device Info]").append(lineSeparator);
        _sb.append(_indent).append("Manufacturer: ").append(manufacturer).append(lineSeparator);
        _sb.append(_indent).append("Model: ").append(model).append(lineSeparator);
        _sb.append(_indent).append("Brand: ").append(brand).append(lineSeparator);
        _sb.append(_indent).append("Device: ").append(device).append(lineSeparator);
        _sb.append(_indent).append("Hardware: ").append(hardware).append(lineSeparator);
        _sb.append(_indent).append("Product: ").append(product).append(lineSeparator);
        _sb.append(_indent).append("Board: ").append(board).append(lineSeparator);
        _sb.append(_indent).append("Android Version: ").append(androidVersion).append(lineSeparator);
        _sb.append(_indent).append("SDK Int: ").append(sdkInt).append(lineSeparator);
        _sb.append(_indent).append("ID: ").append(id).append(lineSeparator);
    }

    static public String getPrintDeviceInfo() {
        StringBuilder sb = new StringBuilder();

        MengineUtils.buildPrintDeviceInfo(sb, "");

        return sb.toString();
    }

    static public Bundle getMetaDataBundle(@NonNull MengineApplication _application) {
        Context context = _application.getApplicationContext();

        String packageName = context.getPackageName();
        PackageManager packageManager = context.getPackageManager();

        try {
            ApplicationInfo ai = MengineUtils.getPackageApplicationInfo(packageManager, packageName);

            Bundle bundle = ai.metaData;

            return bundle;
        } catch (final PackageManager.NameNotFoundException e) {
            MengineLog.logError(TAG, "[ERROR] Unable to load meta-data: %s"
                , e.getMessage()
            );
        }

        return null;
    }

    static public boolean hasMetaData(@NonNull MengineApplication _application, String _name) {
        Bundle bundle = MengineUtils.getMetaDataBundle(_application);

        if (bundle == null) {
            return false;
        }

        if (bundle.containsKey(_name) == false) {
            return false;
        }

        return true;
    }

    static private Bundle assertMetaDataBundle(@NonNull MengineApplication _application, String _name) throws RuntimeException {
        Bundle bundle = MengineUtils.getMetaDataBundle(_application);

        if (bundle == null) {
            String msg = String.format(Locale.US, "invalid get meta data bundle for [%s]", _name);

            MengineUtils.throwRuntimeException(msg, null);
        }

        if (bundle.containsKey(_name) == false) {
            String msg = String.format(Locale.US, "invalid setup meta data [%s]", _name);

            MengineUtils.throwRuntimeException(msg, null);
        }

        return bundle;
    }

    static public String getMetaDataString(@NonNull MengineApplication _application, String _name) {
        Bundle bundle = MengineUtils.assertMetaDataBundle(_application, _name);

        String value = bundle.getString(_name);

        if (value == null) {
            String msg = String.format(Locale.US, "invalid setup meta data [%s]", _name);

            MengineUtils.throwRuntimeException(msg, null);
        }

        return value;
    }

    static public boolean getMetaDataBoolean(@NonNull MengineApplication _application, String _name) {
        Bundle bundle = MengineUtils.assertMetaDataBundle(_application, _name);

        boolean value = bundle.getBoolean(_name);

        return value;
    }

    static public int getMetaDataInteger(@NonNull MengineApplication _application, String _name) {
        Bundle bundle = MengineUtils.assertMetaDataBundle(_application, _name);

        int value = bundle.getInt(_name);

        return value;
    }

    static public long getMetaDataLong(@NonNull MengineApplication _application, String _name) {
        Bundle bundle = MengineUtils.assertMetaDataBundle(_application, _name);

        Object value = MengineUtils.getBundleValue(bundle, _name);
        long longValue = MengineBundle.getLongValue(value, 0L);

        return longValue;
    }
}
