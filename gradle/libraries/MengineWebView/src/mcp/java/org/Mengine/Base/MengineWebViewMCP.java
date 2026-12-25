package org.Mengine.Base;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.view.PixelCopy;
import android.view.Window;
import android.webkit.WebView;
import android.webkit.WebViewRenderProcess;

import androidx.annotation.NonNull;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;

public final class MengineWebViewMCP extends MengineService implements MengineListenerApplication, MengineListenerActivity, MengineWebViewMCPTransport.HandlerInterface {
    public static final String SERVICE_NAME = "WebViewMCP";
    public static final boolean SERVICE_EMBEDDING = false;

    private static final int MAX_SNAPSHOT_PIXELS = 8 * 1024 * 1024;
    private static final int MAX_SNAPSHOT_BYTES = 8 * 1024 * 1024;

    private MengineWebViewService m_webView;
    private MengineWebViewMCPTransport m_mcp;

    @Override
    public void onAppCreate(@NonNull MengineApplication _application) throws MengineServiceInvalidInitializeException {
        m_webView = this.getService(MengineWebViewService.class);

        if (m_webView == null) {
            throw new MengineServiceInvalidInitializeException("WebView MCP requires the WebView service");
        }

        m_webView.setWebViewResultCallback(this::onWebViewResult);
    }

    @Override
    public void onAppTerminate(@NonNull MengineApplication _application) {
        if (m_mcp != null) {
            m_mcp.stop();
            m_mcp = null;
        }

        if (m_webView == null) {
            return;
        }

        m_webView.setWebViewResultCallback(null);
    }

    @Override
    public void onCreate(@NonNull MengineActivity _activity, Bundle _savedInstanceState) {
        Intent intent = _activity.getIntent();
        this.startMCP(intent);
    }

    @Override
    public void onNewIntent(@NonNull MengineActivity _activity, Intent _intent) {
        this.startMCP(_intent);
    }

    public void startMCP(Intent _intent) {
        if (m_mcp != null) {
            return;
        }

        String host = _intent.getStringExtra("mengine.mcp.host");

        if (host == null) {
            return;
        }

        String port = _intent.getStringExtra("mengine.mcp.port");

        if (port == null) {
            return;
        }

        String token = _intent.getStringExtra("mengine.mcp.token");

        if (token == null) {
            return;
        }

        if (MengineWebViewMCP.isMCPPermitted() == false) {
            this.logError("WebView MCP intent ignored: allow it with 'adb shell setprop debug.mengine.mcp 1'");

            return;
        }

        int portNumber;
        try {
            portNumber = Integer.parseInt(port);
        } catch (NumberFormatException error) {
            this.logError("Invalid WebView MCP port: %s", port);

            return;
        }

        if (portNumber <= 0) {
            return;
        }

        if (portNumber > 65535) {
            return;
        }

        MengineWebViewMCPTransport transport = new MengineWebViewMCPTransport(this);
        transport.start(host, portNumber, token);
        m_mcp = transport;
    }

    private static boolean isMCPPermitted() {
        Process process;
        try {
            Runtime runtime = Runtime.getRuntime();
            String[] command = {"getprop", "debug.mengine.mcp"};
            process = runtime.exec(command);
        } catch (IOException error) {
            return false;
        }

        String value;
        try {
            InputStream stream = process.getInputStream();
            InputStreamReader streamReader = new InputStreamReader(stream);

            try (BufferedReader reader = new BufferedReader(streamReader)) {
                value = reader.readLine();
            }
        } catch (IOException error) {
            return false;
        } finally {
            process.destroy();
        }

        if ("1".equals(value) == false) {
            return false;
        }

        return true;
    }

    @Override
    public void onWebViewMCPTransportRequest(String _method, JSONObject _params, int _id) throws JSONException {
        MengineActivity activity = m_webView.getWebViewActivity();
        MengineWebViewActivityContent content = m_webView.getWebViewContent();
        WebView browser = content == null ? null : content.getBrowser();

        switch (_method) {
            case "script_call": {
                String name = _params.getString("name");

                switch (name) {
                    case "webview.status": {
                        JSONObject state = m_webView.getWebViewStatus();
                        JSONObject report = state.optJSONObject("report");
                        JSONObject status;
                        if (report == null) {
                            status = new JSONObject();
                        } else {
                            String json = MengineUtils.jsonStringFromJSONObject(report);

                            if (json == null) {
                                throw new JSONException("Cannot serialize WebView status report");
                            }

                            status = new JSONObject(json);
                        }

                        boolean documentReady = state.optBoolean("documentReady");
                        status.put("documentReady", documentReady);
                        boolean appReady = state.optBoolean("appReady");
                        status.put("appReady", appReady);
                        String generation = state.optString("generation");
                        status.put("generation", generation);
                        boolean runtimeTimer = state.optBoolean("runtimeTimer");
                        status.put("runtimeTimer", runtimeTimer);
                        boolean complete = status.optBoolean("complete", true) && appReady;
                        status.put("complete", complete);
                        m_mcp.reply(_id, status);
                        break;
                    }
                    case "webview.reload": {
                        m_webView.queueWebViewEvent(MengineWebViewEvent.RELOAD, null);
                        JSONObject result = new JSONObject();
                        result.put("loading", true);
                        m_mcp.reply(_id, result);
                        break;
                    }
                    case "webview.recreate": {
                        if (activity == null) {
                            m_mcp.error(_id, "no Activity");
                            break;
                        }

                        activity.recreate();
                        JSONObject result = new JSONObject();
                        result.put("recreating", true);
                        m_mcp.reply(_id, result);
                        break;
                    }
                    case "webview.evaluate": {
                        if (browser == null) {
                            m_mcp.error(_id, "no Activity");
                            break;
                        }

                        JSONObject arguments = _params.getJSONObject("arguments");
                        String script = arguments.getString("script");
                        MengineWebViewMCPTransport transport = m_mcp;
                        browser.evaluateJavascript(script, _value -> {
                            transport.reply(_id, _value);
                        });
                        break;
                    }
                    case "webview.terminateRenderer": {
                        boolean terminated = false;

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && browser != null) {
                            WebViewRenderProcess renderer = browser.getWebViewRenderProcess();

                            if (renderer != null) {
                                terminated = renderer.terminate();
                            }
                        }

                        JSONObject result = new JSONObject();
                        result.put("terminated", terminated);
                        m_mcp.reply(_id, result);
                        break;
                    }
                    default: {
                        m_mcp.error(_id, "unknown native WebView handler");
                        break;
                    }
                }
                break;
            }
            case "logs_read": {
                long after = _params.optLong("after", 0);
                after = Math.max(0, after);
                int limit = _params.optInt("limit", 500);

                if (limit <= 0) {
                    m_mcp.error(_id, "limit must be positive");

                    break;
                }

                limit = Math.min(limit, 5000);
                JSONObject event = new JSONObject();
                String requestId = Integer.toString(_id);
                event.put("id", requestId);
                event.put("after", after);
                event.put("limit", limit);
                m_webView.queueWebViewEvent(MengineWebViewEvent.LOGS_READ, event);
                break;
            }
            case "frame_capture": {
                if (this.captureFrame(_id, activity, browser) == false) {
                    m_mcp.error(_id, "WebView frame unavailable");
                }

                break;
            }
            case "app_stop": {
                JSONObject result = new JSONObject();
                result.put("stopped", true);
                m_mcp.reply(_id, result);
                m_mcp.afterReplies(() -> {
                    if (activity != null) {
                        activity.linkingQuitApplication();
                    } else {
                        MengineApplication application = this.getMengineApplication();
                        application.quit();
                    }
                });
                break;
            }
            default: {
                m_mcp.error(_id, "unsupported native WebView method");
                break;
            }
        }
    }

    public void onWebViewResult(JSONObject _result) {
        if (m_mcp == null) {
            return;
        }

        String requestId = _result.optString("id");
        int id = Integer.parseInt(requestId);
        JSONObject response = _result.optJSONObject("result");
        m_mcp.reply(id, response);
    }

    private boolean captureFrame(int _id, MengineActivity _activity, WebView _browser) {
        if (_activity == null) {
            return false;
        }

        if (_browser == null) {
            return false;
        }

        String generation = m_webView.getWebViewDocumentGeneration();

        if (generation.isEmpty() == true) {
            return false;
        }

        int width = _browser.getWidth();

        if (width <= 0) {
            return false;
        }

        int height = _browser.getHeight();

        if (height <= 0) {
            return false;
        }

        long pixels = (long)width * height;

        if (pixels > MAX_SNAPSHOT_PIXELS) {
            return false;
        }

        Handler handler = _browser.getHandler();

        if (handler == null) {
            return false;
        }

        int[] location = new int[2];
        _browser.getLocationInWindow(location);

        int left = location[0];
        int top = location[1];
        int right = left + width;
        int bottom = top + height;
        Rect bounds = new Rect(left, top, right, bottom);
        Window window = _activity.getWindow();

        Bitmap image;
        try {
            image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        } catch (OutOfMemoryError error) {
            this.logError("Cannot allocate WebView snapshot: %s", error.getMessage());

            return false;
        }

        // WebView.draw on a software canvas omits hardware-accelerated game content.
        MengineWebViewMCPTransport transport = m_mcp;
        try {
            PixelCopy.request(window, bounds, image, _result -> {
                try {
                    if (transport != m_mcp) {
                        return;
                    }

                    String currentGeneration = m_webView.getWebViewDocumentGeneration();

                    if (generation.equals(currentGeneration) == false) {
                        transport.error(_id, "WebView document changed during capture");

                        return;
                    }

                    if (_result != PixelCopy.SUCCESS) {
                        String message = "Cannot capture WebView frame, PixelCopy returned " + _result;
                        transport.error(_id, message);

                        return;
                    }

                    this.replyFrame(_id, image);
                } finally {
                    image.recycle();
                }
            }, handler);
        } catch (IllegalArgumentException | OutOfMemoryError error) {
            image.recycle();
            this.logError("Cannot request WebView snapshot: %s", error.getMessage());

            return false;
        }

        return true;
    }

    private void replyFrame(int _id, Bitmap _image) {
        byte[] bytes;
        try {
            ByteArrayOutputStream stream = new ByteArrayOutputStream();
            int quality = 100;
            if (_image.compress(Bitmap.CompressFormat.PNG, quality, stream) == false) {
                m_mcp.error(_id, "Cannot encode WebView frame");

                return;
            }

            if (stream.size() > MAX_SNAPSHOT_BYTES) {
                m_mcp.error(_id, "WebView frame exceeds attachment limit");

                return;
            }

            bytes = stream.toByteArray();
        } catch (OutOfMemoryError error) {
            m_mcp.error(_id, "Insufficient memory for WebView frame");

            return;
        }

        JSONObject response = new JSONObject();
        try {
            int width = _image.getWidth();
            response.put("width", width);
            int height = _image.getHeight();
            response.put("height", height);
            JSONObject attachment = new JSONObject();
            attachment.put("size", bytes.length);
            attachment.put("mimeType", "image/png");
            response.put("attachment", attachment);
        } catch (JSONException error) {
            String message = error.toString();
            m_mcp.error(_id, message);

            return;
        }

        m_mcp.reply(_id, response);
        m_mcp.binary(_id, bytes);
    }

    @Override
    public void onWebViewMCPTransportDisconnect() {
        MengineActivity activity = m_webView.getWebViewActivity();

        if (activity != null) {
            activity.linkingQuitApplication();
        } else {
            MengineApplication application = this.getMengineApplication();
            application.quit();
        }
    }
}
