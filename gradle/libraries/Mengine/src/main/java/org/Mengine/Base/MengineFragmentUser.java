package org.Mengine.Base;

public class MengineFragmentUser extends MengineFragment<MengineListenerUser> {
    public static MengineFragmentUser INSTANCE = null;

    MengineFragmentUser() {
        super(MengineListenerUser.class);

        INSTANCE = this;
    }

    public void changeUserId(String _oldUserId, String _newUserId) {
        this.propagate(MengineListenerUser::onMengineChangeUserId, _oldUserId, _newUserId);
    }

    public void removeUserData() {
        this.propagate(MengineListenerUser::onMengineRemoveUserData);
    }
}