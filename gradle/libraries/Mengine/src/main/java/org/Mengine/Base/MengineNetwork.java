package org.Mengine.Base;

import android.util.Base64;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public class MengineNetwork {
    public static final MengineTag TAG = MengineTag.of("MNGNetwork");

    public static volatile boolean m_networkAvailable = true;
    public static volatile boolean m_networkUnmetered = true;
    public static volatile MengineNetworkTransport m_networkTransport = MengineNetworkTransport.NETWORKTRANSPORT_UNKNOWN;
    private static final ConcurrentMap<Integer, HttpURLConnection> m_connections = new ConcurrentHashMap<>();

    public static void setNetworkAvailable(boolean _available) {
        m_networkAvailable = _available;
    }

    public static boolean isNetworkAvailable() {
        return m_networkAvailable;
    }

    public static void setNetworkUnmetered(boolean _unmetered) {
        m_networkUnmetered = _unmetered;
    }

    public static boolean isNetworkUnmetered() {
        return m_networkUnmetered;
    }

    public static void setNetworkTransport(@NonNull MengineNetworkTransport _transport) {
        m_networkTransport = _transport;
    }

    public static MengineNetworkTransport getNetworkTransport() {
        return m_networkTransport;
    }

    protected static HttpURLConnection openConnection(@NonNull MengineParamHttpRequest _request, String _method, boolean _output) throws IOException {
        URL httpUrl = new URL(_request.HTTP_URL);

        HttpURLConnection connection = (HttpURLConnection)httpUrl.openConnection();

        try {
            connection.setUseCaches(false);
            connection.setDoInput(true);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestMethod(_method);
            connection.setDoOutput(_output);

            MengineApplication application = MengineApplication.INSTANCE;

            String installId = application.getInstallId();
            long installRND = application.getInstallRND();
            String applicationId = application.getApplicationId();
            int versionCode = application.getVersionCode();
            String versionName = application.getVersionName();

            connection.setRequestProperty("Mengine-Build-Type", BuildConfig.BUILD_TYPE);
            connection.setRequestProperty("Mengine-Platform", "Android");
            connection.setRequestProperty("Mengine-Install-Id", installId);
            connection.setRequestProperty("Mengine-Install-RND", String.valueOf(installRND));
            connection.setRequestProperty("Mengine-Application-Id", applicationId);
            connection.setRequestProperty("Mengine-Application-Code", String.valueOf(versionCode));
            connection.setRequestProperty("Mengine-Application-Version", versionName);

            String userId = application.getUserId();

            if (userId != null) {
                connection.setRequestProperty("Mengine-User-Id", userId);
            }

            MengineNetwork.setTimeout(connection, _request.HTTP_TIMEOUT);
            MengineNetwork.setHeaders(connection, _request.HTTP_HEADERS);

            m_connections.put(_request.HTTP_REQUEST_ID, connection);

            return connection;
        } catch (final IOException | RuntimeException e) {
            connection.disconnect();

            throw e;
        }
    }

    protected static MengineParamHttpResponse processConnectionData(@NonNull HttpURLConnection _connection) throws IOException {
        _connection.connect();

        MengineParamHttpResponse response = MengineNetwork.makeResponseData(_connection);

        return response;
    }

    protected static void closeConnection(@NonNull MengineParamHttpRequest _request, @Nullable HttpURLConnection _connection) {
        if (_connection == null) {
            return;
        }

        m_connections.remove(_request.HTTP_REQUEST_ID, _connection);
        _connection.disconnect();
    }

    public static void cancelHttpRequest(int _requestId) {
        HttpURLConnection connection = m_connections.remove(_requestId);

        if (connection == null) {
            return;
        }

        connection.disconnect();
    }

    @Nullable
    public static MengineParamHttpResponse httpRequestPing(@NonNull MengineParamHttpRequest _request) {
        if (m_networkAvailable == false) {
            return null;
        }

        HttpURLConnection connection = null;

        try {
            connection = MengineNetwork.openConnection(_request, "HEAD", false);

            MengineParamHttpResponse response = MengineNetwork.processConnectionData(connection);

            return response;
        } catch (final Exception e) {
            MengineParamHttpResponse response = MengineNetwork.catchException(_request, e);

            return response;
        } finally {
            MengineNetwork.closeConnection(_request, connection);
        }
    }

    @Nullable
    public static MengineParamHttpResponse httpRequestPostMessage(@NonNull MengineParamHttpRequest _request, Map<String, String> _properties) {
        if (m_networkAvailable == false) {
            return null;
        }

        HttpURLConnection connection = null;

        try {
            connection = MengineNetwork.openConnection(_request, "POST", true);

            MengineNetwork.setMultipartFormData(connection, _properties);

            MengineParamHttpResponse response = MengineNetwork.processConnectionData(connection);

            return response;
        } catch (final Exception e) {
            MengineParamHttpResponse response = MengineNetwork.catchException(_request, e);

            return response;
        } finally {
            MengineNetwork.closeConnection(_request, connection);
        }
    }

    @Nullable
    public static MengineParamHttpResponse httpRequestHeaderData(@NonNull MengineParamHttpRequest _request, byte[] _data) {
        if (m_networkAvailable == false) {
            return null;
        }

        HttpURLConnection connection = null;

        try {
            connection = MengineNetwork.openConnection(_request, "POST", true);

            MengineNetwork.setData(connection, _data);

            MengineParamHttpResponse response = MengineNetwork.processConnectionData(connection);

            return response;
        } catch (final Exception e) {
            MengineParamHttpResponse response = MengineNetwork.catchException(_request, e);

            return response;
        } finally {
            MengineNetwork.closeConnection(_request, connection);
        }
    }

    @Nullable
    public static MengineParamHttpResponse httpRequestGetMessage(@NonNull MengineParamHttpRequest _request) {
        if (m_networkAvailable == false) {
            return null;
        }

        HttpURLConnection connection = null;

        try {
            connection = MengineNetwork.openConnection(_request, "GET", false);

            MengineParamHttpResponse response = MengineNetwork.processConnectionData(connection);

            return response;
        } catch (final Exception e) {
            MengineParamHttpResponse response = MengineNetwork.catchException(_request, e);

            return response;
        } finally {
            MengineNetwork.closeConnection(_request, connection);
        }
    }

    @Nullable
    public static MengineParamHttpResponse httpRequestDeleteMessage(@NonNull MengineParamHttpRequest _request) {
        if (m_networkAvailable == false) {
            return null;
        }

        HttpURLConnection connection = null;

        try {
            connection = MengineNetwork.openConnection(_request, "DELETE", false);

            MengineParamHttpResponse response = MengineNetwork.processConnectionData(connection);

            return response;
        } catch (final Exception e) {
            MengineParamHttpResponse response = MengineNetwork.catchException(_request, e);

            return response;
        } finally {
            MengineNetwork.closeConnection(_request, connection);
        }
    }

    @Nullable
    public static MengineParamHttpResponse httpRequestGetAsset(@NonNull MengineParamHttpRequest _request, String _login, String _password) {
        if (m_networkAvailable == false) {
            return null;
        }

        HttpURLConnection connection = null;

        try {
            connection = MengineNetwork.openConnection(_request, "GET", false);

            MengineNetwork.setBasicAuthorization(connection, _login, _password);

            MengineParamHttpResponse response = MengineNetwork.processConnectionData(connection);

            return response;
        } catch (final Exception e) {
            MengineParamHttpResponse response = MengineNetwork.catchException(_request, e);

            return response;
        } finally {
            MengineNetwork.closeConnection(_request, connection);
        }
    }

    protected static MengineParamHttpResponse catchException(@NonNull MengineParamHttpRequest _request, @NonNull Exception _exception) {
        try {
            throw _exception;
        } catch (final UnknownHostException e) {
            MengineParamHttpResponse response = new MengineParamHttpResponse();

            response.HTTP_SUCCESSFUL = false;
            response.HTTP_RESPONSE_CODE = HttpURLConnection.HTTP_UNAVAILABLE;
            response.HTTP_CONTENT_LENGTH = 0;
            response.HTTP_CONTENT_DATA = new byte[0];
            response.HTTP_ERROR_MESSAGE = e.getMessage();

            return response;
        } catch (final Exception e) {
            MengineParamHttpResponse response = new MengineParamHttpResponse();
            response.HTTP_SUCCESSFUL = false;
            response.HTTP_RESPONSE_CODE = HttpURLConnection.HTTP_INTERNAL_ERROR;
            response.HTTP_CONTENT_LENGTH = 0;
            response.HTTP_CONTENT_DATA = new byte[0];
            response.HTTP_ERROR_MESSAGE = e.getMessage();

            return response;
        }
    }

    protected static void setTimeout(@NonNull HttpURLConnection _connection, int _timeout) {
        if (_timeout == -1) {
            return;
        }

        _connection.setConnectTimeout(_timeout);
        _connection.setReadTimeout(_timeout);
    }

    protected static void setBasicAuthorization(@NonNull HttpURLConnection _connection, @NonNull String _login, @NonNull String _password) {
        if (_login.isEmpty() == true) {
            return;
        }

        String userCredentials = _login + ":" + _password;

        String basicAuth = "Basic " + Base64.encodeToString(userCredentials.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
        _connection.setRequestProperty("Authorization", basicAuth);
    }

    protected static void setData(@NonNull HttpURLConnection _connection, @NonNull byte[] _data) throws IOException {
        _connection.setRequestProperty("Content-Type", "application/json");
        _connection.setFixedLengthStreamingMode(_data.length);

        OutputStream output = _connection.getOutputStream();

        output.write(_data);
        output.flush();
    }

    protected static void setHeaders(@NonNull HttpURLConnection _connection, @NonNull List<String> _headers) {
        if (_headers.isEmpty() == true) {
            return;
        }

        for (String header : _headers) {
            int separatorIndex = header.indexOf(':');

            if (separatorIndex <= 0) {
                continue;
            }

            String key = header.substring(0, separatorIndex).trim();
            String value = header.substring(separatorIndex + 1).trim();

            if (key.isEmpty() == true) {
                continue;
            }

            _connection.setRequestProperty(key, value);
        }
    }

    protected static void setMultipartFormData(@NonNull HttpURLConnection _connection, @NonNull Map<String, String> _properties) throws IOException {
        if (_properties.isEmpty() == true) {
            return;
        }

        String boundary = MengineUtils.getSecureRandomHexString(32);

        _connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
        _connection.setChunkedStreamingMode(0);

        OutputStream output = _connection.getOutputStream();

        Writer writer = new OutputStreamWriter(output, StandardCharsets.UTF_8);

        for (Map.Entry<String, String> entry : _properties.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();

            writer.append("--");
            writer.append(boundary);
            writer.append("\r\n");
            writer.append("Content-Disposition: form-data; name=\"");
            writer.append(key);
            writer.append("\"");
            writer.append("\r\n");
            writer.append("Content-Type: text/plain; charset=UTF-8");
            writer.append("\r\n");
            writer.append("\r\n");
            writer.append(value);
            writer.append("\r\n");
        }

        writer.append("--");
        writer.append(boundary);
        writer.append("--");
        writer.append("\r\n");
        writer.flush();
    }

    protected static void setResponseCode(@NonNull HttpURLConnection _connection, @NonNull MengineParamHttpResponse _response) throws IOException {
        int responseCode = _connection.getResponseCode();

        _response.HTTP_RESPONSE_CODE = responseCode;
    }

    protected static MengineParamHttpResponse makeResponseData(@NonNull HttpURLConnection _connection) throws IOException {
        MengineParamHttpResponse response = new MengineParamHttpResponse();
        response.HTTP_SUCCESSFUL = true;

        MengineNetwork.setResponseCode(_connection, response);

        switch (response.HTTP_RESPONSE_CODE) {
            case HttpURLConnection.HTTP_OK:
            case HttpURLConnection.HTTP_CREATED:
            case HttpURLConnection.HTTP_ACCEPTED:
            case HttpURLConnection.HTTP_NOT_AUTHORITATIVE:
            case HttpURLConnection.HTTP_NO_CONTENT:
            case HttpURLConnection.HTTP_RESET:
            case HttpURLConnection.HTTP_PARTIAL: {
                 MengineNetwork.getResponseContentData(_connection, response);
            }break;
            default: {
                MengineNetwork.getResponseErrorMessage(_connection, response);
            }break;
        }

        return response;
    }

    protected static void getResponseContentData(@NonNull HttpURLConnection _connection, @NonNull MengineParamHttpResponse _response) throws IOException {
        InputStream is = _connection.getInputStream();

        int length = _connection.getContentLength();

        if (length == 0) {
            _response.HTTP_CONTENT_LENGTH = 0;
            _response.HTTP_CONTENT_DATA = new byte[0];
        } else if (length == -1) {
            byte [] data = MengineUtils.inputStreamToByteArray(is);

            _response.HTTP_CONTENT_DATA = data;
            _response.HTTP_CONTENT_LENGTH = data.length;
        } else {
            byte [] data = MengineUtils.inputStreamToByteArraySize(is, length);

            _response.HTTP_CONTENT_DATA = data;
            _response.HTTP_CONTENT_LENGTH = data.length;
        }

        is.close();
    }

    protected static void getResponseErrorMessage(@NonNull HttpURLConnection _connection, @NonNull MengineParamHttpResponse _response) throws IOException {
        InputStream is = _connection.getErrorStream();

        if (is == null) {
            return;
        }

        String HTTP_ERROR_MESSAGE = MengineUtils.inputStreamToString(is);

        if (HTTP_ERROR_MESSAGE.isEmpty() == false) {
            _response.HTTP_ERROR_MESSAGE = HTTP_ERROR_MESSAGE;
        }

        is.close();
    }
}
