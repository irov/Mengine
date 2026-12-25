package org.Mengine.Base;

public class MengineFragmentRemoteMessage extends MengineFragment<MengineListenerRemoteMessage> {
    public static MengineFragmentRemoteMessage INSTANCE = null;

    MengineFragmentRemoteMessage() {
        super(MengineListenerRemoteMessage.class);

        INSTANCE = this;
    }

    public boolean remoteMessageReceived(MengineParamRemoteMessage _message) {
        if( this.propagateB(MengineListenerRemoteMessage::onMengineRemoteMessageReceived, _message) == true ) {
            return true;
        }

        return false;
    }

    public void remoteMessageDeleted() {
        this.propagate(MengineListenerRemoteMessage::onMengineRemoteMessageDeleted);
    }

    public void remoteMessageNewToken(String _token) {
        this.propagate(MengineListenerRemoteMessage::onMengineRemoteMessageNewToken, _token);
    }
}
