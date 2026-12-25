#import "iOSUIBaseApplicationDelegate.h"

#import "Environment/Apple/AppleBundle.h"
#import "Environment/Apple/AppleDetail.h"
#import "Environment/Apple/AppleLog.h"

#import "Environment/iOS/iOSApplication.h"
#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSLog.h"
#import "Environment/iOS/iOSNetwork.h"

typedef void (^iOSDidBecomeActiveOperationBlock)(void (^_completion)(void));

@interface iOSUIBaseApplicationDelegate ()

@property (nonatomic, strong) UIWindow * m_window;

@property (nonatomic, strong) NSMutableArray<id> * m_pluginDelegates;
@property (nonatomic, strong) NSMutableArray<iOSPluginInterface> * m_plugins;
@property (nonatomic, strong) NSMutableArray<iOSPluginLoggerDelegateInterface> * m_pluginLoggerDelegates;
@property (nonatomic, strong) NSMutableArray<iOSPluginConfigDelegateInterface> * m_pluginConfigDelegates;
@property (nonatomic, strong) NSMutableArray<iOSPluginAnalyticDelegateInterface> * m_pluginAnalyticDelegates;
@property (nonatomic, strong) NSMutableArray<iOSPluginAttributionDelegateInterface> * m_pluginAttributionDelegates;
@property (nonatomic, strong) NSMutableArray<iOSPluginUserIdDelegateInterface> * m_pluginUserIdDelegates;
@property (nonatomic, strong) NSMutableArray<iOSPluginAdRevenueDelegateInterface> * m_pluginAdRevenueDelegates;
@property (nonatomic, strong) NSMutableArray<iOSPluginAppTrackingTransparencyDelegateInterface> * m_pluginAppTrackingTransparencyDelegates;
@property (nonatomic, strong) NSMutableArray<iOSPluginTransparencyConsentDelegateInterface> * m_pluginTransparencyConsentDelegates;

@property (nonatomic, strong) NSMutableArray<iOSDidBecomeActiveOperationBlock> * m_didBecomeActiveOperations;
@property (nonatomic, assign) BOOL m_isProcessingDidBecomeActiveOperation;
@property (nonatomic, assign) BOOL m_isIdleTimerDisabled;
@property (nonatomic, assign) BOOL m_isApplicationForeground;
@property (nonatomic, assign) BOOL m_isApplicationTerminating;

@end

@implementation iOSUIBaseApplicationDelegate

- (instancetype)initWithPluginDelegates:(NSArray<NSString *> *)_pluginDelegates {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_pluginDelegates = [NSMutableArray<id> array];
    self.m_plugins = [NSMutableArray<iOSPluginInterface> array];
    self.m_pluginLoggerDelegates = [NSMutableArray<iOSPluginLoggerDelegateInterface> array];
    self.m_pluginConfigDelegates = [NSMutableArray<iOSPluginConfigDelegateInterface> array];
    self.m_pluginAnalyticDelegates = [NSMutableArray<iOSPluginAnalyticDelegateInterface> array];
    self.m_pluginAttributionDelegates = [NSMutableArray<iOSPluginAttributionDelegateInterface> array];
    self.m_pluginUserIdDelegates = [NSMutableArray<iOSPluginUserIdDelegateInterface> array];
    self.m_pluginAdRevenueDelegates = [NSMutableArray<iOSPluginAdRevenueDelegateInterface> array];
    self.m_pluginAppTrackingTransparencyDelegates = [NSMutableArray<iOSPluginAppTrackingTransparencyDelegateInterface> array];
    self.m_pluginTransparencyConsentDelegates = [NSMutableArray<iOSPluginTransparencyConsentDelegateInterface> array];

    self.m_didBecomeActiveOperations = [NSMutableArray<iOSDidBecomeActiveOperationBlock> array];
    self.m_isProcessingDidBecomeActiveOperation = NO;
    self.m_isApplicationForeground = NO;
    self.m_isApplicationTerminating = NO;

    NSNumber * idleTimerDisabled = [AppleBundle getApplicationConfigValue:@"IdleTimerDisabled"];
    self.m_isIdleTimerDisabled = idleTimerDisabled.boolValue;

    for (NSString * className in _pluginDelegates) {
        Class c = NSClassFromString(className);

        if (c == nil) {
            continue;
        }

        id delegate = [[c alloc] init];

        [self.m_pluginDelegates addObject:delegate];

        if ([delegate conformsToProtocol:@protocol(iOSPluginInterface)] == YES) {
            [self.m_plugins addObject:delegate];
        }

        if ([delegate conformsToProtocol:@protocol(iOSPluginLoggerDelegateInterface)] == YES) {
            [self.m_pluginLoggerDelegates addObject:delegate];
        }

        if ([delegate conformsToProtocol:@protocol(iOSPluginConfigDelegateInterface)] == YES) {
            [self.m_pluginConfigDelegates addObject:delegate];
        }

        if ([delegate conformsToProtocol:@protocol(iOSPluginAnalyticDelegateInterface)] == YES) {
            [self.m_pluginAnalyticDelegates addObject:delegate];
        }

        if ([delegate conformsToProtocol:@protocol(iOSPluginAttributionDelegateInterface)] == YES) {
            [self.m_pluginAttributionDelegates addObject:delegate];
        }

        if ([delegate conformsToProtocol:@protocol(iOSPluginUserIdDelegateInterface)] == YES) {
            [self.m_pluginUserIdDelegates addObject:delegate];
        }

        if ([delegate conformsToProtocol:@protocol(iOSPluginAdRevenueDelegateInterface)] == YES) {
            [self.m_pluginAdRevenueDelegates addObject:delegate];
        }

        if ([delegate conformsToProtocol:@protocol(iOSPluginAppTrackingTransparencyDelegateInterface)] == YES) {
            [self.m_pluginAppTrackingTransparencyDelegates addObject:delegate];
        }

        if ([delegate conformsToProtocol:@protocol(iOSPluginTransparencyConsentDelegateInterface)] == YES) {
            [self.m_pluginTransparencyConsentDelegates addObject:delegate];
        }
    }

    return self;
}

#pragma mark - iOSUIMainApplicationDelegateInterface Protocol

- (NSArray<iOSPluginInterface> *)getPlugins {
    return self.m_plugins;
}

- (NSArray<iOSPluginLoggerDelegateInterface> *)getPluginLoggerDelegates {
    return self.m_pluginLoggerDelegates;
}

- (NSArray<iOSPluginConfigDelegateInterface> *)getPluginConfigDelegates {
    return self.m_pluginConfigDelegates;
}

- (NSArray<iOSPluginAnalyticDelegateInterface> *)getPluginAnalyticDelegates {
    return self.m_pluginAnalyticDelegates;
}

- (NSArray<iOSPluginAttributionDelegateInterface> *)getPluginAttributionDelegates {
    return self.m_pluginAttributionDelegates;
}

- (NSArray<iOSPluginUserIdDelegateInterface> *)getPluginUserIdDelegates {
    return self.m_pluginUserIdDelegates;
}

- (NSArray<iOSPluginAdRevenueDelegateInterface> *)getPluginAdRevenueDelegates {
    return self.m_pluginAdRevenueDelegates;
}

- (NSArray<iOSPluginAppTrackingTransparencyDelegateInterface> *)getPluginAppTrackingTransparencyDelegates {
    return self.m_pluginAppTrackingTransparencyDelegates;
}

- (NSArray<iOSPluginTransparencyConsentDelegateInterface> *)getPluginTransparencyConsentDelegates {
    return self.m_pluginTransparencyConsentDelegates;
}

- (id _Nullable)getPluginDelegateOfClass:(Class)_delegateClass {
    for (id delegate in self.m_pluginDelegates) {
        if ([delegate isKindOfClass:_delegateClass] == NO) {
            continue;
        }

        return delegate;
    }

    return nil;
}

- (id _Nullable)getPluginDelegateOfProtocol:(Protocol *)_protocol {
    for (id delegate in self.m_pluginDelegates) {
        if ([delegate conformsToProtocol:_protocol] == NO) {
            continue;
        }

        return delegate;
    }

    return nil;
}

- (void)eventLog:(AppleLogRecordParam *)_record {
    @autoreleasepool {
        for (NSObject<iOSPluginLoggerDelegateInterface> * delegate in self.m_pluginLoggerDelegates) {
            [delegate onLogger:_record];
        }
    }
}

- (void)eventConfig:(NSDictionary *)_config ids:(NSDictionary *)_ids {
    @autoreleasepool {
        for (NSObject<iOSPluginConfigDelegateInterface> * delegate in self.m_pluginConfigDelegates) {
            [delegate onConfig:_config ids:_ids];
        }
    }
}

- (void)eventAnalytic:(NSString * _Nonnull)_event category:(iOSAnalyticsEventCategory)_category params:(NSDictionary * _Nonnull)_params {
    @autoreleasepool {
        for (NSObject<iOSPluginAnalyticDelegateInterface> * delegate in self.m_pluginAnalyticDelegates) {
            [delegate onAnalyticEvent:_event category:_category params:_params];
        }
    }
}

- (void)eventAnalyticScreen:(NSString *)_name type:(NSString *)_type {
    @autoreleasepool {
        for (NSObject<iOSPluginAnalyticDelegateInterface> * delegate in self.m_pluginAnalyticDelegates) {
            [delegate onAnalyticScreen:_name type:_type];
        }
    }
}

- (void)eventAnalyticFlush {
    @autoreleasepool {
        for (NSObject<iOSPluginAnalyticDelegateInterface> * delegate in self.m_pluginAnalyticDelegates) {
            [delegate onAnalyticFlush];
        }
    }
}

- (void)eventAttribution:(NSString *)_name value:(id)_value {
    @autoreleasepool {
        for (NSObject<iOSPluginAttributionDelegateInterface> * delegate in self.m_pluginAttributionDelegates) {
            [delegate onAttribution:_name value:_value];
        }
    }
}

- (void)eventSetUserId:(iOSUserParam *)_userId {
    @autoreleasepool {
        for (NSObject<iOSPluginUserIdDelegateInterface> * delegate in self.m_pluginUserIdDelegates) {
            [delegate onUserId:_userId];
        }
    }
}

- (void)eventRemoveUserData {
    @autoreleasepool {
        for (NSObject<iOSPluginUserIdDelegateInterface> * delegate in self.m_pluginUserIdDelegates) {
            [delegate onRemoveUserData];
        }
    }
}

- (void)eventAdRevenue:(iOSAdRevenueParam *)_revenue {
    @autoreleasepool {
        for (NSObject<iOSPluginAdRevenueDelegateInterface> * delegate in self.m_pluginAdRevenueDelegates) {
            [delegate onAdRevenue:_revenue];
        }
    }
}

- (void)eventAppTrackingTransparency:(iOSAppTrackingTransparencyParam * _Nonnull)_tracking {
    @autoreleasepool {
        for (NSObject<iOSPluginAppTrackingTransparencyDelegateInterface> * delegate in self.m_pluginAppTrackingTransparencyDelegates) {
            [delegate onAppTrackingTransparency:_tracking];
        }
    }
}

- (void)eventTransparencyConsent:(iOSTransparencyConsentParam *)_consent {
    @autoreleasepool {
        for (NSObject<iOSPluginTransparencyConsentDelegateInterface> * delegate in self.m_pluginTransparencyConsentDelegates) {
            [delegate onTransparencyConsent:_consent];
        }
    }
}

- (void)addDidBecomeActiveOperationWithCompletion:(iOSDidBecomeActiveOperationBlock)_block {
    @synchronized (self.m_didBecomeActiveOperations) {
        [self.m_didBecomeActiveOperations addObject:_block];
    }

    [self processNextOperation];
}

- (void)processNextOperation {
    [AppleDetail addMainQueueOperation:^{
        UIApplicationState appState = [[UIApplication sharedApplication] applicationState];

        if (appState != UIApplicationStateActive) {
            return;
        }

        iOSDidBecomeActiveOperationBlock operation = nil;

        @synchronized (self.m_didBecomeActiveOperations) {
            if (self.m_isProcessingDidBecomeActiveOperation == YES) {
                return;
            }

            if ([self.m_didBecomeActiveOperations count] == 0) {
                return;
            }

            operation = [self.m_didBecomeActiveOperations firstObject];
            [self.m_didBecomeActiveOperations removeObjectAtIndex:0];

            self.m_isProcessingDidBecomeActiveOperation = YES;
        }

        if (operation != nil) {
            [self processOperation:operation];
        }
    }];
}

- (void)processOperation:(iOSDidBecomeActiveOperationBlock)_block {
    [AppleDetail addMainQueueOperation:^{
        _block(^{
            @synchronized (self.m_didBecomeActiveOperations) {
                self.m_isProcessingDidBecomeActiveOperation = NO;
            }

            [self processNextOperation];
        });
    }];
}

- (void)forEachPluginWithSelector:(SEL)_selector block:(void (^)(id<iOSPluginInterface> _plugin))_block {
    @autoreleasepool {
        for (id<iOSPluginInterface> plugin in self.m_plugins) {
            if ([plugin respondsToSelector:_selector] == NO) {
                continue;
            }

            _block(plugin);
        }
    }
}

- (void)reportFatalLaunchFailure:(NSString *)_format, ... {
    va_list args;
    va_start( args, _format );
    NSString * message = [[NSString alloc] initWithFormat:_format arguments:args];
    va_end( args );

    IOS_LOGGER_FATAL( @"Mengine launch failed: %@"
        , message
    );

    [iOSDetail showFatalAlertWithMessage:message];
}

#pragma mark - UIApplicationDelegate

- (BOOL)application:(UIApplication *)_application didFinishLaunchingWithOptions:(nullable NSDictionary<UIApplicationLaunchOptionsKey, id> *)_launchOptions API_AVAILABLE(ios(3.0)) {
    [AppleLog withFormat:@"Mengine application '%@' didFinishLaunchingWithOptions"
        , [[NSBundle mainBundle] bundleIdentifier]
    ];

    [[iOSNetwork sharedInstance] startMonitoring];

    @autoreleasepool {
        if ([iOSApplication.sharedInstance didFinishLaunchingWithOptions:_launchOptions] == NO) {
            [self reportFatalLaunchFailure:@"Mengine engine failed to start. The application cannot continue."];

            return YES;
        }
    }

    @autoreleasepool {
        for (id plugin in self.m_plugins) {
            if ([plugin application:_application didFinishLaunchingWithOptions:_launchOptions] == NO) {
                NSString * pluginName = NSStringFromClass([plugin class]);

                [self reportFatalLaunchFailure:@"Plugin '%@' failed to start. The application cannot continue.", pluginName];

                return YES;
            }
        }
    }

    @autoreleasepool {
        for (id plugin in self.m_plugins) {
            if ([plugin respondsToSelector:@selector(application: didPostLaunchingWithOptions:)] == NO) {
                continue;
            }

            if ([plugin application:_application didPostLaunchingWithOptions:_launchOptions] == NO) {
                NSString * pluginName = NSStringFromClass([plugin class]);

                [self reportFatalLaunchFailure:@"Plugin '%@' failed to finish initialization. The application cannot continue.", pluginName];

                return YES;
            }
        }
    }

    [self onApplicationDidFinishLaunching];

    return YES;
}

- (void)onApplicationDidFinishLaunching {
    //Empty
}

- (void)onApplicationDidBecomeActive {
    //Empty
}

- (void)onApplicationWillEnterForeground {
    //Empty
}

- (void)onApplicationDidEnterBackground {
    //Empty
}

- (void)onApplicationWillResignActive {
    //Empty
}

- (void)onApplicationWillTerminate {
    //Empty
}

- (void)applicationDidBecomeActive:(UIApplication *)_application {
    [self handleApplicationDidBecomeActive:_application];
}

- (void)applicationWillEnterForeground:(UIApplication *)_application {
    [self handleApplicationWillEnterForeground:_application];
}

- (void)applicationDidEnterBackground:(UIApplication *)_application {
    [self handleApplicationDidEnterBackground:_application];
}

- (void)applicationWillResignActive:(UIApplication *)_application {
    [self handleApplicationWillResignActive:_application];
}

- (void)applicationWillTerminate:(UIApplication *)_application {
    [self handleApplicationWillTerminate:_application];

    [[iOSNetwork sharedInstance] stopMonitoring];
}

- (void)handleApplicationDidBecomeActive:(UIApplication *)_application {
    [AppleLog withFormat:@"Mengine application applicationDidBecomeActive"];

    if (self.m_isApplicationTerminating == NO) {
        [iOSApplication.sharedInstance startPlayTime];

        if (self.m_isIdleTimerDisabled == YES) {
            _application.idleTimerDisabled = YES;
        }

        [self processNextOperation];
    }

    @autoreleasepool {
        for (id plugin in self.m_plugins) {
            if ([plugin respondsToSelector:@selector(applicationDidBecomeActive:)] == NO) {
                continue;
            }

            [plugin applicationDidBecomeActive:_application];
        }
    }

    [self onApplicationDidBecomeActive];
}

- (void)handleApplicationWillEnterForeground:(UIApplication *)_application {
    if (self.m_isApplicationForeground == YES) {
        return;
    }

    self.m_isApplicationForeground = YES;

    [AppleLog withFormat:@"Mengine application applicationWillEnterForeground"];

    @autoreleasepool {
        for (id plugin in self.m_plugins) {
            if ([plugin respondsToSelector:@selector(applicationWillEnterForeground:)] == NO) {
                continue;
            }

            [plugin applicationWillEnterForeground:_application];
        }
    }

    [self onApplicationWillEnterForeground];
}

- (void)handleApplicationDidEnterBackground:(UIApplication *)_application {
    if (self.m_isApplicationForeground == NO) {
        return;
    }

    self.m_isApplicationForeground = NO;

    [AppleLog withFormat:@"Mengine application applicationDidEnterBackground"];

    @autoreleasepool {
        for (id plugin in self.m_plugins) {
            if ([plugin respondsToSelector:@selector(applicationDidEnterBackground:)] == NO) {
                continue;
            }

            [plugin applicationDidEnterBackground:_application];
        }
    }

    [self onApplicationDidEnterBackground];
}

- (void)handleApplicationWillResignActive:(UIApplication *)_application {
    [AppleLog withFormat:@"Mengine application applicationWillResignActive"];

    [iOSApplication.sharedInstance stopPlayTime];

    if (self.m_isIdleTimerDisabled == YES) {
        _application.idleTimerDisabled = NO;
    }

    @autoreleasepool {
        for (id plugin in self.m_plugins) {
            if ([plugin respondsToSelector:@selector(applicationWillResignActive:)] == NO) {
                continue;
            }

            [plugin applicationWillResignActive:_application];
        }
    }

    [self onApplicationWillResignActive];
}

- (void)handleApplicationWillTerminate:(UIApplication *)_application {
    if (self.m_isApplicationTerminating == YES) {
        return;
    }

    self.m_isApplicationTerminating = YES;
    self.m_isApplicationForeground = NO;

    [AppleLog withFormat:@"Mengine application applicationWillTerminate"];

    [iOSApplication.sharedInstance stopPlayTime];

    if (self.m_isIdleTimerDisabled == YES) {
        _application.idleTimerDisabled = NO;
    }

    @autoreleasepool {
        for (id plugin in self.m_plugins) {
            if ([plugin respondsToSelector:@selector(applicationWillTerminate:)] == NO) {
                continue;
            }

            [plugin applicationWillTerminate:_application];
        }
    }

    [self onApplicationWillTerminate];
}

- (BOOL)application:(UIApplication *)_application openURL:(NSURL *)_url options:(NSDictionary<UIApplicationOpenURLOptionsKey, id> *)_options API_AVAILABLE(ios(9.0)) {
    BOOL anySuccess = NO;

    @autoreleasepool {
        for (id plugin in self.m_plugins) {
            if ([plugin respondsToSelector:@selector(application: openURL: options:)] == NO) {
                continue;
            }

            BOOL result = [plugin application:_application openURL:_url options:_options];

            if (result == YES) {
                anySuccess = YES;
            }
        }
    }

    return anySuccess;
}

- (BOOL)application:(UIApplication *)_application continueUserActivity:(NSUserActivity *)_userActivity restorationHandler:(void (^)(NSArray<id<UIUserActivityRestoring>> * _Nullable _restorableObjects))_restorationHandler {
    BOOL anySuccess = NO;

    @autoreleasepool {
        for (id plugin in self.m_plugins) {
            if ([plugin respondsToSelector:@selector(application:continueUserActivity:restorationHandler:)] == NO) {
                continue;
            }

            BOOL result = [plugin application:_application continueUserActivity:_userActivity restorationHandler:_restorationHandler];

            if (result == YES) {
                anySuccess = YES;
            }
        }
    }

    return anySuccess;
}

- (UIWindow *)window {
    return self.m_window;
}

- (void)setWindow:(UIWindow *)_window {
    self.m_window = _window;
}

@end
