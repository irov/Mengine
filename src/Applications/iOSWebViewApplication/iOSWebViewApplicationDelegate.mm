#import "iOSWebViewApplicationDelegate.h"

#include "Interface/LifecycleServiceInterface.h"
#include "Interface/WebViewPlatformServiceInterface.h"

#import "iOSWebViewSceneDelegate.h"

#import "Platforms/AppleWebViewPlatform/AppleWebViewApplication.h"

#import "Environment/Apple/AppleApplicationConfig.h"
#import "Environment/iOS/iOSDetail.h"
#include "Environment/iOS/iOSWebViewPlatformServiceExtensionInterface.h"

@implementation iOSWebViewApplicationDelegate

#pragma mark - Application

- (instancetype)init {
    NSArray<NSString *> * delegateClassNames = [AppleApplicationConfig getDelegateClassNames];

    self = [super initWithPluginDelegates:delegateClassNames];

    return self;
}

- (BOOL)initializeApplication {
    NSArray<NSString *> * arguments = NSProcessInfo.processInfo.arguments;

    [self forEachPluginWithSelector:@selector(onBootstrapBegin:) block:^(id<iOSPluginInterface> _plugin) {
        [_plugin onBootstrapBegin:arguments];
    }];

    m_application = [[AppleWebViewApplication alloc] initWithHost:self];

    if ([m_application initializeApplication] == NO) {
        return NO;
    }

    [self forEachPluginWithSelector:@selector(onBootstrapEnd) block:^(id<iOSPluginInterface> _plugin) {
        [_plugin onBootstrapEnd];
    }];

    [self forEachPluginWithSelector:@selector(onRunBegin) block:^(id<iOSPluginInterface> _plugin) {
        [_plugin onRunBegin];
    }];

    if ([m_application runEngine] == NO) {
        return NO;
    }

    [self forEachPluginWithSelector:@selector(onRunEnd) block:^(id<iOSPluginInterface> _plugin) {
        [_plugin onRunEnd];
    }];

    return YES;
}

- (void)finalizeApplication {
    if (SERVICE_PROVIDER_EXIST() == true) {
        [self stopPlugins];
    }

    [m_application finalizeApplication];
    m_application = nil;
}

- (void)stopPlugins {
    [self forEachPluginWithSelector:@selector(onStopBegin) block:^(id<iOSPluginInterface> _plugin) {
        [_plugin onStopBegin];
    }];

    [m_application stopEngine];

    [self forEachPluginWithSelector:@selector(onStopEnd) block:^(id<iOSPluginInterface> _plugin) {
        [_plugin onStopEnd];
    }];

    [self forEachPluginWithSelector:@selector(onFinalize) block:^(id<iOSPluginInterface> _plugin) {
        [_plugin onFinalize];
    }];
}

- (void)stopApplication {
    [self finalizeApplication];
}

- (void)failApplication:(NSString *)_message {
    [self reportFatalLaunchFailure:@"%@", _message];
    [self finalizeApplication];
}

#pragma mark - Scene

- (void)connectScene:(UIWindowScene *)_scene {
    if (SERVICE_PROVIDER_EXIST() == false) {
        return;
    }

    Mengine::iOSWebViewPlatformServiceExtensionInterface * platform = WEBVIEW_PLATFORM_SERVICE()
        ->getDynamicUnknown();

    if (platform->attachScene( _scene ) == false) {
        [self failApplication:@"WebView failed to start. The application cannot continue."];

        return;
    }

    if ([m_application openContent] == NO) {
        [self failApplication:@"WebView content failed to open. The application cannot continue."];
    }
}

- (void)disconnectScene {
    [m_application closeContent];
}

#pragma mark - WebView

- (WKWebView *)browser {
    WKWebView * browser = [m_application browser];

    return browser;
}

#pragma mark - Logging

- (void)log:(AppleLogRecordParam *)_record {
    [iOSDetail log:_record];
}

- (void)eventLog:(AppleLogRecordParam *)_record {
    [super eventLog:_record];

    [m_application eventLog:_record];
}

#pragma mark - iOSUIBaseApplicationDelegate

- (void)onApplicationDidFinishLaunching {
    if ([self initializeApplication] == NO) {
        [self failApplication:@"Mengine engine failed to start. The application cannot continue."];
    }
}

- (void)onApplicationDidBecomeActive {
    if (SERVICE_PROVIDER_EXIST() == false) {
        return;
    }

    LIFECYCLE_SERVICE()
        ->onApplicationDidBecomeActive();

    [m_application resumeRuntime];
}

- (void)onApplicationWillEnterForeground {
    if (SERVICE_PROVIDER_EXIST() == false) {
        return;
    }

    LIFECYCLE_SERVICE()
        ->onApplicationWillEnterForeground();
}

- (void)onApplicationDidEnterBackground {
    if (SERVICE_PROVIDER_EXIST() == false) {
        return;
    }

    LIFECYCLE_SERVICE()
        ->onApplicationDidEnterBackground();
}

- (void)onApplicationWillResignActive {
    if (SERVICE_PROVIDER_EXIST() == false) {
        return;
    }

    const Mengine::Configuration & configuration = SERVICE_PROVIDER_GET()
        ->getConfiguration();

    if (configuration.nopause == false) {
        [m_application pauseRuntime];
    }

    LIFECYCLE_SERVICE()
        ->onApplicationWillResignActive();
}

- (void)onApplicationWillTerminate {
    if (SERVICE_PROVIDER_EXIST() == true) {
        LIFECYCLE_SERVICE()
            ->onApplicationWillTerminate();
    }

    [self finalizeApplication];
}

#pragma mark - UIApplicationDelegate

- (UISceneConfiguration *)application:(UIApplication *)_application configurationForConnectingSceneSession:(UISceneSession *)_session options:(UISceneConnectionOptions *)_options {
    MENGINE_UNUSED( _application );
    MENGINE_UNUSED( _options );

    UISceneSessionRole role = _session.role;
    UISceneConfiguration * configuration = [[UISceneConfiguration alloc] initWithName:@"WebView" sessionRole:role];
    configuration.delegateClass = iOSWebViewSceneDelegate.class;

    return configuration;
}

- (void)applicationDidReceiveMemoryWarning:(UIApplication *)_application {
    MENGINE_UNUSED( _application );

    if (SERVICE_PROVIDER_EXIST() == false) {
        return;
    }

    LIFECYCLE_SERVICE()
        ->onApplicationDidReceiveMemoryWarning();
}

@end
