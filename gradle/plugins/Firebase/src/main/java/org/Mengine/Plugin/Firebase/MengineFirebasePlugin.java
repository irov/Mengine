package org.Mengine.Plugin.Firebase;

import androidx.annotation.NonNull;

import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineListenerApplication;
import org.Mengine.Base.MengineServiceInvalidInitializeException;

import com.google.firebase.FirebaseApp;

public class MengineFirebasePlugin extends MengineService implements MengineListenerApplication {
    public static final String SERVICE_NAME = "Firebase";

    @Override
    public void onAppInit(@NonNull MengineApplication _application, boolean _isMainProcess) throws MengineServiceInvalidInitializeException {
        FirebaseApp firebaseApp = FirebaseApp.initializeApp(_application);

        if (firebaseApp == null) {
            this.invalidInitialize("failed to initialize FirebaseApp");
        }
    }
}
