#pragma once

#include "Platforms/AppleWebViewPlatform/AppleWebViewPlatformService.h"

#include "Environment/MacOS/MacOSWebViewPlatformServiceExtensionInterface.h"

namespace Mengine
{
    class MacOSWebViewPlatformService
        : public AppleWebViewPlatformService
        , public MacOSWebViewPlatformServiceExtensionInterface
    {
    public:
        MacOSWebViewPlatformService();
        ~MacOSWebViewPlatformService() override;

    public:
        bool createWindow( NSString * _title, bool _hidden ) override;
        NSWindow * getNSWindow() const override;

    protected:
        void _closeWindow() override;

    protected:
        void addKeyMonitor_();
        void removeKeyMonitor_();

    protected:
        NSWindow * m_window;
        id m_keyMonitor;
    };
}
