package org.Mengine.Base;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Build;
import android.os.ext.SdkExtensions;

import androidx.annotation.NonNull;

import java.util.HashSet;
import java.util.Set;

public class MengineMonitorConnectivityStatusService extends MengineService implements MengineListenerApplication {
    public static final String SERVICE_NAME = "MonitorConnStatus";
    public static final boolean SERVICE_EMBEDDING = true;

    private ConnectivityManager.NetworkCallback m_networkCallback;
    private final Set<Network> m_networks = new HashSet<>();

    private static MengineNetworkTransport getNetworkTransport(@NonNull NetworkCapabilities _networkCapabilities) {
        if (_networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true) {
            return MengineNetworkTransport.NETWORKTRANSPORT_CELLULAR;
        }

        if (_networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
            return MengineNetworkTransport.NETWORKTRANSPORT_WIFI;
        }

        if (_networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) == true) {
            return MengineNetworkTransport.NETWORKTRANSPORT_BLUETOOTH;
        }

        if (_networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true) {
            return MengineNetworkTransport.NETWORKTRANSPORT_ETHERNET;
        }

        if (_networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true) {
            return MengineNetworkTransport.NETWORKTRANSPORT_VPN;
        }

        if (_networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI_AWARE) == true) {
            return MengineNetworkTransport.NETWORKTRANSPORT_WIFI_AWARE;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            if (_networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_LOWPAN) == true) {
                return MengineNetworkTransport.NETWORKTRANSPORT_LOWPAN;
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (SdkExtensions.getExtensionVersion(Build.VERSION_CODES.UPSIDE_DOWN_CAKE) >= 12) {
                if (_networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_USB) == true) {
                    return MengineNetworkTransport.NETWORKTRANSPORT_USB;
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (SdkExtensions.getExtensionVersion(Build.VERSION_CODES.UPSIDE_DOWN_CAKE) >= 7) {
                if (_networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_THREAD) == true) {
                    return MengineNetworkTransport.NETWORKTRANSPORT_THREAD;
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (SdkExtensions.getExtensionVersion(Build.VERSION_CODES.UPSIDE_DOWN_CAKE) >= 12) {
                if (_networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_SATELLITE) == true) {
                    return MengineNetworkTransport.NETWORKTRANSPORT_SATELLITE;
                }
            }
        }

        return MengineNetworkTransport.NETWORKTRANSPORT_UNKNOWN;
    }

    private void recomputeAndPublish(@NonNull ConnectivityManager _cm) {
        boolean previousAvailable = MengineNetwork.isNetworkAvailable();
        boolean available = false;
        boolean unmetered = false;
        MengineNetworkTransport transport = MengineNetworkTransport.NETWORKTRANSPORT_UNKNOWN;

        try {
            Network[] networks;

            synchronized (m_networks) {
                networks = m_networks.toArray(new Network[0]);
            }

            for (Network network : networks) {
                NetworkCapabilities nc = _cm.getNetworkCapabilities(network);

                if (nc == null) {
                    continue;
                }

                if (nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == false) {
                    continue;
                }

                if (nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == false) {
                    continue;
                }

                available = true;
                unmetered = nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED);
                transport = MengineMonitorConnectivityStatusService.getNetworkTransport(nc);

                break;
            }
        } catch (SecurityException e) {
            MengineMonitorConnectivityStatusService.this.logError("SecurityException ACCESS_NETWORK_STATE missing [exception: %s]"
                , e.getMessage()
            );
        }

        MengineNetwork.setNetworkAvailable(available);
        MengineNetwork.setNetworkUnmetered(unmetered);
        MengineNetwork.setNetworkTransport(transport);

        if (previousAvailable == available) {
            return;
        }

        MengineFragmentConnectivity.INSTANCE.connectivityChanged(available);

        if (available == true) {
            this.nativeCall("onAndroidNetworkAvailable");
        } else {
            this.nativeCall("onAndroidNetworkLost");
        }
    }

    @Override
    public void onAppCreate(@NonNull MengineApplication _application) {
        Context context = _application.getApplicationContext();
        ConnectivityManager cm = context.getSystemService(ConnectivityManager.class);

        if (cm == null) {
            this.logError("invalid get ConnectivityManager");

            return;
        }

        ConnectivityManager.NetworkCallback networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(@NonNull Network _network) {
                super.onAvailable(_network);

                synchronized (m_networks) {
                    m_networks.add(_network);
                }

                MengineMonitorConnectivityStatusService.this.logInfo("network %s available"
                    , _network.toString()
                );

                MengineMonitorConnectivityStatusService.this.recomputeAndPublish(cm);
            }

            @Override
            public void onLost(@NonNull Network _network) {
                super.onLost(_network);

                synchronized (m_networks) {
                    m_networks.remove(_network);
                }

                MengineMonitorConnectivityStatusService.this.logInfo("network %s lost"
                    , _network.toString()
                );

                MengineMonitorConnectivityStatusService.this.recomputeAndPublish(cm);
            }

            @Override
            public void onCapabilitiesChanged(@NonNull Network _network, @NonNull NetworkCapabilities _networkCapabilities) {
                super.onCapabilitiesChanged(_network, _networkCapabilities);

                synchronized (m_networks) {
                    m_networks.add(_network);
                }

                final boolean unmetered = _networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED);
                MengineNetworkTransport transport = MengineMonitorConnectivityStatusService.getNetworkTransport(_networkCapabilities);

                MengineMonitorConnectivityStatusService.this.logDebug("network %s capabilities changed unmetered: %b transport: %s"
                    , _network.toString()
                    , unmetered
                    , transport
                );

                MengineMonitorConnectivityStatusService.this.recomputeAndPublish(cm);
            }
        };

        try {
            NetworkRequest request = new NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build();

            Network activeNetwork = cm.getActiveNetwork();

            if (activeNetwork != null) {
                synchronized (m_networks) {
                    m_networks.add(activeNetwork);
                }
            }

            cm.registerNetworkCallback(request, networkCallback);

            m_networkCallback = networkCallback;
        } catch (Exception e) {
            this.logError("invalid registerNetworkCallback: %s"
                , e.getMessage()
            );
        }

        this.recomputeAndPublish(cm);
    }

    @Override
    public void onAppTerminate(@NonNull MengineApplication _application) {
        if (m_networkCallback == null) {
            return;
        }

        Context context = _application.getApplicationContext();

        ConnectivityManager cm = context.getSystemService(ConnectivityManager.class);

        if (cm != null) {
            try {
                cm.unregisterNetworkCallback(m_networkCallback);
            } catch (Exception e) {
                this.logError("invalid unregisterNetworkCallback: %s"
                    , e.getMessage()
                );
            }
        }

        m_networkCallback = null;

        synchronized (m_networks) {
            m_networks.clear();
        }
    }
}
