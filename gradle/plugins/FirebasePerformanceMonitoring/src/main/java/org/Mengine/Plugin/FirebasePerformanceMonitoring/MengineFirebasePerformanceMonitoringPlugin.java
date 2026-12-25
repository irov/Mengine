package org.Mengine.Plugin.FirebasePerformanceMonitoring;

import androidx.annotation.NonNull;

import com.google.firebase.perf.FirebasePerformance;

import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineListenerApplication;
import org.Mengine.Base.MengineListenerPerformance;
import org.Mengine.Base.MengineListenerTransparencyConsent;
import org.Mengine.Base.MengineParamTransparencyConsent;
import org.Mengine.Base.MenginePerformanceTrace;
import org.Mengine.Base.MenginePerformanceTraceProvider;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineServiceInvalidInitializeException;

import java.util.Map;

public class MengineFirebasePerformanceMonitoringPlugin extends MengineService implements MengineListenerApplication, MengineListenerPerformance, MengineListenerTransparencyConsent {
    public static final String SERVICE_NAME = "FBPMonitoring";
    public static final boolean SERVICE_EMBEDDING = true;

    @Override
    public void onAppPrepare(@NonNull MengineApplication application) throws MengineServiceInvalidInitializeException {
        MengineParamTransparencyConsent consent = application.getTransparencyConsent();
        this.onMengineTransparencyConsent(application, consent);
    }

    @Override
    public void onMengineTransparencyConsent(@NonNull MengineApplication application, @NonNull MengineParamTransparencyConsent consent) {
        // Keep the SDK's last setting for the app start trace until consent is resolved.
        if (consent.isPending() == true) {
            return;
        }

        boolean enabled = consent.getConsentAnalyticsStorage();
        FirebasePerformance performance = FirebasePerformance.getInstance();
        performance.setPerformanceCollectionEnabled(enabled);
    }

    @Override
    public void onMenginePerformanceTraceStart(@NonNull MengineApplication application, @NonNull MenginePerformanceTrace trace, String name, Map<String, String> attributes) {
        MenginePerformanceTraceProvider provider = new MengineFirebasePerformanceTraceProvider(name, attributes);

        trace.addProvider(provider);
    }
}
