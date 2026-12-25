package org.Mengine.Plugin.GoogleAdvertising;

import android.content.Context;

import androidx.annotation.NonNull;

import com.google.android.gms.ads.identifier.AdvertisingIdClient;
import com.google.android.gms.common.GooglePlayServicesNotAvailableException;
import com.google.android.gms.common.GooglePlayServicesRepairableException;

import org.Mengine.Base.MengineApplication;
import org.Mengine.Base.MengineBundle;
import org.Mengine.Base.MengineFragmentAdvertisingId;
import org.Mengine.Base.MengineService;
import org.Mengine.Base.MengineListenerApplication;
import org.Mengine.Base.MengineListenerTransparencyConsent;
import org.Mengine.Base.MengineServiceInvalidInitializeException;
import org.Mengine.Base.MengineParamTransparencyConsent;
import org.Mengine.Base.MengineUtils;
import org.Mengine.Plugin.GoogleService.MengineGoogleServicePlugin;

import java.io.IOException;
import java.util.Objects;

public class MengineGoogleAdvertisingPlugin extends MengineService implements MengineListenerApplication, MengineListenerTransparencyConsent {
    public static final String SERVICE_NAME = "Advertising";
    public static final int SAVE_VERSION = 1;

    protected String m_advertisingId;
    protected boolean m_advertisingLimitTrackingEnabled = false;
    protected boolean m_advertisingLimitTrackingFetch = false;

    protected final Object m_synchronizationAdvertising = new Object();

    private Thread m_advertisingThread;
    private long m_advertisingRequestId = 0L;
    private boolean m_advertisingConsentGranted = false;

    @Override
    public boolean onAvailable(@NonNull MengineApplication _application) {
        if (MengineGoogleServicePlugin.isGooglePlayServicesAvailable(_application) == false) {
            return false;
        }

        return true;
    }

    @Override
    public MengineBundle onSave(@NonNull MengineApplication _application) {
        MengineBundle bundle = new MengineBundle();

        bundle.putInt("version", SAVE_VERSION);

        synchronized (m_synchronizationAdvertising) {
            bundle.putString("advertisingId", m_advertisingId);
            bundle.putBoolean("advertisingLimitTrackingEnabled", m_advertisingLimitTrackingEnabled);
            bundle.putBoolean("advertisingLimitTrackingFetch", m_advertisingLimitTrackingFetch);
        }

        return bundle;
    }

    @Override
    public void onLoad(@NonNull MengineApplication _application, @NonNull MengineBundle _bundle) {
        int version = _bundle.getInt("version", 0);

        synchronized (m_synchronizationAdvertising) {
            m_advertisingId = _bundle.getString("advertisingId", MengineFragmentAdvertisingId.LIMIT_ADVERTISING_ID);
            m_advertisingLimitTrackingEnabled = _bundle.getBoolean("advertisingLimitTrackingEnabled", true);
            m_advertisingLimitTrackingFetch = _bundle.getBoolean("advertisingLimitTrackingFetch", false);
        }
    }

    @Override
    public void onAppCreate(@NonNull MengineApplication _application) throws MengineServiceInvalidInitializeException {
        MengineParamTransparencyConsent tcParam = _application.getTransparencyConsent();

        this.onMengineTransparencyConsent(_application, tcParam);
    }

    @Override
    public void onMengineTransparencyConsent(@NonNull MengineApplication _application, @NonNull MengineParamTransparencyConsent _tcParam) {
        boolean attributionAllowed = _tcParam.getConsentAttribution();

        this.updateAdvertisingConsent(_application, attributionAllowed);
    }

    private void updateAdvertisingConsent(@NonNull MengineApplication _application, boolean _attributionAllowed) {
        synchronized (m_synchronizationAdvertising) {
            m_advertisingConsentGranted = _attributionAllowed;
        }

        if (_attributionAllowed == false) {
            this.logInfo("AdvertisingId disabled by attribution consent");

            synchronized (m_synchronizationAdvertising) {
                m_advertisingRequestId += 1L;

                if (m_advertisingThread != null) {
                    m_advertisingThread.interrupt();
                    m_advertisingThread = null;
                }

                m_advertisingId = MengineFragmentAdvertisingId.LIMIT_ADVERTISING_ID;
                m_advertisingLimitTrackingEnabled = true;
                m_advertisingLimitTrackingFetch = true;
            }

            MengineFragmentAdvertisingId.INSTANCE.setAdvertisingId(m_advertisingId, true);

            return;
        }

        this.requestAdvertisingId(_application);
    }

    private void requestAdvertisingId(@NonNull MengineApplication _application) {
        final long requestId;

        synchronized (m_synchronizationAdvertising) {
            if (m_advertisingLimitTrackingFetch == true) {
                this.logInfo("AdvertisingId: %s limit: %s"
                    , MengineUtils.getRedactedValue(m_advertisingId)
                    , m_advertisingLimitTrackingEnabled == true ? "true" : "false"
                );

                MengineFragmentAdvertisingId.INSTANCE.setAdvertisingId(m_advertisingId, m_advertisingLimitTrackingEnabled);
            }

            if (m_advertisingThread != null) {
                return;
            }

            m_advertisingRequestId += 1L;
            requestId = m_advertisingRequestId;
        }

        Runnable task = () -> {
            Context context = _application.getApplicationContext();

            AdvertisingIdClient.Info adInfo = null;

            try {
                adInfo = AdvertisingIdClient.getAdvertisingIdInfo(context);
            } catch (final IOException e) {
                this.logError("[ERROR] invalid get advertising id info IOException: %s"
                    , e.getMessage()
                );
            } catch (final IllegalStateException e) {
                this.logError("[ERROR] invalid get advertising id info IllegalStateException: %s"
                    , e.getMessage()
                );
            } catch (final GooglePlayServicesNotAvailableException e) {
                this.logError("[ERROR] invalid get advertising id info GooglePlayServicesNotAvailableException: %s"
                    , e.getMessage()
                );
            } catch (final GooglePlayServicesRepairableException e) {
                this.logError("[ERROR] invalid get advertising id info GooglePlayServicesRepairableException: %s"
                    , e.getMessage()
                );
            }

            this.postAdInfo(requestId, adInfo);
        };

        synchronized (m_synchronizationAdvertising) {
            if (requestId != m_advertisingRequestId || m_advertisingConsentGranted == false || m_advertisingThread != null) {
                return;
            }

            m_advertisingThread = new Thread(task, "MNGGAID");
            m_advertisingThread.start();
        }
    }

    @Override
    public void onAppTerminate(@NonNull MengineApplication _application) {
        synchronized (m_synchronizationAdvertising) {
            m_advertisingConsentGranted = false;
            m_advertisingRequestId += 1L;

            if (m_advertisingThread != null) {
                m_advertisingThread.interrupt();
                m_advertisingThread = null;
            }
        }
    }

    private void postAdInfo(long _requestId, AdvertisingIdClient.Info _adInfo) {
        synchronized (m_synchronizationAdvertising) {
            if (_requestId != m_advertisingRequestId || m_advertisingConsentGranted == false) {
                return;
            }

            String newAdvertisingId;
            boolean newAdvertisingLimitTrackingEnabled;

            if (_adInfo == null) {
                newAdvertisingId = MengineFragmentAdvertisingId.LIMIT_ADVERTISING_ID;
                newAdvertisingLimitTrackingEnabled = true;
            } else if (_adInfo.isLimitAdTrackingEnabled() == true) {
                newAdvertisingId = MengineFragmentAdvertisingId.LIMIT_ADVERTISING_ID;
                newAdvertisingLimitTrackingEnabled = true;
            } else {
                String adInfoAdvertisingId = _adInfo.getId();

                adInfoAdvertisingId = Objects.requireNonNullElse(adInfoAdvertisingId, MengineFragmentAdvertisingId.LIMIT_ADVERTISING_ID);

                if (Objects.equals(adInfoAdvertisingId, MengineFragmentAdvertisingId.LIMIT_ADVERTISING_ID) == true) {
                    newAdvertisingId = MengineFragmentAdvertisingId.LIMIT_ADVERTISING_ID;
                    newAdvertisingLimitTrackingEnabled = true;
                } else {
                    newAdvertisingId = adInfoAdvertisingId;
                    newAdvertisingLimitTrackingEnabled = false;
                }
            }

            m_advertisingLimitTrackingFetch = true;

            m_advertisingThread = null;

            if (Objects.equals(m_advertisingId, newAdvertisingId) == true && m_advertisingLimitTrackingEnabled == newAdvertisingLimitTrackingEnabled) {
                return;
            }

            m_advertisingId = newAdvertisingId;
            m_advertisingLimitTrackingEnabled = newAdvertisingLimitTrackingEnabled;
        }

        MengineUtils.performOnMainThread(() -> {
            this.logInfo("AdvertisingId: %s limit: %s"
                , MengineUtils.getRedactedValue(m_advertisingId)
                , m_advertisingLimitTrackingEnabled == true ? "true" : "false"
            );

            MengineFragmentAdvertisingId.INSTANCE.setAdvertisingId(m_advertisingId, m_advertisingLimitTrackingEnabled);
        });
    }
}
