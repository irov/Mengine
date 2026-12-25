package org.Mengine.Base;

import java.util.List;

public class MengineParamHttpRequest {
    public MengineParamHttpRequest(int _requestId, String _url, String _proxy, List<String> _headers, String _cookies, int _timeout) {
        this.HTTP_REQUEST_ID = _requestId;
        this.HTTP_URL = _url;
        this.HTTP_PROXY = _proxy;
        this.HTTP_HEADERS = _headers;
        this.HTTP_COOKIES = _cookies;
        this.HTTP_TIMEOUT = _timeout;
    }

    public final int HTTP_REQUEST_ID;
    public final String HTTP_URL;
    public final String HTTP_PROXY;
    public final List<String> HTTP_HEADERS;
    public final String HTTP_COOKIES;
    public final int HTTP_TIMEOUT;
}
