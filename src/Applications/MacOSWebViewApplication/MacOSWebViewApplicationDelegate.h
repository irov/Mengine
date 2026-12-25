#pragma once

#import "Environment/MacOS/MacOSMainApplicationDelegateInterface.h"
#import "Environment/MacOS/MacOSProxyApplicationDelegateInterface.h"

#import "Platforms/AppleWebViewPlatform/AppleWebViewApplicationHostInterface.h"

#import <AppKit/AppKit.h>

NS_ASSUME_NONNULL_BEGIN

@class AppleWebViewApplication;
@class WKWebView;

@interface MacOSWebViewApplicationDelegate : NSObject<NSApplicationDelegate, NSWindowDelegate, MacOSMainApplicationDelegateInterface, AppleWebViewApplicationHostInterface> {
@private
    AppleWebViewApplication * m_application;
    NSMutableArray<id<MacOSProxyApplicationDelegateInterface>> * m_proxyDelegates;
}

- (nullable WKWebView *)browser;

- (BOOL)initializeApplication;
- (void)finalizeApplication;

@end

NS_ASSUME_NONNULL_END
