#pragma once

#include "Kernel/Mixin.h"

#import <UIKit/UIKit.h>

namespace Mengine
{
    class iOSWebViewPlatformServiceExtensionInterface
        : public Mixin
    {
    public:
        virtual bool attachScene( UIWindowScene * _scene ) = 0;
        virtual UIWindow * getUIWindow() const = 0;
    };
}
