package org.Mengine.Base;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.Map;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

public class MengineWebViewService extends MengineService implements MengineListenerApplication {
    public static final String SERVICE_NAME = "WebView";
    public static final boolean SERVICE_EMBEDDING = true;
    private final ArrayBlockingQueue<MengineWebViewEvent> m_events = new ArrayBlockingQueue<>(256);
    private final Handler m_ui;
    private MengineWebViewActivityContent m_content;
    private boolean m_assetsEnabled;
    private long m_documentSequence;
    private String m_documentGeneration = "";
    private long m_binding;
    private volatile JSONObject m_status = new JSONObject();

    private Consumer<JSONObject> m_resultCallback;

    public MengineWebViewService() {
        Looper mainLooper = Looper.getMainLooper();
        m_ui = new Handler(mainLooper);
    }

    public void setWebViewResultCallback(Consumer<JSONObject> _callback) {
        m_resultCallback = _callback;
    }

    @Override
    public void onAppTerminate(@NonNull MengineApplication _application) {
        m_documentGeneration = "";
        this.onWebViewDocumentClosed();
    }

    @Override
    public void onAppFinalize(@NonNull MengineApplication _application) {
        m_ui.removeCallbacksAndMessages(null);
        m_content = null;
        m_resultCallback = null;
        m_events.clear();
        m_status = new JSONObject();

        super.onAppFinalize(_application);
    }

    private static native int unprotectAsset(byte[] _data);

    // The engine must wait for an in-flight JNI call before it finalizes SecureService.
    public final synchronized void setWebViewAssetsEnabled(boolean _enabled) {
        m_assetsEnabled = _enabled;
    }

    final synchronized int unprotectWebViewAsset(String _path, byte[] _data) {
        if (m_assetsEnabled == false) {
            return -1;
        }

        int length = MengineWebViewService.unprotectAsset(_data);

        if (length < 0) {
            this.logError("Cannot decode WebView asset '%s'", _path);

            return -1;
        }

        return length;
    }

    public void attachWebView(MengineWebViewActivityContent _content) {
        m_content = _content;
        m_status = new JSONObject();
        JSONObject event = new JSONObject();
        String binding = Long.toString(++m_binding);
        try {
            event.put("binding", binding);
        } catch (JSONException error) {
            throw new IllegalStateException(error);
        }

        this.queueWebViewEvent(MengineWebViewEvent.ATTACH, event);
    }

    public void detachWebView(MengineWebViewActivityContent _content) {
        if (m_content != _content) {
            return;
        }

        m_content = null;
        m_documentGeneration = "";
        this.onWebViewDocumentClosed();
        m_status = new JSONObject();
        this.queueWebViewEvent(MengineWebViewEvent.DETACH, null);
    }

    public long nextWebViewDocument() {
        m_documentGeneration = "";
        this.onWebViewDocumentClosed();

        long documentSequence = ++m_documentSequence;

        return documentSequence;
    }

    public byte[] getWebViewHandlerNames() {
        JSONArray names = new JSONArray();
        String[] handlers = this.getWebViewHandlers();

        for (String name : handlers) {
            names.put(name);
        }

        String json = MengineUtils.jsonStringFromJSONArray(names);

        if (json == null) {
            json = "[]";
        }

        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);

        return bytes;
    }

    public void connectWebViewDocument(String _generation) {
        m_documentGeneration = _generation;
    }

    public String getWebViewDocumentGeneration() {
        return m_documentGeneration;
    }

    protected String[] getWebViewHandlers() {
        String[] handlers = new String[0];

        return handlers;
    }

    protected void onWebViewRequest(String _method, String _generation, String _id, JSONObject _arguments) {
        this.completeWebViewRequest(_generation, _id, null, "Unknown native handler");
    }

    protected void onWebViewDocumentClosed() {
        //Empty
    }

    protected void onWebViewExternalNavigation(String _url) {
        //Empty
    }

    protected void completeWebViewRequest(String _generation, String _id, Object _result, String _error) {
        JSONObject event = new JSONObject();
        Object value = _result == null ? JSONObject.NULL : _result;
        try {
            event.put("generation", _generation);
            event.put("id", _id);
            event.put("result", value);
            event.put("error", _error);
        } catch (JSONException exception) {
            throw new IllegalArgumentException(exception);
        }

        this.queueWebViewEvent(MengineWebViewEvent.COMPLETE_REQUEST, event);
    }

    public void queueWebViewEvent(int _id, @Nullable JSONObject _data) {
        MengineWebViewEvent event = new MengineWebViewEvent(_id, _data);

        if (m_events.offer(event) == true) {
            return;
        }

        this.logError("WebView event queue overflow");
        m_ui.post(() -> {
            MengineWebViewActivityContent content = m_content;

            if (content == null) {
                MengineApplication application = this.getMengineApplication();
                if (application.quit() == false) {
                    application.terminateProcess();
                }

                return;
            }

            MengineActivity activity = content.getMengineActivity();
            activity.linkingQuitApplication();
        });
    }

    public boolean isWebViewQuitRequested() {
        MengineApplication application = this.getMengineApplication();

        if (application.isQuitRequested() == true) {
            return true;
        }

        Thread thread = Thread.currentThread();

        if (thread.isInterrupted() == true) {
            return true;
        }

        return false;
    }

    @Nullable
    public MengineWebViewEvent waitWebViewEvent(long _timeout) {
        boolean quitRequested = this.isWebViewQuitRequested();

        if (quitRequested == false) {
            MengineApplication application = this.getMengineApplication();
            quitRequested = MenginePlatformEventQueue.processEvents(application);
        }

        if (quitRequested == true) {
            MengineWebViewEvent event = new MengineWebViewEvent(MengineWebViewEvent.QUIT, null);

            return event;
        }

        MengineWebViewEvent event;
        try {
            event = m_events.poll(_timeout, TimeUnit.MILLISECONDS);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();

            event = new MengineWebViewEvent(MengineWebViewEvent.QUIT, null);
        }

        return event;
    }

    public void postWebViewCommand(byte[] _json) {
        JSONObject command;
        String binding;
        try {
            String data = new String(_json, StandardCharsets.UTF_8);
            JSONObject envelope = new JSONObject(data);
            command = envelope.getJSONObject("command");
            binding = envelope.getString("binding");
        } catch (JSONException error) {
            throw new IllegalArgumentException(error);
        }

        m_ui.post(() -> {
            String kind = command.optString("kind");

            if ("logsResult".equals(kind) == true) {
                this.onWebViewResult(command);

                return;
            }

            MengineWebViewActivityContent content = m_content;

            if (content == null) {
                return;
            }

            String currentBinding = Long.toString(m_binding);

            if (binding.equals(currentBinding) == false) {
                return;
            }

            if ("status".equals(kind) == true) {
                m_status = command;

                return;
            }

            if ("request".equals(kind) == true) {
                String generation = command.optString("generation");

                if (m_documentGeneration.equals(generation) == false) {
                    return;
                }

                String method = command.optString("method");
                String id = command.optString("id");
                JSONObject arguments = command.optJSONObject("arguments");
                this.onWebViewRequest(method, generation, id, arguments);

                return;
            }

            if ("external".equals(kind) == true) {
                String url = command.optString("url");
                this.onWebViewExternalNavigation(url);

                return;
            }

            content.handleWebViewCommand(command);
        });
    }

    public void onWebViewRuntimeFailed() {
        MenginePlatformEventQueue.close();

        m_ui.post(() -> {
            MengineWebViewActivityContent content = m_content;

            if (content == null) {
                MengineApplication application = this.getMengineApplication();
                MengineServiceInvalidInitializeException error = new MengineServiceInvalidInitializeException("WebView runtime initialization failed");
                Map<String, Object> properties = Map.of();
                application.invalidInitialize(error, properties);

                return;
            }

            MengineTag tag = this.getServiceTag();
            MengineLog.logErrorException(tag, "Cannot initialize the WebView runtime");

            MengineActivity activity = content.getMengineActivity();
            activity.finishWithAlertDialog("Cannot initialize the WebView runtime");
        });
    }

    protected MengineWebViewActivityContent getWebViewContent() {
        return m_content;
    }

    protected MengineActivity getWebViewActivity() {
        if (m_content == null) {
            return null;
        }

        MengineActivity activity = m_content.getMengineActivity();

        return activity;
    }

    protected void onWebViewResult(JSONObject _result) {
        if (m_resultCallback == null) {
            return;
        }

        m_resultCallback.accept(_result);
    }

    public JSONObject getWebViewStatus() {
        JSONObject status = m_status;

        return status;
    }

    @Override
    public void onAppLowMemory(@NonNull MengineApplication _application) {
        this.queueMemoryEvent(-1);
    }

    @Override
    public void onAppTrimMemory(@NonNull MengineApplication _application, int _level) {
        this.queueMemoryEvent(_level);
    }

    private void queueMemoryEvent(int _level) {
        JSONObject event = new JSONObject();
        try {
            event.put("level", _level);
        } catch (JSONException error) {
            throw new IllegalArgumentException(error);
        }

        this.queueWebViewEvent(MengineWebViewEvent.MEMORY, event);
    }
}
