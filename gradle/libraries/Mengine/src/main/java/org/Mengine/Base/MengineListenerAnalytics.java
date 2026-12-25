package org.Mengine.Base;

import androidx.annotation.NonNull;

public interface MengineListenerAnalytics extends MengineServiceInterface {
    default void onMengineAnalyticsEvent(@NonNull MengineApplication _application, @NonNull MengineParamAnalyticsEvent _param) {
        //Empty
    }

    default void onMengineAnalyticsScreenView(@NonNull MengineApplication _application, @NonNull String _screenType, @NonNull String _screenName) {
        //Empty
    }

    default void onMengineAnalyticsFlush(@NonNull MengineApplication _application) {
        //Empty
    }
}
