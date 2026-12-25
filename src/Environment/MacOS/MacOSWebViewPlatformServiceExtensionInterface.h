#pragma once

#include "Kernel/Mixin.h"

#import <AppKit/AppKit.h>

namespace Mengine
{
    class MacOSWebViewPlatformServiceExtensionInterface
        : public Mixin
    {
    public:
        virtual bool createWindow( NSString * _title, bool _hidden ) = 0;
        virtual NSWindow * getNSWindow() const = 0;
    };
}
