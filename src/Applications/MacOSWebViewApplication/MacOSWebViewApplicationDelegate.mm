#import "MacOSWebViewApplicationDelegate.h"

#include "Interface/LifecycleServiceInterface.h"
#include "Interface/WebViewPlatformServiceInterface.h"

#import "Platforms/AppleWebViewPlatform/AppleWebViewApplication.h"

#import "Environment/Apple/AppleApplicationConfig.h"
#import "Environment/MacOS/MacOSDetail.h"
#import "Environment/MacOS/MacOSLog.h"
#include "Environment/MacOS/MacOSUtils.h"
#include "Environment/MacOS/MacOSWebViewPlatformServiceExtensionInterface.h"

#include "Kernel/Logger.h"

@implementation MacOSWebViewApplicationDelegate

#pragma mark - Application

- (BOOL)initializeApplication {
    m_application = [[AppleWebViewApplication alloc] initWithHost:self];

    if ([m_application initializeApplication] == NO) {
        return NO;
    }

    m_proxyDelegates = [[NSMutableArray alloc] init];
    NSArray<NSString *> * proxyClassNames = [AppleApplicationConfig getDelegateClassNames];
    NSString * proxyError = nil;

    if ([MacOSDetail createProxyDelegates:m_proxyDelegates classNames:proxyClassNames error:&proxyError] == NO) {
        MACOS_LOGGER_ERROR( @"%@"
            , proxyError
        );

        return NO;
    }

    if ([m_application runEngine] == NO) {
        return NO;
    }

    return YES;
}

- (void)finalizeApplication {
    [m_proxyDelegates removeAllObjects];
    m_proxyDelegates = nil;

    [m_application finalizeApplication];
    m_application = nil;
}

- (void)stopApplication {
    [self finalizeApplication];
    [NSApp terminate:nil];
}

- (void)failApplication:(NSString *)_message {
    const Mengine::Char * message = _message.UTF8String;

    // Plugins receive records from the logger service, they are released together with the engine.
    if (SERVICE_PROVIDER_EXIST() == true) {
        LOGGER_FATAL( "%s"
            , message
        );
    } else {
        MACOS_LOGGER_FATAL( @"%@"
            , _message
        );
    }

    [self finalizeApplication];

    if ([NSProcessInfo.processInfo.arguments containsObject:@"--cli"] == NO) {
        Mengine::Helper::MacOSShowFatalAlert( "Mengine fatal error", message );
    }

    ::exit( EXIT_FAILURE );
}

#pragma mark - WebView

- (WKWebView *)browser {
    WKWebView * browser = [m_application browser];

    return browser;
}

#pragma mark - Logging

- (void)log:(AppleLogRecordParam *)_record {
    [MacOSDetail log:_record];
}

- (void)eventLog:(AppleLogRecordParam *)_record {
    [m_application eventLog:_record];
}

#pragma mark - NSApplicationDelegate

- (void)applicationDidFinishLaunching:(NSNotification *)_notification {
    MENGINE_UNUSED( _notification );

    if ([self initializeApplication] == NO) {
        [self failApplication:@"Mengine engine failed to start. The application cannot continue."];

        return;
    }

    NSString * title = [NSBundle.mainBundle objectForInfoDictionaryKey:@"CFBundleDisplayName"] ?: @"Mengine WebView";
    bool hidden = [NSProcessInfo.processInfo.arguments containsObject:@"--windowhidden"] == YES;

    Mengine::MacOSWebViewPlatformServiceExtensionInterface * platform = WEBVIEW_PLATFORM_SERVICE()
        ->getDynamicUnknown();

    if (platform->createWindow( title, hidden ) == false) {
        [self failApplication:@"WebView failed to start. The application cannot continue."];

        return;
    }

    NSWindow * window = platform->getNSWindow();
    window.delegate = self;

    if ([m_application openContent] == NO) {
        [self failApplication:@"WebView content failed to open. The application cannot continue."];
    }
}

- (void)applicationDidBecomeActive:(NSNotification *)_notification {
    MENGINE_UNUSED( _notification );

    if (SERVICE_PROVIDER_EXIST() == false) {
        return;
    }

    LIFECYCLE_SERVICE()
        ->onApplicationDidBecomeActive();
}

- (void)applicationWillResignActive:(NSNotification *)_notification {
    MENGINE_UNUSED( _notification );

    if (SERVICE_PROVIDER_EXIST() == false) {
        return;
    }

    LIFECYCLE_SERVICE()
        ->onApplicationWillResignActive();
}

- (void)applicationWillTerminate:(NSNotification *)_notification {
    MENGINE_UNUSED( _notification );

    if (SERVICE_PROVIDER_EXIST() == false) {
        [self finalizeApplication];

        return;
    }

    LIFECYCLE_SERVICE()
        ->onApplicationWillTerminate();

    [self finalizeApplication];
}

- (BOOL)applicationShouldTerminateAfterLastWindowClosed:(NSApplication *)_application {
    MENGINE_UNUSED( _application );

    return YES;
}

#pragma mark - NSWindowDelegate

- (void)windowWillClose:(NSNotification *)_notification {
    MENGINE_UNUSED( _notification );

    [NSApp terminate:nil];
}

@end
