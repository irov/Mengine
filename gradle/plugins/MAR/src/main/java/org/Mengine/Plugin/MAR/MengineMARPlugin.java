package org.Mengine.Plugin.MAR;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.KeyEvent;

import androidx.annotation.NonNull;

import com.mar.sdk.MARCloudCallBack;
import com.mar.sdk.MARCode;
import com.mar.sdk.MARSDK;
import com.mar.sdk.PayParams;
import com.mar.sdk.UserExtraData;
import com.mar.sdk.gg.MARGgPlatform;
import com.mar.sdk.gg.control.MggControl;
import com.mar.sdk.platform.MARExitListener;
import com.mar.sdk.platform.MARInitListener;
import com.mar.sdk.platform.MARPlatform;
import com.mar.sdk.verify.UGameArchive;
import com.mar.sdk.verify.UToken;

import org.Mengine.Base.MengineActivity;
import org.Mengine.Base.MengineApplication;

import org.Mengine.Base.MengineListenerActivity;
import org.Mengine.Base.MengineListenerApplication;
import org.Mengine.Base.MengineListenerEngine;
import org.Mengine.Base.MengineListenerKeyEvent;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineUtils;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Calendar;

public class MengineMARPlugin extends MengineService implements MARInitListener, MengineListenerApplication, MengineListenerKeyEvent, MengineListenerEngine, MengineListenerActivity {
    public static final String SERVICE_NAME = "MAR";
    public static final boolean SERVICE_EMBEDDING = true;

    @Override
    public void onCreate(MengineActivity _activity, Bundle _savedInstanceState) throws MengineServiceInvalidInitializeException {
        MARPlatform.getInstance().init(_activity, this);
    }

    public long getNetworkTime() {
        long networkTime = MARSDK.getInstance().getNetworkTime();

        return networkTime;
    }

    public void setSeverUserID(String _userID) {
        this.logInfo("setSeverUserID userID: %s"
            , _userID
        );

        MARSDK.getInstance().setSeverUserID(_userID);
    }

    public String getSeverUserID() {
        String severUserID = MARSDK.getInstance().getSeverUserID();

        return severUserID;
    }

    public void setServerToken(String _token) {
        this.logInfo("setServerToken token: %s"
            , _token
        );

        MARSDK.getInstance().setServerToken(_token);
    }

    public String getServerToken() {
        String serverToken = MARSDK.getInstance().getServerToken();

        return serverToken;
    }

    public void login() {
        MengineActivity activity = this.getMengineActivity();

        if (activity == null) {
            this.logError("[ERROR] login activity is null");

            return;
        }

        this.logInfo("login");

        MARPlatform.getInstance().login(activity);
    }

    public void loginCustom(final String _loginType) {
        MengineActivity activity = this.getMengineActivity();

        if (activity == null) {
            this.logError("[ERROR] login activity is null");

            return;
        }

        this.logInfo("login custom loginType: %s"
            , _loginType
        );

        MARPlatform.getInstance().loginCustom(activity, _loginType);
    }

    private PayParams makePayParams(String _jsonData) {
        PayParams params = new PayParams();

        try {
            JSONObject json = new JSONObject(_jsonData);

            String productId = json.optString("productId", params.getProductId());
            String productName = json.optString("productName", params.getProductName());
            String productDesc = json.optString("productDesc", params.getProductDesc());
            int price = json.optInt("price", params.getPrice());
            int ratio = json.optInt("ratio", params.getRatio());
            int buyNum = json.optInt("buyNum", params.getBuyNum());
            int coinNum = json.optInt("coinNum", params.getCoinNum());
            String serverId = json.optString("serverId", params.getServerId());
            String serverName = json.optString("serverName", params.getServerName());
            String roleId = json.optString("roleId", params.getRoleId());
            String roleName = json.optString("roleName", params.getRoleName());
            int roleLevel = json.optInt("roleLevel", params.getRoleLevel());
            String payNotifyUrl = json.optString("payNotifyUrl", params.getPayNotifyUrl());
            String vip = json.optString("vip", params.getVip());
            String orderID = json.optString("orderID", params.getOrderID());
            String extension = json.optString("extension", params.getExtension());
            String channelOrderID = json.optString("channelOrderID", params.getChannelOrderID());
            int state = json.optInt("state", params.getState());

            params.setProductId(productId);
            params.setProductName(productName);
            params.setProductDesc(productDesc);
            params.setPrice(price);
            params.setRatio(ratio);
            params.setBuyNum(buyNum);
            params.setCoinNum(coinNum);
            params.setServerId(serverId);
            params.setServerName(serverName);
            params.setRoleId(roleId);
            params.setRoleName(roleName);
            params.setRoleLevel(roleLevel);
            params.setPayNotifyUrl(payNotifyUrl);
            params.setVip(vip);
            params.setOrderID(orderID);
            params.setExtension(extension);
            params.setChannelOrderID(channelOrderID);
            params.setState(state);
        } catch (final JSONException e) {
            this.logError("[ERROR] makePayParams jsonData: %s error: %s"
                , _jsonData
                , e.getMessage()
            );

            return null;
        }

        return params;
    }

    public boolean pay(String _jsonData) {
        MengineActivity activity = this.getMengineActivity();

        if (activity == null) {
            this.logError("[ERROR] pay activity is null");

            return false;
        }

        this.logInfo("pay json: %s"
            , _jsonData
        );

        PayParams params = this.makePayParams(_jsonData);

        if (params == null) {
            return false;
        }

        this.logInfo("pay params: %s"
            , params
        );

        MARPlatform.getInstance().pay(activity, params);

        return true;
    }

    public void redeemCode(String _code) {
        this.logInfo("try redeem code: %s"
            , _code
        );

        MARPlatform.getInstance().exchangeGift(_code);
    }

    public boolean showAd() {
        boolean videoFlag = MARGgPlatform.getInstance().getVideoFlag();

        this.logInfo("show ad videoFlag: %b"
            , videoFlag
        );

        if (videoFlag == false) {
            return false;
        }

        MARGgPlatform.getInstance().showVideo();

        return true;
    }

    public void updateData(String _gameArchive, int _serialNumber) {
        this.logInfo("update data: %s serialNumber: %d"
            , _gameArchive
            , _serialNumber
        );

        MARPlatform.getInstance().updateGameArchive(_gameArchive, _serialNumber, new MARCloudCallBack() {
            @Override
            public void onCloudResult(UGameArchive _var1) {
                int status = _var1.getStatus();
                int serialNumber = _var1.getSerialNumber();
                String gameArchive = _var1.getGameArchive();
                String extraData = _var1.getExtraData();

                MengineMARPlugin.this.logInfo("update data to server status: %d serialNumber: %d gameArchive: %s extraData: %s"
                    , status
                    , serialNumber
                    , gameArchive
                    , extraData
                );

                MengineMARPlugin.this.nativeCall("onMarSDKUpdateData", status, serialNumber, gameArchive, extraData);
            }
        });
    }

    public void getData(int _serialNumber) {
        this.logInfo("get data: %d"
            , _serialNumber
        );

        MARPlatform.getInstance().getGameArchive(_serialNumber, new MARCloudCallBack() {
            @Override
            public void onCloudResult(UGameArchive _var1) {
                int status = _var1.getStatus();
                int serialNumber = _var1.getSerialNumber();
                String gameArchive = _var1.getGameArchive();
                String extraData = _var1.getExtraData();

                MengineMARPlugin.this.logInfo("get data from server status: %s serialNumber: %d gameArchive: %s extraData: %s"
                    , status
                    , serialNumber
                    , gameArchive
                    , extraData
                );

                MengineMARPlugin.this.nativeCall("onMarSDKGetData", status, serialNumber, gameArchive, extraData);
            }
        });
    }

    public boolean pasteCode() {
        this.logInfo("pasteCode");

        MengineActivity activity = this.getMengineActivity();

        if (activity == null) {
            this.logError("[ERROR] pasteCode activity is null");

            return false;
        }

        try {
            String code = "";

            boolean hasClipboardText = activity.hasClipboardText();

            if (hasClipboardText == true) {
                code = activity.getClipboardText();
            }

            this.logInfo("try to paste code: %s"
                , code
            );

            this.nativeCall("onMarSDKSaveClipboard", hasClipboardText, code);
        } catch (final Exception e) {
            this.logError("[ERROR] pasteCode exception: %s"
                , e.getMessage()
            );

            return false;
        }

        return true;
    }

    private UserExtraData makeUserExtraData(String _jsonData) {
        UserExtraData data = new UserExtraData();

        try {
            JSONObject json = new JSONObject(_jsonData);

            int dataType = json.has("dataType") == true ? json.getInt("dataType") : data.getDataType();
            String roleID = json.has("roleID") == true ? json.getString("roleID") : data.getRoleID();
            String roleName = json.has("roleName") == true ? json.getString("roleName") : data.getRoleName();
            String roleLevel = json.has("roleLevel") == true ? json.getString("roleLevel") : data.getRoleLevel();
            int serverID = json.has("serverID") == true ? json.getInt("serverID") : data.getServerID();
            String serverName = json.has("serverName") == true ? json.getString("serverName") : data.getServerName();
            int moneyNum = json.has("moneyNum") == true ? json.getInt("moneyNum") : data.getMoneyNum();
            long roleCreateTime = json.has("roleCreateTime") == true ? json.getLong("roleCreateTime") : data.getRoleCreateTime();
            long roleLevelUpTime = json.has("roleLevelUpTime") == true ? json.getLong("roleLevelUpTime") : data.getRoleLevelUpTime();
            String vip = json.has("vip") == true ? json.getString("vip") : data.getVip();
            int roleGender = json.has("roleGender") == true ? json.getInt("roleGender") : data.getRoleGender();
            String professionID = json.has("professionID") == true ? json.getString("professionID") : data.getProfessionID();
            String professionName = json.has("professionName") == true ? json.getString("professionName") : data.getProfessionName();
            String power = json.has("power") == true ? json.getString("power") : data.getPower();
            String partyID = json.has("partyID") == true ? json.getString("partyID") : data.getPartyID();
            String partyName = json.has("partyName") == true ? json.getString("partyName") : data.getPartyName();
            String partyMasterID = json.has("partyMasterID") == true ? json.getString("partyMasterID") : data.getPartyMasterID();
            String partyMasterName = json.has("partyMasterName") == true ? json.getString("partyMasterName") : data.getPartyMasterName();

            data.setDataType(dataType);
            data.setMoneyNum(moneyNum);
            data.setRoleCreateTime(roleCreateTime);
            data.setRoleID(roleID);
            data.setRoleName(roleName);
            data.setRoleLevel(roleLevel);
            data.setRoleLevelUpTime(roleLevelUpTime);
            data.setServerID(serverID);
            data.setServerName(serverName);
            data.setVip(vip);
            data.setRoleGender(roleGender);
            data.setProfessionID(professionID);
            data.setProfessionName(professionName);
            data.setPower(power);
            data.setPartyID(partyID);
            data.setPartyName(partyName);
            data.setPartyMasterID(partyMasterID);
            data.setPartyMasterName(partyMasterName);
        } catch (final JSONException e) {
            this.logError("[ERROR] makeUserExtraData jsonData: %s error: %s"
                , _jsonData
                , e.getMessage()
            );

            return null;
        }

        return data;
    }

    public boolean submitExtraData(String _jsonData) {
        this.logInfo("submitExtraData jsonData: %s"
            , _jsonData
        );

        UserExtraData data = this.makeUserExtraData(_jsonData);

        if (data == null) {
            return false;
        }

        this.logInfo("submitExtraData data: %s"
            , data
        );

        MARPlatform.getInstance().submitExtraData(data);

        return true;
    }

    public void visitorLogin() {
        this.logInfo("visitorLogin");

        MARPlatform.getInstance().visitorLogin();
    }

    public void reqAdControlInfo() {
        this.logInfo("reqAdControlInfo");

        MggControl.getInstance().reqAdControlInfo();
    }

    public void setPropDeliveredComplete(String _orderID) {
        this.logInfo("setPropDeliveredComplete orderID: %s"
            , _orderID
        );

        MARPlatform.getInstance().setPropDeliveredComplete(_orderID);
    }

    @Override
    public void onAppCreate(@NonNull MengineApplication _application) throws MengineServiceInvalidInitializeException {
        MARSDK.getInstance().onAppCreateAll(_application);
        MARSDK.getInstance().onAppCreate(_application);
    }

    @Override
    public void onAppTerminate(@NonNull MengineApplication _application) {
        MARSDK.getInstance().onTerminate();
    }

    @Override
    public void onAppAttachBaseContext(@NonNull MengineApplication _application, Context _base) {
        MARSDK.getInstance().onAppAttachBaseContext(_application, _base);
    }

    @Override
    public void onAppConfigurationChanged(@NonNull MengineApplication _application, Configuration _newConfig) {
        MARSDK.getInstance().onAppConfigurationChanged(_application, _newConfig);
    }

    @Override
    public void onActivityResultBefore(@NonNull MengineActivity _activity, int _requestCode, int _resultCode, Intent _data) {
        MARSDK.getInstance().onActivityResult(_requestCode, _resultCode, _data);
    }

    @Override
    public void onStart(@NonNull MengineActivity _activity) {
        MARSDK.getInstance().onStart();
    }

    @Override
    public void onPause(@NonNull MengineActivity _activity) {
        MARSDK.getInstance().onPause();
    }

    @Override
    public void onResume(@NonNull MengineActivity _activity) {
        MARSDK.getInstance().onResume();
    }

    @Override
    public void onNewIntent(@NonNull MengineActivity _activity, Intent _intent) {
        MARSDK.getInstance().onNewIntent(_intent);
    }

    @Override
    public void onDestroy(@NonNull MengineActivity _activity) {
        MARSDK.getInstance().onDestroy();
    }

    @Override
    public void onRestart(@NonNull MengineActivity _activity) {
        MARSDK.getInstance().onRestart();
    }

    @Override
    public void onConfigurationChanged(@NonNull MengineActivity _activity, Configuration _newConfig){
        MARSDK.getInstance().onConfigurationChanged(_newConfig);
    }

    @Override
    public boolean onMengineKeyEvent(@NonNull MengineApplication _application, @NonNull MengineActivity _activity, KeyEvent _event) {
        int action = _event.getAction();
        int keyCode = _event.getKeyCode();

        if (keyCode == KeyEvent.KEYCODE_BACK && action == KeyEvent.ACTION_DOWN) {
            this.logInfo("exit MARSDK");

            MARPlatform.getInstance().exitSDK( new MARExitListener() {
                @Override
                public void onGameExit() {
                    //游戏自己的退出确认框

                    AlertDialog.Builder builder = new AlertDialog.Builder(_activity);
                    builder.setTitle("退出确认");
                    builder.setMessage("主公，现在还早，要不要再玩一会？");
                    builder.setCancelable(true);
                    builder.setPositiveButton("好吧",
                        new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface _dialog, int _whichButton) {
                                //这里什么都不用做
                            }
                        });

                    builder.setNeutralButton("一会再玩",
                        new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface _dialog, int _whichButton) {
                                //退出游戏
                                _activity.finish();

                                System.exit(0);
                            }
                        });

                    builder.show();
                }
            });

            return true;
        }

        return false;
    }

    @Override
    public void onRequestPermissionsResult(@NonNull MengineActivity _activity, int _requestCode, String[] _permissions, int[] _grantResults) {
        MARSDK.getInstance().onRequestPermissionResult(_requestCode, _permissions, _grantResults);
    }

    @Override
    public void onInitResult(int _code, String _msg) {
        this.logInfo("onInitResult code: %d msg: %s"
            , _code
            , _msg
        );

        String versionName = MARSDK.getInstance().getSDKVersionName();
        String versionCode = MARSDK.getInstance().getSDKVersionCode();

        this.logInfo("MARSDK Version: %s code: %s"
            , versionName
            , versionCode
        );

        switch(_code) {
            case MARCode.CODE_INIT_SUCCESS: {
                this.logInfo("init success");

                this.activateSemaphore("onMarSDKInitSuccess");
            } break;
            case MARCode.CODE_INIT_FAIL: {
                this.logError("[ERROR] init fail");

                this.activateSemaphore("onMarSDKInitFail");
            } break;
            default: {
                this.logWarning("init undefined code: %d msg: %s"
                    , _code
                    , _msg
                );
            } break;
        }
    }

    @Override
    public void onLoginResult(int _code, UToken _uToken) {
        this.logInfo("onLoginResult code: %d uToken: %s"
            , _code
            , _uToken
        );

        switch(_code) {
            case MARCode.CODE_LOGIN_SUCCESS: {
                int gameType = MARSDK.getInstance().getGameType();
                boolean isFreeFlag = MggControl.getInstance().getFreeFlag();

                this.logInfo("login success gameType: %d isFreeFlag: %b"
                    , gameType
                    , isFreeFlag
                );

                this.nativeCall("onMarSDKLoginSuccess", gameType, isFreeFlag);
            } break;
            case MARCode.CODE_LOGIN_FAIL: {
                int gameType = MARSDK.getInstance().getGameType();

                this.logWarning("login fail gameType: %d"
                    , gameType
                );

                this.nativeCall("onMarSDKLoginFail", gameType);
            } break;
            case MARCode.CODE_LOGIN_TIMEOUT: {
                this.logWarning("login timeout");

                this.nativeCall("onMarSDKLoginTimeout");
            } break;
            default: {
                this.logWarning("login undefined code: %d"
                    , _code
                );
            }
        }
    }
    
    @Override
    public void onSwitchAccount(UToken _uToken) {
        this.logInfo("onSwitchAccount uToken: %s"
            , _uToken
        );

        if (_uToken != null) {
            this.nativeCall("onMarSDKSwitchAccount");
        }
    }
    
    @Override
    public void onLogout() {
        this.logInfo("onLogout");

        this.nativeCall("onMarSDKLogout");
    }    
    
    @Override
    public void onPayResult(int _code, String _msg) {
        this.logInfo("onPayResult code: %d msg: %s"
            , _code
            , _msg
        );
        
        try {
            JSONObject json = new JSONObject(_msg);

            String productId = json.getString("productId");
            int payResult = json.getInt("payResult");

            if (payResult == 0) {
                String orderId = json.getString("orderId");

                this.logInfo("pay complete productId: %s orderId: %s"
                    , productId
                    , orderId
                );

                this.nativeCall("onMarSDKPaySuccess", productId, orderId);
            } else {
                this.logError("[ERROR] pay fail productId: %s [result %d]"
                    , productId
                    , payResult
                );

                this.nativeCall("onMarSDKPayFail", productId);
            }
        } catch (final JSONException e) {
            this.logError("[ERROR] pay msg: %s JSONException: %s"
                , _msg
                , e.getMessage()
            );

            String message = e.getMessage();

            this.nativeCall("onMarSDKPayError", _code, _msg, message);
        }
    }

    @Override
    public void onRedeemResult(String _msg) {
        this.logInfo("onRedeemResult msg: %s"
            , _msg
        );

        try {
            JSONObject json = new JSONObject(_msg);

            int propNumber = json.getInt("propNumber");
            String propType = json.getString("propType");
            String message = json.getString("msg");

            this.nativeCall("onMarSDKRedeemResult", propNumber, propType, message);
        } catch(final JSONException e) {
            this.logError("[ERROR] onRedeemResult msg: %s JSONException: %s"
                , _msg
                , e.getMessage()
            );

            String message = e.getMessage();

            this.nativeCall("onMarSDKRedeemError", _msg, message);
        }
    }

    @Override
    public void onResult(int _code, String _msg) {
        switch (_code) {
            case MARCode.CODE_AD_VIDEO_CALLBACK: {
                this.logInfo("onResult CODE_AD_VIDEO_CALLBACK: %s"
                    , _msg
                );

                String watchAdTime = this.getCurrentTime();

                this.nativeCall("onMarSDKAdVideoCallback", _msg, watchAdTime);
            } break;
            default: {
                this.logInfo("onResult code: %d msg: %s"
                    , _code
                    , _msg
                );

                this.nativeCall("onMarSDKResult", _code, _msg);
            } break;
        }
    }

    private String getCurrentTime() {
        Calendar calendar = MengineUtils.getCurrentCalendar("Asia/Beijing");
        int DATE = calendar.get(Calendar.DATE);
        int MONTH = calendar.get(Calendar.MONTH);
        int YEAR = calendar.get(Calendar.YEAR);
        String time = "" + DATE + "/" + MONTH + "/" + YEAR;

        return time;
    }
}
