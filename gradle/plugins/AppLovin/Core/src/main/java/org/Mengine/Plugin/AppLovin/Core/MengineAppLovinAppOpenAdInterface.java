package org.Mengine.Plugin.AppLovin.Core;

public interface MengineAppLovinAppOpenAdInterface extends MengineAppLovinAdInterface {
    boolean canYouShowAppOpen(String _placement);

    boolean showAppOpen(String _placement);
}
