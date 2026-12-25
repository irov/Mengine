package org.Mengine.Base;

import androidx.annotation.NonNull;

public interface MengineListenerUser extends MengineServiceInterface {
    void onMengineChangeUserId(@NonNull MengineApplication _application, String _oldUserId, String _newUserId);
    void onMengineRemoveUserData(@NonNull MengineApplication _application);
}