package org.Mengine.Base;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.core.app.ShareCompat;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;

public class MengineProcedureSendMail implements MengineProcedureInterface {
    private static final MengineTag TAG = MengineTag.of("MNGPSendMail");

    private final String m_email;
    private final String m_subject;
    private final String m_body;
    private final String m_technically;

    public MengineProcedureSendMail(@NonNull String _email, @NonNull String _subject, @NonNull String _body, @NonNull String _technically) {
        this.m_email = _email;
        this.m_subject = _subject;
        this.m_body = _body;
        this.m_technically = _technically;
    }

    @Override
    public boolean execute(@NonNull MengineActivity _activity) {
        MengineLog.logInfo(TAG, "linkingOpenMail mail: %s subject: %s body: %s technically: %s"
            , m_email
            , m_subject
            , m_body
            , m_technically
        );

        MengineApplication application = MengineApplication.INSTANCE;

        application.setState("open.mail", m_email);

        MengineAnalytics.buildEvent("mng_open_mail")
            .addParameterString("mail", m_email)
            .log();

        Context context = application.getApplicationContext();

        ShareCompat.IntentBuilder intentBuilder = new ShareCompat.IntentBuilder(_activity);
        intentBuilder.setType("application/zip");

        StringBuilder body_builder = new StringBuilder(4096);

        String lineSeparator = System.lineSeparator();
        String indent = "        ";

        body_builder.append(lineSeparator);

        if (m_body.isEmpty() == false) {
            body_builder.append(m_body);
            body_builder.append(lineSeparator);
        }

        body_builder.append(lineSeparator);
        body_builder.append("----- Please Describe Your Message Above Here -----").append(lineSeparator);
        body_builder.append(lineSeparator);

        if (m_technically.isEmpty() == false) {
            body_builder.append(m_technically);
            body_builder.append(lineSeparator);
        }

        MengineUtils.buildPrintApplicationInfo(body_builder, indent, application);
        MengineUtils.buildPrintAccountInfo(body_builder, indent, application);
        MengineUtils.buildPrintDeviceInfo(body_builder, indent);

        try {
            boolean hasAccount = MengineNative.AndroidEnvironmentService_hasCurrentAccount();

            if (hasAccount == true) {
                String extraPreferencesFolderName = MengineNative.AndroidEnvironmentService_getExtraPreferencesFolderName();
                String accountFolderName = MengineNative.AndroidEnvironmentService_getCurrentAccountFolderName();

                File filesDir = context.getFilesDir();

                File extraPreferencesFolder = new File(filesDir, extraPreferencesFolderName);
                File accountFolder = new File(extraPreferencesFolder, accountFolderName);

                File accountZipFile = MengineUtils.createTempFile(context, "mng_account_", ".zip");

                if (accountZipFile == null) {
                    MengineLog.logWarning(TAG, "linkingOpenMail invalid create temp file 'mng_account_***.zip' for mail: %s subject: %s"
                        , m_email
                        , m_subject
                    );

                    return false;
                }

                if (MengineUtils.zipFiles(accountFolder, accountZipFile) == true) {
                    Uri accountZIPUri = MengineUtils.getUriForFile(context, accountZipFile);

                    if (accountZIPUri == null) {
                        return false;
                    }

                    MengineLog.logInfo(TAG, "linkingOpenMail attach file '%s' for mail: %s subject: %s"
                        , accountZIPUri
                        , m_email
                        , m_subject
                    );

                    intentBuilder.addStream(accountZIPUri);
                } else {
                    body_builder.append("\n\n[ERROR] invalid zip account folder");

                    MengineLog.logWarning(TAG, "linkingOpenMail invalid zip account folder for mail: %s subject: %s"
                        , m_email
                        , m_subject
                    );
                }
            }

            File logFile = MengineUtils.createTempFile(context, "mng_log_", ".log");

            if (logFile == null) {
                MengineLog.logWarning(TAG, "linkingOpenMail invalid create temp file 'mng_log_***.log' for mail: %s subject: %s"
                    , m_email
                    , m_subject
                );

                return false;
            }

            OutputStreamWriter logFileStream = new OutputStreamWriter(new FileOutputStream(logFile), StandardCharsets.UTF_8);

            logFileStream.write("[BEGIN CURRENT LOG]");
            logFileStream.write(lineSeparator);
            logFileStream.write(lineSeparator);


            if (MengineNative.AndroidEnvironmentService_writeCurrentLogToFile(logFileStream) == true) {
                logFileStream.write(lineSeparator);
                logFileStream.write(lineSeparator);
                logFileStream.write("[END CURRENT LOG]");
                logFileStream.flush();
                logFileStream.close();

                File logZipFile = MengineUtils.createTempFile(context, "mng_log_", ".zip");

                if (logZipFile == null) {
                    MengineLog.logWarning(TAG, "linkingOpenMail invalid create temp file 'mng_log_***.zip' for mail: %s subject: %s"
                        , m_email
                        , m_subject
                    );

                    return false;
                }

                if (MengineUtils.zipFiles(logFile, logZipFile) == true) {
                    Uri logZipFileUri = MengineUtils.getUriForFile(context, logZipFile);

                    if (logZipFileUri == null) {
                        return false;
                    }

                    MengineLog.logInfo(TAG, "linkingOpenMail attach file '%s' for mail: %s subject: %s"
                        , logZipFileUri
                        , m_email
                        , m_subject
                    );

                    intentBuilder.addStream(logZipFileUri);
                } else {
                    body_builder.append("\n\n[ERROR] invalid zip current log file");

                    MengineLog.logMessage(TAG, "linkingOpenMail invalid zip current log file for mail: %s subject: %s"
                        , m_email
                        , m_subject
                    );
                }
            } else {
                logFileStream.close();

                body_builder.append("\n\n[ERROR] invalid write current log file");

                MengineLog.logMessage(TAG, "linkingOpenMail invalid write current log file for mail: %s subject: %s"
                    , m_email
                    , m_subject
                );
            }

            File oldLogFile = MengineUtils.createTempFile(context, "mng_old_log_", ".log");

            if (oldLogFile == null) {
                MengineLog.logWarning(TAG, "linkingOpenMail invalid create temp file 'mng_old_log_***.log' for mail: %s subject: %s"
                    , m_email
                    , m_subject
                );

                return false;
            }

            OutputStreamWriter oldLogFileStream = new OutputStreamWriter(new FileOutputStream(oldLogFile), StandardCharsets.UTF_8);

            oldLogFileStream.write("[BEGIN OLD LOG]");
            oldLogFileStream.write(lineSeparator);
            oldLogFileStream.write(lineSeparator);

            if (MengineNative.AndroidEnvironmentService_writeOldLogToFile(oldLogFileStream) == true) {
                oldLogFileStream.write(lineSeparator);
                oldLogFileStream.write(lineSeparator);
                oldLogFileStream.write("[END OLD LOG]");
                oldLogFileStream.flush();
                oldLogFileStream.close();

                File oldLogZipFile = MengineUtils.createTempFile(context, "mng_old_log_", ".zip");

                if (oldLogZipFile != null && MengineUtils.zipFiles(oldLogFile, oldLogZipFile) == true) {
                    Uri oldLogZipFileUri = MengineUtils.getUriForFile(context, oldLogZipFile);

                    if (oldLogZipFileUri == null) {
                        return false;
                    }

                    MengineLog.logInfo(TAG, "linkingOpenMail attach file '%s' for mail: %s subject: %s"
                        , oldLogZipFileUri
                        , m_email
                        , m_subject
                    );

                    intentBuilder.addStream(oldLogZipFileUri);
                } else {
                    body_builder.append("\n\n[ERROR] invalid zip old log file");

                    MengineLog.logMessage(TAG, "linkingOpenMail invalid zip old log file for mail: %s subject: %s"
                        , m_email
                        , m_subject
                    );
                }
            } else {
                oldLogFileStream.close();

                body_builder.append("\n\nNOT_FOUND_OLD_LOG");

                MengineLog.logMessage(TAG, "linkingOpenMail not found old log file for mail: %s subject: %s"
                    , m_email
                    , m_subject
                );
            }

            MengineFileLoggerService fileLoggerService = application.getService(MengineFileLoggerService.class);

            if (fileLoggerService != null) {
                File logFileAndroid = fileLoggerService.flushLogFile();

                if (logFileAndroid != null && logFileAndroid.exists() == true) {
                    File fileLoggerZipFile = MengineUtils.createTempFile(context, "mng_android_log_", ".zip");

                    if (fileLoggerZipFile != null && MengineUtils.zipFiles(logFileAndroid, fileLoggerZipFile) == true) {
                        Uri fileLoggerZipFileUri = MengineUtils.getUriForFile(context, fileLoggerZipFile);

                        if (fileLoggerZipFileUri == null) {
                            return false;
                        }

                        MengineLog.logInfo(TAG, "linkingOpenMail attach android log file '%s' for mail: %s subject: %s",
                            fileLoggerZipFileUri,
                            m_email,
                            m_subject
                        );

                        intentBuilder.addStream(fileLoggerZipFileUri);
                    } else {
                        body_builder.append("\n\n[ERROR] invalid zip file logger android log file");

                        MengineLog.logMessage(TAG, "linkingOpenMail invalid zip file logger android log file for mail: %s subject: %s",
                            m_email,
                            m_subject
                        );
                    }
                } else {
                    body_builder.append("\n\nNOT_FOUND_FILE_LOGGER_LOG");

                    MengineLog.logMessage(TAG, "linkingOpenMail not found file logger android log file for mail: %s subject: %s",
                        m_email,
                        m_subject
                    );
                }

                File oldLogFileAndroid = fileLoggerService.getOldLogFile();

                if (oldLogFileAndroid != null && oldLogFileAndroid.exists()) {
                    File oldFileLoggerZipFile = MengineUtils.createTempFile(context, "mng_android_old_log_", ".zip");

                    if (oldFileLoggerZipFile != null && MengineUtils.zipFiles(oldLogFileAndroid, oldFileLoggerZipFile) == true) {
                        Uri oldFileLoggerZipFileUri = MengineUtils.getUriForFile(context, oldFileLoggerZipFile);

                        if (oldFileLoggerZipFileUri == null) {
                            return false;
                        }

                        MengineLog.logInfo(TAG, "linkingOpenMail attach android old log file '%s' for mail: %s subject: %s",
                            oldFileLoggerZipFileUri,
                            m_email,
                            m_subject
                        );

                        intentBuilder.addStream(oldFileLoggerZipFileUri);
                    } else {
                        body_builder.append("\n\n[ERROR] invalid zip file logger android old log file");

                        MengineLog.logMessage(TAG, "linkingOpenMail invalid zip file logger android old log file for mail: %s subject: %s",
                            m_email,
                            m_subject
                        );
                    }
                } else {
                    body_builder.append("\n\nNOT_FOUND_FILE_LOGGER_OLD_LOG");

                    MengineLog.logMessage(TAG, "linkingOpenMail not found file logger android old log file for mail: %s subject: %s",
                        m_email,
                        m_subject
                    );
                }
            } else {
                body_builder.append("\n\nNOT_FOUND_FILE_LOGGER_SERVICE");

                MengineLog.logMessage(TAG, "linkingOpenMail not found file logger service for mail: %s subject: %s",
                    m_email,
                    m_subject
                );
            }
        } catch (IOException e) {
            body_builder.append("\n\n[ERROR] invalid attaches file");

            MengineLog.logError(TAG, "[ERROR] linkingOpenMail failed attaches file mail: %s subject: %s exception: %s"
                , m_email
                , m_subject
                , e.getMessage()
            );
        }

        String full_body = body_builder.toString();

        intentBuilder.setEmailTo(new String[] { m_email });
        intentBuilder.setSubject(m_subject);
        intentBuilder.setText(full_body);
        intentBuilder.setChooserTitle("Send Email");

        Intent chooser = intentBuilder.createChooserIntent();

        try {
            _activity.startActivity(chooser);
        } catch (final ActivityNotFoundException e) {
            MengineLog.logError(TAG, "[ERROR] linkingOpenMail failed start mail: %s subject: %s body: %s exception: %s"
                , m_email
                , m_subject
                , full_body
                , e.getMessage()
            );

            return false;
        }

        return true;
    }

    static {
        MengineFactoryManager.registerClazz("sendMail", MengineProcedureSendMail.class, String.class, String.class, String.class, String.class);
    }
}
