package org.Mengine.Plugin.FirebaseMessaging;

import androidx.annotation.NonNull;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import org.Mengine.Base.MengineFragmentRemoteMessage;
import org.Mengine.Base.MengineParamRemoteMessage;

import java.util.HashMap;
import java.util.Map;

public class MengineFirebaseMessagingService extends FirebaseMessagingService {
    @Override
    public void onMessageReceived(@NonNull RemoteMessage _remoteMessage) {
        super.onMessageReceived(_remoteMessage);

        String messageId = _remoteMessage.getMessageId();
        String from = _remoteMessage.getFrom();
        String collapseKey = _remoteMessage.getCollapseKey();
        Map<String, String> data = _remoteMessage.getData();

        MengineParamRemoteMessage message = new MengineParamRemoteMessage();
        message.REMOTEMESSAGE_ID = messageId;
        message.REMOTEMESSAGE_FROM = from;
        message.REMOTEMESSAGE_COLLAPSE_KEY = collapseKey;

        message.REMOTEMESSAGE_DATA = new HashMap<>();
        message.REMOTEMESSAGE_DATA.putAll(data);

        MengineFragmentRemoteMessage.INSTANCE.remoteMessageReceived(message);
    }

    @Override
    public void onDeletedMessages() {
        super.onDeletedMessages();

        MengineFragmentRemoteMessage.INSTANCE.remoteMessageDeleted();
    }

    @Override
    public void onNewToken(@NonNull String _token) {
        super.onNewToken(_token);

        MengineFragmentRemoteMessage.INSTANCE.remoteMessageNewToken(_token);
    }
}
