package org.Mengine.Base;

import androidx.annotation.NonNull;

public class MengineFragmentAnalytics extends MengineFragment<MengineListenerAnalytics> {
    static public MengineFragmentAnalytics INSTANCE = null;

    static protected String m_screenType = "unknown";
    static protected String m_screenName = "unknown";

    static public String getScreenType() {
        return m_screenType;
    }

    static public String getScreenName() {
        return m_screenName;
    }

    MengineFragmentAnalytics() {
        super(MengineListenerAnalytics.class);

        INSTANCE = this;
    }

    public void analyticsEvent(@NonNull MengineParamAnalyticsEvent _param) {
        this.propagate(MengineListenerAnalytics::onMengineAnalyticsEvent, _param);
    }

    public void analyticsScreenView(@NonNull String _screenType, @NonNull String _screenName) {
        m_screenType = _screenType;
        m_screenName = _screenName;

        MengineApplication.INSTANCE.setState("current.screen", _screenType + "." + _screenName);

        this.propagate(MengineListenerAnalytics::onMengineAnalyticsScreenView, _screenType, _screenName);
    }

    public void analyticsFlush() {
        this.propagate(MengineListenerAnalytics::onMengineAnalyticsFlush);
    }
}
