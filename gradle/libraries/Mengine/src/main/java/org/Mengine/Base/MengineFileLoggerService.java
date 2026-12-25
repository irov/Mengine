package org.Mengine.Base;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

public class MengineFileLoggerService extends MengineService implements MengineListenerApplication, MengineListenerActivity, MengineListenerLogger {
    public static final String SERVICE_NAME = "FileLogger";
    public static final boolean SERVICE_EMBEDDING = true;

    private static final String PREFERENCE_LOG_FILE_PATH = "mengine.file_logger.log_file_path";

    private File m_logFile;
    private File m_oldLogFile;
    private FileWriter m_writer;

    public synchronized File getOldLogFile() {
        return m_oldLogFile;
    }

    @Nullable
    public File flushLogFile() {
        try {
            synchronized (this) {
                if (m_writer == null) {
                    return null;
                }

                m_writer.flush();

                return m_logFile;
            }
        } catch (IOException e) {
            this.logException(e, Map.of("operation", "flushLogFile"));

            return null;
        }
    }

    private static void copyFile(File _source, File _dest) throws IOException {
        try (FileInputStream sourceStream = new FileInputStream(_source);
             FileOutputStream destStream = new FileOutputStream(_dest);
             FileChannel sourceChannel = sourceStream.getChannel();
             FileChannel destChannel = destStream.getChannel()) {
            long size = sourceChannel.size();
            long position = 0;

            while (position < size) {
                long copied = destChannel.transferFrom(sourceChannel, position, size - position);

                if (copied == 0) {
                    throw new IOException("incomplete log file copy");
                }

                position += copied;
            }
        }
    }

    private File openOldLogFile(@NonNull Context _context) {
        String previousLogFilePath = MenginePreferences.getPreferenceString(PREFERENCE_LOG_FILE_PATH, null);

        if (previousLogFilePath == null) {
            return null;
        }

        File previousLogFile = new File(previousLogFilePath);

        if (previousLogFile.exists() == false ) {
            return null;
        }

        if (previousLogFile.length() == 0) {
            return null;
        }

        File oldLogFile = MengineUtils.createTempFile(_context, "mng_old_log_", ".log");

        if (oldLogFile == null) {
            this.logWarning("invalid create old log file");

            return null;
        }

        try {
            MengineFileLoggerService.copyFile(previousLogFile, oldLogFile);

            this.logInfo("saved previous log file as old log: %s -> %s", previousLogFilePath, oldLogFile.getAbsolutePath());
        } catch (IOException e) {
            this.logException(e, Map.of("source", previousLogFilePath, "dest", oldLogFile.getAbsolutePath()));

            return null;
        }

        return oldLogFile;
    }

    private File openLogFile(@NonNull Context _context) {
        File logFile = MengineUtils.createTempFile(_context, "mng_log_", ".log");

        if (logFile == null) {
            this.logWarning("invalid create log file");

            return null;
        }

        String logFileAbsolutePath = logFile.getAbsolutePath();

        MenginePreferences.setPreferenceString(PREFERENCE_LOG_FILE_PATH, logFileAbsolutePath);

        return logFile;
    }

    @Override
    public synchronized void onAppInit(@NonNull MengineApplication _application, boolean _isMainProcess) throws MengineServiceInvalidInitializeException {
        if (_isMainProcess == false) {
            return;
        }

        Context context = _application.getApplicationContext();

        m_oldLogFile = this.openOldLogFile(context);

        m_logFile = this.openLogFile(context);

        if (m_logFile == null) {
            return;
        }

        try {
            m_writer = new FileWriter(m_logFile, true);
        } catch (IOException e) {
            this.logException(e, Map.of("file", m_logFile.getAbsolutePath()));
        }
    }

    @Override
    public synchronized void onAppFinalize(@NonNull MengineApplication _application) {
        super.onAppFinalize(_application);

        if (m_writer != null) {
            try {
                m_writer.close();
            } catch (IOException ignored) {
                // ignore
            }

            m_writer = null;
        }

        m_logFile = null;
        m_oldLogFile = null;
    }

    @Override
    public void onPause(@NonNull MengineActivity _activity) {
        this.flushLogFile();
    }

    private synchronized void writeLine(String _line) {
        if (m_writer == null) {
            return;
        }

        try {
            m_writer.write(_line);
            String lineSeparator = System.lineSeparator();
            m_writer.write(lineSeparator);
        } catch (IOException ignored) {
            // ignore
        }
    }

    private static final DateTimeFormatter TS_FORMAT =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
            .withZone(ZoneId.systemDefault());

    private static String makeTimestamp() {
        long now = MengineUtils.getTimestamp();
        Instant instant = Instant.ofEpochMilli(now);
        String timestamp = TS_FORMAT.format(instant);
        return timestamp;
    }

    @Override
    public void onMengineLog(@NonNull MengineApplication _application, @NonNull MengineParamLoggerMessage _message) {
        if (_message.MESSAGE_SOURCE != MengineLoggerMessageSource.MengineLoggerMessageSource_Java) {
            return;
        }

        String timestamp = MengineFileLoggerService.makeTimestamp();

        String line = String.format(Locale.US, "%s [%s] |%s| %s"
            , timestamp
            , _message.MESSAGE_CATEGORY
            , _message.MESSAGE_THREAD
            , _message.MESSAGE_DATA);

        this.writeLine(line);
    }

    @Override
    public void onMengineException(@NonNull MengineApplication _application, @NonNull MengineParamLoggerException _exception) {
        String timestamp = MengineFileLoggerService.makeTimestamp();

        String line = String.format(Locale.US, "%s [EXCEPTION] %s: %s"
            , timestamp
            , _exception.EXCEPTION_CATEGORY
            , _exception.EXCEPTION_THROWABLE);

        this.writeLine(line);
    }
}
