#pragma once

#include "Interface/WebViewPlatformExtensionInterface.h"

#import <Foundation/Foundation.h>

@class WKWebView;

namespace Mengine
{
    class AppleWebViewPlatformServiceExtensionInterface
        : public WebViewPlatformExtensionInterface
    {
    public:
        typedef Lambda<void( NSString * )> LambdaContentFailure;

    public:
        virtual void setContentFailureCallback( const LambdaContentFailure & _callback ) = 0;
        virtual WKWebView * getWKWebView() const = 0;
    };
}
