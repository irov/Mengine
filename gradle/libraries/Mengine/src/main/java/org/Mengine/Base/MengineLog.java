package org.Mengine.Base;

import android.util.Log;

import androidx.annotation.NonNull;

import java.util.Arrays;
import java.util.HashSet;
import java.util.IllegalFormatException;
import java.util.Map;
import java.util.Set;

public class MengineLog {
    public final static int LM_SILENT = 0;
    public final static int LM_FATAL = 1;
    public final static int LM_MESSAGE_RELEASE = 2;
    public final static int LM_ERROR = 3;
    public final static int LM_WARNING = 4;
    public final static int LM_MESSAGE = 5;
    public final static int LM_INFO = 6;
    public final static int LM_DEBUG = 7;
    public final static int LM_VERBOSE = 8;

    public final static int LFILTER_NONE = 0 << 0;
    public final static int LFILTER_PROTECTED = 1 << 1;
    public final static int LFILTER_HTTP = 1 << 2;
    public final static int LFILTER_EXCEPTION = 1 << 3;

    private static final Set<String> m_singles = new HashSet<>();
    private static final Object m_singlesLock = new Object();

    public static boolean isFilter(int _filter, int _flag) {
        return (_filter & _flag) == _flag;
    }

    public static void logNativeLevel(int _level, @NonNull MengineTag _category, @NonNull String _msg) {
        switch (_level) {
            case LM_SILENT:
                break;
            case LM_FATAL:
                Log.wtf(_category.toString(), "\uD83D\uDFE5 " + _msg);
                break;
            case LM_MESSAGE_RELEASE:
                Log.w(_category.toString(), "\uD83D\uDCDD " + _msg);
                break;
            case LM_ERROR:
                Log.e(_category.toString(), "\uD83D\uDD34 " + _msg);
                break;
            case LM_WARNING:
                Log.w(_category.toString(), "\uD83D\uDFE1 " + _msg);
                break;
            case LM_MESSAGE:
                Log.i(_category.toString(), "\uD83D\uDCDD " + _msg);
                break;
            case LM_INFO:
                Log.i(_category.toString(), "\uD83D\uDFE2 " + _msg);
                break;
            case LM_DEBUG:
                Log.d(_category.toString(), "\uD83D\uDD0D " + _msg);
                break;
            case LM_VERBOSE:
                Log.v(_category.toString(), _msg);
                break;
        }
    }

    private static String log(int _level, @NonNull MengineTag _category, int _filter, @NonNull String _format, Object ... _args) {
        String message = MengineLog.buildTotalMsg(_format, _args);

        MengineLog.logString(_level, _category, _filter, message);

        return message;
    }

    private static void logString(int _level, @NonNull MengineTag _category, int _filter, String _data) {
        MengineLog.logNativeLevel(_level, _category, _data);

        String thread = MengineUtils.getCurrentThreadName();

        MengineUtils.Code code = MengineUtils.getCurrentThreadCode(6);

        MengineParamLoggerMessage message = new MengineParamLoggerMessage(MengineLoggerMessageSource.MengineLoggerMessageSource_Java, _category, thread, _level, _filter, code.file, code.line, code.method, _data);

        MengineFragmentLogger.INSTANCE.log(message);
    }

    public static String logVerbose(@NonNull MengineTag _category, @NonNull String _format, Object ... _args) {
        if (BuildConfig.DEBUG == false) {
            return "";
        }

        String m = MengineLog.log(LM_VERBOSE, _category, MengineLog.LFILTER_NONE, _format, _args);

        return m;
    }

    public static String logDebug(@NonNull MengineTag _category, @NonNull String _format, Object ... _args) {
        if (BuildConfig.DEBUG == false) {
            return "";
        }

        String m = MengineLog.log(LM_DEBUG, _category, MengineLog.LFILTER_NONE, _format, _args);

        return m;
    }

    public static String logInfo(@NonNull MengineTag _category, @NonNull String _format, Object ... _args) {
        String m = MengineLog.log(LM_INFO, _category, MengineLog.LFILTER_NONE, _format, _args);

        return m;
    }

    public static String logMessage(@NonNull MengineTag _category, @NonNull String _format, Object ... _args) {
        String m = MengineLog.log(LM_MESSAGE, _category, MengineLog.LFILTER_NONE, _format, _args);

        return m;
    }

    public static String logMessageRelease(@NonNull MengineTag _category, @NonNull String _format, Object ... _args) {
        String m = MengineLog.log(LM_MESSAGE_RELEASE, _category, MengineLog.LFILTER_NONE, _format, _args);

        return m;
    }

    public static String logWarning(@NonNull MengineTag _category, @NonNull String _format, Object ... _args) {
        String m = MengineLog.log(LM_WARNING, _category, MengineLog.LFILTER_NONE, _format, _args);

        return m;
    }

    public static String logError(@NonNull MengineTag _category, @NonNull String _format, Object ... _args) {
        String m = MengineLog.log(LM_ERROR, _category, MengineLog.LFILTER_NONE, _format, _args);

        return m;
    }

    public static String logErrorException(@NonNull MengineTag _category, @NonNull String _format, Object ... _args) {
        String m = MengineLog.log(LM_ERROR, _category, MengineLog.LFILTER_EXCEPTION, _format, _args);

        return m;
    }

    public static void logException(@NonNull MengineTag _category, @NonNull Throwable _e, @NonNull Map<String, Object> _attributes) {
        String message = _e.toString();
        String trace = Log.getStackTraceString(_e);
        String lineSeparator = System.lineSeparator();
        MengineLog.logError(_category, "%s%s%s", message, lineSeparator, trace);

        String thread = MengineUtils.getCurrentThreadName();
        
        MengineParamLoggerException exception = new MengineParamLoggerException(_category, _e, thread, _attributes);

        MengineFragmentLogger.INSTANCE.exception(exception);
    }

    public static String logFatal(@NonNull MengineTag _category, @NonNull String _format, Object ... _args) {
        String m = MengineLog.log(LM_FATAL, _category, MengineLog.LFILTER_NONE, _format, _args);

        return m;
    }

    public static String logSingleMessage(@NonNull MengineTag _category, @NonNull String _format, Object ... _args) {
        if (BuildConfig.DEBUG == false) {
            return "";
        }

        String m = MengineLog.buildTotalMsg(_format, _args);

        synchronized (MengineLog.m_singlesLock) {
            if (MengineLog.m_singles.contains(m) == true) {
                return m;
            }

            MengineLog.m_singles.add(m);
        }

        MengineLog.logString(LM_MESSAGE, _category, MengineLog.LFILTER_NONE, m);

        return m;
    }

    public static String logSingleWarning(@NonNull MengineTag _category, @NonNull String _format, Object ... _args) {
        String m = MengineLog.buildTotalMsg(_format, _args);

        synchronized (MengineLog.m_singlesLock) {
            if (MengineLog.m_singles.contains(m) == true) {
                return m;
            }

            MengineLog.m_singles.add(m);
        }

        MengineLog.logString(LM_WARNING, _category, MengineLog.LFILTER_NONE, m);

        return m;
    }

    public static String logSingleError(@NonNull MengineTag _category, @NonNull String _format, Object ... _args) {
        String m = MengineLog.buildTotalMsg(_format, _args);

        synchronized (MengineLog.m_singlesLock) {
            if (MengineLog.m_singles.contains(m) == true) {
                return m;
            }

            MengineLog.m_singles.add(m);
        }

        MengineLog.logString(LM_ERROR, _category, MengineLog.LFILTER_NONE, m);

        return m;
    }

    public static String buildTotalMsg(@NonNull String _format, Object ... _args) {
        if (_args == null || _args.length == 0) {
            return _format;
        }

        try {
            String msg = String.format(_format, _args);

            return msg;
        } catch (final IllegalFormatException e) {
            String error = "Catch illegal format: '" + _format + "' args: '" + Arrays.toString(_args) + "' exception: " + e.getMessage();

            return error;
        }
    }
}
