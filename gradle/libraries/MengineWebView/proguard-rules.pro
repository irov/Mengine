-keep,allowoptimization class org.Mengine.Base.MengineWebViewActivityContent {
    public <init>(org.Mengine.Base.MengineActivity);
}

-keep public class org.Mengine.Base.MengineWebViewService {
    private static native int unprotectAsset_(byte[]);
    public void setWebViewAssetsEnabled(boolean);
    public boolean isWebViewQuitRequested();
    public org.Mengine.Base.MengineWebViewEvent pollWebViewEvent();
    public byte[] getWebViewHandlerNames();
    public void postWebViewCommand(byte[]);
    public void onWebViewRuntimeFailed();
    public java.lang.String getWebViewTemporaryDirectory();
}

-keep public class org.Mengine.Base.MengineWebViewEvent {
    public final int id;
    public final org.json.JSONObject data;
}
