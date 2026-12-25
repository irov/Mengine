#pragma once

#include "Platforms/AppleWebViewPlatform/AppleWebViewPlatformService.h"

#include "Environment/iOS/iOSWebViewPlatformServiceExtensionInterface.h"

namespace Mengine
{
    class iOSWebViewPlatformService
        : public AppleWebViewPlatformService
        , public iOSWebViewPlatformServiceExtensionInterface
    {
    public:
        iOSWebViewPlatformService();
        ~iOSWebViewPlatformService() override;

    public:
        bool attachScene( UIWindowScene * _scene ) override;
        UIWindow * getUIWindow() const override;

    protected:
        void _closeWindow() override;

    protected:
        UIWindow * m_window;
    };
}
