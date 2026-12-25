package org.Mengine.Base;

import android.content.Intent;
import android.content.res.AssetManager;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.net.http.SslError;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.SslErrorHandler;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.RelativeLayout;
import android.widget.TextView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.webkit.WebViewAssetLoader;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import org.Mengine.Base.MengineActivity.ELifecycleState;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class MengineWebViewActivityContent extends MengineActivityContent {
    private static final MengineTag TAG = MengineTag.of("MNGWebView");
    private static final String ORIGIN = "https://mengine.localhost";
    private static final int WEBVIEW_NATIVE_SAFE_AREA_VERSION = 144;

    private WebView m_webView;
    private TextView m_overlay;
    private long m_document;
    private boolean m_safeAreaFallback;
    private boolean m_documentCommitted;
    private boolean m_navigationFailed;

    public MengineWebViewActivityContent(MengineActivity _activity) {
        super(_activity);
    }

    public WebView getBrowser() {
        WebView browser = m_webView;

        return browser;
    }

    protected MengineWebViewService getWebViewService() {
        MengineWebViewService service = m_activity.getService(MengineWebViewService.class);

        return service;
    }

    @Override
    public boolean isDevelopmentMode() {
        return BuildConfig.DEBUG;
    }

    @Override
    public String getCompanyName() {
        return BuildConfig.MENGINE_WEBVIEW_COMPANY;
    }

    @Override
    public String getProjectName() {
        ApplicationInfo applicationInfo = m_activity.getApplicationInfo();
        PackageManager packageManager = m_activity.getPackageManager();
        CharSequence label = applicationInfo.loadLabel(packageManager);
        String name = label.toString();

        return name;
    }

    @Override
    public int getProjectVersion() {
        MengineApplication application = (MengineApplication)m_activity.getApplication();
        int version = application.getVersionCode();

        return version;
    }

    @Override
    public Surface getSurface() {
        return null;
    }

    private static boolean trusted(Uri _uri) {
        String scheme = _uri.getScheme();

        if ("https".equals(scheme) == false) {
            return false;
        }

        String host = _uri.getHost();

        if ("mengine.localhost".equals(host) == false) {
            return false;
        }

        int port = _uri.getPort();

        if (port != -1 && port != 443) {
            return false;
        }

        String userInfo = _uri.getUserInfo();

        if (userInfo != null) {
            return false;
        }

        return true;
    }

    @Override
    public void showKeyboard() {
        m_activity.postCommand(() -> {
            if (m_webView == null) {
                return;
            }

            Window window = m_activity.getWindow();
            WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, m_webView);

            if (controller == null) {
                return;
            }

            int ime = WindowInsetsCompat.Type.ime();
            controller.show(ime);
        });
    }

    @Override
    public void hideKeyboard() {
        m_activity.postCommand(() -> {
            if (m_webView == null) {
                return;
            }

            Window window = m_activity.getWindow();
            WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, m_webView);

            if (controller == null) {
                return;
            }

            int ime = WindowInsetsCompat.Type.ime();
            controller.hide(ime);
        });
    }

    @Override
    public boolean isShowKeyboard() {
        Window window = m_activity.getWindow();
        View decorView = window.getDecorView();
        WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(decorView);

        if (insets == null) {
            return false;
        }

        int ime = WindowInsetsCompat.Type.ime();
        if (insets.isVisible(ime) == false) {
            return false;
        }

        return true;
    }

    @Override
    public void finishWithAlertDialog(String _format, Object ... _args) {
        String title = this.getProjectName();

        MengineUI.finishActivityWithAlertDialog(m_activity, title, _format, _args);
    }

    @Override
    public void onActivityCreate(RelativeLayout _contentView) {
        Window window = m_activity.getWindow();
        WindowCompat.enableEdgeToEdge(window);
        ViewCompat.setOnApplyWindowInsetsListener(_contentView, (_view, _windowInsets) -> {
            int ime = WindowInsetsCompat.Type.ime();
            Insets keyboard = _windowInsets.getInsets(ime);
            _view.setPadding(keyboard.left, keyboard.top, keyboard.right, keyboard.bottom);
            WebView browser = m_webView;

            if (m_safeAreaFallback == true && browser != null) {
                browser.post(this::updateSafeArea);
            }

            WindowInsetsCompat.Builder builder = new WindowInsetsCompat.Builder(_windowInsets);
            builder.setInsets(ime, Insets.NONE);
            WindowInsetsCompat consumed = builder.build();

            return consumed;
        });
        this.createBrowser(_contentView);
    }

    @Override
    public void onContentChanged() {
        View view = m_activity.getContentViewGroup();

        while (view != null && view.getParent() instanceof View parent) {
            parent.setFitsSystemWindows(false);
            parent.setPadding(0, 0, 0, 0);
            view = parent;
        }
    }

    private static boolean isNativeSafeAreaSupported(PackageInfo _packageInfo) {
        if (_packageInfo == null) {
            return false;
        }

        if (_packageInfo.versionName == null) {
            return false;
        }

        String[] version = _packageInfo.versionName.split("\\.", 2);
        int major;
        try {
            major = Integer.parseInt(version[0]);
        } catch (NumberFormatException error) {
            return false;
        }

        if (major < WEBVIEW_NATIVE_SAFE_AREA_VERSION) {
            return false;
        }

        return true;
    }

    private void updateSafeArea() {
        if (m_safeAreaFallback == false) {
            return;
        }

        WebView browser = m_webView;

        if (browser == null) {
            return;
        }

        String url = browser.getUrl();

        if (url == null) {
            return;
        }

        Uri uri = Uri.parse(url);

        if (MengineWebViewActivityContent.trusted(uri) == false) {
            return;
        }

        MengineWebViewService service = this.getWebViewService();
        String generation = service.getWebViewDocumentGeneration();

        if (generation.isEmpty() == true) {
            return;
        }

        WindowInsetsCompat windowInsets = ViewCompat.getRootWindowInsets(browser);

        if (windowInsets == null) {
            return;
        }

        View root = browser.getRootView();
        int width = browser.getWidth();
        int height = browser.getHeight();
        int rootWidth = root.getWidth();
        int rootHeight = root.getHeight();

        if (width == 0 || height == 0 || rootWidth == 0 || rootHeight == 0) {
            return;
        }

        int systemBars = WindowInsetsCompat.Type.systemBars();
        int displayCutout = WindowInsetsCompat.Type.displayCutout();
        int types = systemBars | displayCutout;
        Insets insets = windowInsets.getInsets(types);
        int[] rootLocation = new int[2];
        int[] browserLocation = new int[2];
        root.getLocationInWindow(rootLocation);
        browser.getLocationInWindow(browserLocation);
        int x = browserLocation[0] - rootLocation[0];
        int y = browserLocation[1] - rootLocation[1];
        int left = insets.left - x;
        left = Math.max(0, left);
        left = Math.min(left, width);
        int top = insets.top - y;
        top = Math.max(0, top);
        top = Math.min(top, height);
        int right = x + width - (rootWidth - insets.right);
        right = Math.max(0, right);
        right = Math.min(right, width);
        int bottom = y + height - (rootHeight - insets.bottom);
        bottom = Math.max(0, bottom);
        bottom = Math.min(bottom, height);

        JSONObject message = new JSONObject();
        try {
            message.put("generation", generation);
            message.put("kind", "safeArea");
            message.put("width", width);
            message.put("left", left);
            message.put("top", top);
            message.put("right", right);
            message.put("bottom", bottom);
        } catch (JSONException error) {
            throw new IllegalArgumentException(error);
        }

        this.receiveWebViewMessage(message);
    }

    private void receiveWebViewMessage(JSONObject _message) {
        WebView browser = m_webView;

        if (browser == null) {
            return;
        }

        String json = String.valueOf(_message);
        String script = "window.Mengine && window.Mengine.receive(" + json + ")";
        browser.evaluateJavascript(script, null);
    }

    private void createBrowser(ViewGroup _contentView) {
        try {
            this.initializeBrowser(_contentView);
        } catch (RuntimeException error) {
            this.destroyBrowser();
            MengineLog.logException(TAG, error, Map.of());
            String message = error.getMessage();
            m_activity.finishWithAlertDialog("Cannot initialize Android WebView: %s", message);
        }
    }

    private static WebResourceResponse loadAsset(MengineWebViewService _service, WebViewAssetLoader.AssetsPathHandler _assets, String _path) {
        WebResourceResponse response = _assets.handle(_path);

        if (response == null) {
            return null;
        }

        InputStream input = response.getData();

        if (input == null) {
            MengineLog.logError(TAG, "WebView asset '%s' not found"
                , _path
            );

            return response;
        }

        if (_path.startsWith("WebView/") == false) {
            return response;
        }

        int dot = _path.lastIndexOf('.');

        if (dot == -1) {
            return response;
        }

        int extensionStart = dot + 1;
        String suffix = _path.substring(extensionStart);
        String extension = suffix.toLowerCase(Locale.ROOT);

        String mime = switch (extension) {
            case "html" -> "text/html";
            case "js", "mjs" -> "text/javascript";
            case "css" -> "text/css";
            case "json" -> "application/json";
            case "svg" -> "image/svg+xml";
            default -> null;
        };

        if (mime == null) {
            return response;
        }

        byte[] data;
        try (input) {
            data = MengineUtils.inputStreamToByteArray(input);
        } catch (IOException error) {
            MengineLog.logError(TAG, "Cannot read WebView asset '%s': %s"
                , _path
                , error.getMessage()
            );

            return null;
        }

        int length = _service.unprotectWebViewAsset(_path, data);

        if (length < 0) {
            return null;
        }

        ByteArrayInputStream body = new ByteArrayInputStream(data, 0, length);

        response.setMimeType(mime);
        response.setEncoding("UTF-8");
        response.setData(body);

        if (length != data.length) {
            Map<String, String> headers = Collections.singletonMap("Cache-Control", "no-store");

            response.setResponseHeaders(headers);
        }

        return response;
    }

    private void initializeBrowser(ViewGroup _contentView) {
        boolean webMessageSupported = WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER);

        if (webMessageSupported == false) {
            MengineLog.logErrorException(TAG, "Android System WebView does not support origin-aware messages");

            m_activity.finishWithAlertDialog("Android System WebView must support origin-aware messages. Update WebView and restart the application.");

            return;
        }

        boolean documentStartSupported = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT);

        if (documentStartSupported == false) {
            MengineLog.logErrorException(TAG, "Android System WebView does not support document-start scripts");

            m_activity.finishWithAlertDialog("Android System WebView must support document-start scripts. Update WebView and restart the application.");

            return;
        }

        AssetManager assets = m_activity.getAssets();
        String bridge;
        try (InputStream stream = assets.open("MengineWebViewBridge.js")) {
            bridge = MengineUtils.inputStreamToString(stream);
        } catch (IOException error) {
            MengineLog.logException(TAG, error, Map.of());
            String message = error.getMessage();
            m_activity.finishWithAlertDialog("Cannot load the WebView bridge: %s", message);

            return;
        }

        WebView browser = new WebView(m_activity);
        m_webView = browser;
        PackageInfo packageInfo = WebViewCompat.getCurrentWebViewPackage(m_activity);
        boolean nativeSafeArea = MengineWebViewActivityContent.isNativeSafeAreaSupported(packageInfo);
        m_safeAreaFallback = nativeSafeArea == false;

        if (m_safeAreaFallback == true) {
            browser.addOnLayoutChangeListener((_view, _left, _top, _right, _bottom, _oldLeft, _oldTop, _oldRight, _oldBottom) -> {
                this.updateSafeArea();
            });
        }

        WebSettings settings = browser.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setTextZoom(100);
        MengineWebViewService webViewService = this.getWebViewService();
        WebViewAssetLoader.AssetsPathHandler pathHandler = new WebViewAssetLoader.AssetsPathHandler(m_activity);
        WebViewAssetLoader.Builder loaderBuilder = new WebViewAssetLoader.Builder();
        loaderBuilder.setDomain("mengine.localhost");
        loaderBuilder.addPathHandler("/", _path -> {
            WebResourceResponse response = MengineWebViewActivityContent.loadAsset(webViewService, pathHandler, _path);

            return response;
        });
        WebViewAssetLoader loader = loaderBuilder.build();
        View.OnLongClickListener blockLongClick = _view -> {
            return true;
        };

        WebViewClient client = new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView _view, WebResourceRequest _request) {
                Uri url = _request.getUrl();
                WebResourceResponse response = loader.shouldInterceptRequest(url);

                if (response != null) {
                    return response;
                }

                if (MengineWebViewActivityContent.trusted(url) == false) {
                    return null;
                }

                Map<String, String> headers = Collections.emptyMap();
                ByteArrayInputStream body = new ByteArrayInputStream(new byte[0]);
                response = new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", headers, body);

                return response;
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView _view, WebResourceRequest _request) {
                if (_view != m_webView) {
                    return true;
                }

                Uri url = _request.getUrl();

                if (MengineWebViewActivityContent.trusted(url) == true) {
                    return false;
                }

                String scheme = url.getScheme();

                // loadUrl skips this callback, so only a page that the application opened gets as far as its redirects.
                if (_request.isRedirect() == true) {
                    if ("https".equals(scheme) == true) {
                        return false;
                    }
                }

                if (_request.isForMainFrame() == true) {
                    String externalUrl = url.toString();
                    MengineWebViewActivityContent.this.queueEvent(MengineWebViewEvent.EXTERNAL, "url", externalUrl);
                }

                return true;
            }

            @Override
            public void onPageStarted(WebView _view, String _url, Bitmap _favicon) {
                if (_view != m_webView) {
                    return;
                }

                m_documentCommitted = false;

                Uri uri = Uri.parse(_url);

                // An HTTP error arrives before the start of the page it belongs to.
                if (MengineWebViewActivityContent.trusted(uri) == true) {
                    m_navigationFailed = false;
                }

                MengineWebViewService service = MengineWebViewActivityContent.this.getWebViewService();
                m_document = service.nextWebViewDocument();
                m_overlay.setVisibility(View.VISIBLE);
                MengineWebViewActivityContent.this.queueEvent(MengineWebViewEvent.NAVIGATION, "url", _url);
            }

            @Override
            public void onPageCommitVisible(WebView _view, String _url) {
                if (_view != m_webView) {
                    return;
                }

                Uri uri = Uri.parse(_url);

                if (MengineWebViewActivityContent.trusted(uri) == false) {
                    _view.setOnLongClickListener(null);

                    if (m_navigationFailed == true) {
                        _view.goBack();
                    }

                    return;
                }

                _view.setOnLongClickListener(blockLongClick);
                m_documentCommitted = true;
                MengineWebViewActivityContent.this.queueEvent(MengineWebViewEvent.LOADED, "url", _url);
            }

            @Override
            public void onPageFinished(WebView _view, String _url) {
                if (_view != m_webView) {
                    return;
                }

                Uri uri = Uri.parse(_url);

                if (MengineWebViewActivityContent.trusted(uri) == true) {
                    MengineWebViewActivityContent.this.updateSafeArea();
                } else if (m_navigationFailed == false) {
                    m_overlay.setVisibility(View.GONE);
                }

                JSONObject history = new JSONObject();
                try {
                    boolean back = _view.canGoBack();
                    history.put("back", back);
                    boolean forward = _view.canGoForward();
                    history.put("forward", forward);
                } catch (JSONException error) {
                    throw new IllegalStateException(error);
                }

                MengineWebViewActivityContent.this.queueEvent(MengineWebViewEvent.HISTORY, "history", history);
            }

            @Override
            public void onReceivedError(WebView _view, WebResourceRequest _request, WebResourceError _error) {
                if (_view != m_webView) {
                    return;
                }

                if (_request.isForMainFrame() == false) {
                    return;
                }

                Uri uri = _request.getUrl();
                CharSequence description = _error.getDescription();
                String reason = description.toString();
                MengineWebViewActivityContent.this.failNavigation(uri, reason);
            }

            @Override
            public void onReceivedHttpError(WebView _view, WebResourceRequest _request, WebResourceResponse _response) {
                if (_view != m_webView) {
                    return;
                }

                if (_request.isForMainFrame() == false) {
                    return;
                }

                Uri uri = _request.getUrl();
                int status = _response.getStatusCode();
                String reason = "HTTP " + status;
                MengineWebViewActivityContent.this.failNavigation(uri, reason);
            }

            @Override
            public void onReceivedSslError(WebView _view, SslErrorHandler _handler, SslError _error) {
                _handler.cancel();

                MengineLog.logErrorException(TAG, "WebView certificate error %d: %s"
                    , _error.getPrimaryError()
                    , _error.getUrl()
                );
            }

            @Override
            public boolean onRenderProcessGone(WebView _view, RenderProcessGoneDetail _detail) {
                if (_view != m_webView) {
                    return true;
                }

                if (_detail.didCrash() == true) {
                    String message = "WebView render process crashed";
                    MengineLog.logFatal(TAG, "%s", message);
                    MengineUtils.throwRuntimeException(message, null);
                }

                MengineLog.logWarning(TAG, "WebView render process was killed by the system");
                MengineWebViewActivityContent.this.destroyBrowser();
                ViewGroup viewGroup = m_activity.getContentViewGroup();
                MengineWebViewActivityContent.this.createBrowser(viewGroup);

                return true;
            }
        };
        browser.setWebViewClient(client);
        Set<String> origins = Collections.singleton(ORIGIN);
        WebViewCompat.addWebMessageListener(browser, "mengine", origins, (_view, _message, _origin, _mainFrame, _reply) -> {
            if (_view != m_webView) {
                return;
            }

            if (_mainFrame == false) {
                return;
            }

            if (MengineWebViewActivityContent.trusted(_origin) == false) {
                return;
            }

            if (m_documentCommitted == false) {
                return;
            }

            String data = _message.getData();

            if (data == null) {
                return;
            }

            if (data.length() > 1024 * 1024) {
                return;
            }

            JSONObject envelope;
            try {
                envelope = new JSONObject(data);
            } catch (JSONException error) {
                MengineLog.logError(TAG, "Invalid WebView message: %s"
                    , error.getMessage()
                );

                return;
            }

            String envelopeKind = envelope.optString("kind");

            if ("gameInput".equals(envelopeKind) == true) {
                MengineWebViewService service = this.getWebViewService();
                String generation = service.getWebViewDocumentGeneration();

                if (generation.isEmpty() == true) {
                    return;
                }

                Object messageGeneration = envelope.opt("generation");

                if (generation.equals(messageGeneration) == false) {
                    return;
                }

                Object textSelection = envelope.opt("textSelection");

                if (Boolean.TRUE.equals(textSelection) == true) {
                    _view.setOnLongClickListener(null);

                    return;
                }

                Object contextMenu = envelope.opt("contextMenu");

                if (Boolean.TRUE.equals(contextMenu) == true) {
                    _view.setOnLongClickListener(null);

                    return;
                }

                _view.setOnLongClickListener(blockLongClick);

                return;
            }

            int id = "connect".equals(envelopeKind) == true ? MengineWebViewEvent.LOADED : MengineWebViewEvent.MESSAGE;
            this.queueEvent(id, "message", envelope);
        });
        String script = "if (window.top === window) {" + bridge + "}";
        WebViewCompat.addDocumentStartJavaScript(browser, script, origins);
        ViewGroup.LayoutParams browserLayoutParams = new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        _contentView.addView(browser, browserLayoutParams);
        m_overlay = new TextView(m_activity);
        m_overlay.setText("Loading…");
        m_overlay.setGravity(android.view.Gravity.CENTER);
        m_overlay.setBackgroundColor(0xFFFAFAFA);
        ViewGroup.LayoutParams overlayLayoutParams = new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        _contentView.addView(m_overlay, overlayLayoutParams);
        webViewService.attachWebView(this);
    }

    private void failNavigation(Uri _uri, String _reason) {
        if (m_navigationFailed == true) {
            return;
        }

        m_navigationFailed = true;

        String url = _uri.toString();
        this.queueEvent(MengineWebViewEvent.FAILED, "url", url);

        if (MengineWebViewActivityContent.trusted(_uri) == true) {
            MengineLog.logErrorException(TAG, "Cannot load the WebView content '%s': %s"
                , url
                , _reason
            );

            m_activity.finishWithAlertDialog("Cannot load the WebView content '%s': %s", url, _reason);

            return;
        }

        MengineLog.logWarning(TAG, "Cannot load the external page: %s"
            , _reason
        );
    }

    protected void queueEvent(int _id, String _key, Object _value) {
        JSONObject event = new JSONObject();
        String document = Long.toString(m_document);
        try {
            event.put("document", document);
            event.put(_key, _value);
        } catch (JSONException error) {
            throw new IllegalArgumentException(error);
        }

        MengineWebViewService service = this.getWebViewService();
        service.queueWebViewEvent(_id, event);
    }

    public void handleWebViewCommand(JSONObject _command) {
        WebView browser = m_webView;

        if (browser == null) {
            return;
        }

        String document = _command.optString("document");

        if (document.isEmpty() == false) {
            String currentDocument = Long.toString(m_document);

            if (document.equals(currentDocument) == false) {
                return;
            }
        }

        switch (_command.optString("kind")) {
            case "open": {
                String url = _command.optString("url");
                browser.loadUrl(url);
                break;
            }
            case "openAsset": {
                Uri.Builder builder = new Uri.Builder();
                builder.scheme("https");
                builder.authority("mengine.localhost");
                String path = "/" + _command.optString("path");
                builder.path(path);
                Uri uri = builder.build();
                String url = uri.toString();
                browser.loadUrl(url);
                break;
            }
            case "reload": {
                browser.reload();
                break;
            }
            case "back": {
                if (browser.canGoBack() == true) {
                    browser.goBack();
                }
                break;
            }
            case "forward": {
                if (browser.canGoForward() == true) {
                    browser.goForward();
                }
                break;
            }
            case "connect": {
                MengineWebViewService service = this.getWebViewService();
                String generation = _command.optString("generation");
                service.connectWebViewDocument(generation);
                String quotedGeneration = MengineUtils.jsonStringQuote(generation);
                String script = "window.Mengine && window.Mengine.connect(" + quotedGeneration + ")";
                browser.evaluateJavascript(script, _value -> {
                    this.updateSafeArea();
                });
                break;
            }
            case "send": {
                JSONObject message = _command.optJSONObject("message");
                this.receiveWebViewMessage(message);
                break;
            }
            case "appReady": {
                m_overlay.setVisibility(View.GONE);
                break;
            }
            case "close": {
                this.destroyBrowser();
                break;
            }
            default: {
                break;
            }
        }
    }

    private void destroyBrowser() {
        m_documentCommitted = false;
        MengineWebViewService service = this.getWebViewService();
        service.detachWebView(this);

        if (m_webView != null) {
            ViewGroup parent = (ViewGroup)m_webView.getParent();

            if (parent != null) {
                parent.removeView(m_webView);
            }

            m_webView.stopLoading();
            m_webView.destroy();
            m_webView = null;
        }

        if (m_overlay == null) {
            return;
        }

        ViewGroup parent = (ViewGroup)m_overlay.getParent();

        if (parent != null) {
            parent.removeView(m_overlay);
        }

        m_overlay = null;
    }

    @Override
    public void onActivityDestroy() {
        this.destroyBrowser();
    }

    @Override
    public void onActivityPostDestroy() {
        if (m_activity.isFinishing() == false) {
            return;
        }

        if (m_activity.isChangingConfigurations() == true) {
            return;
        }

        MengineApplication application = (MengineApplication)m_activity.getApplication();
        if (application.quit() == false) {
            application.terminateProcess();
        }
    }

    @Override
    public void onContentLifecycle(ELifecycleState _state) {
        if (m_webView == null) {
            return;
        }

        if (_state == ELifecycleState.ACTIVITY_RESUME) {
            m_webView.onResume();
        } else if (_state == ELifecycleState.ACTIVITY_PAUSE) {
            m_webView.onPause();
        }
    }

    @Override
    public void onPlatformLifecycle(ELifecycleState _state) {
        int id;
        switch (_state) {
            case ACTIVITY_START: {
                id = MengineWebViewEvent.ACTIVITY_START;
                break;
            }
            case ACTIVITY_STOP: {
                id = MengineWebViewEvent.ACTIVITY_STOP;
                break;
            }
            case ACTIVITY_RESUME: {
                id = MengineWebViewEvent.ACTIVITY_RESUME;
                break;
            }
            case ACTIVITY_PAUSE: {
                id = MengineWebViewEvent.ACTIVITY_PAUSE;
                break;
            }
            default:
                return;
        }

        MengineWebViewService service = this.getWebViewService();
        service.queueWebViewEvent(id, null);
    }

    @Override
    public void onPlatformFocus(boolean _focus) {
        this.queueEvent(MengineWebViewEvent.FOCUS, "focus", _focus);
    }

    @Override
    public void onPlatformIntent(Intent _intent, boolean _start) {
        String url = _intent.getDataString();
        this.queueEvent(MengineWebViewEvent.INTENT, "url", url);
    }

    @Override
    public void onPlatformLocale(String _locale) {
        this.queueEvent(MengineWebViewEvent.LOCALE, "locale", _locale);
    }
}
