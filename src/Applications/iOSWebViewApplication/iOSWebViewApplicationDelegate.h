#pragma once

#import "Environment/iOS/iOSUIBaseApplicationDelegate.h"

#import "Platforms/AppleWebViewPlatform/AppleWebViewApplicationHostInterface.h"

#import <UIKit/UIKit.h>

NS_ASSUME_NONNULL_BEGIN

@class AppleWebViewApplication;
@class WKWebView;

@interface iOSWebViewApplicationDelegate : iOSUIBaseApplicationDelegate<AppleWebViewApplicationHostInterface> {
@private
    AppleWebViewApplication * m_application;
}

- (nullable WKWebView *)browser;

- (BOOL)initializeApplication;
- (void)finalizeApplication;

- (void)connectScene:(UIWindowScene *)_scene;
- (void)disconnectScene;

@end

NS_ASSUME_NONNULL_END
