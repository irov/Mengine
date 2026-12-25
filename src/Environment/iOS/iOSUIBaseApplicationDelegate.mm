#import "iOSUIBaseApplicationDelegate.h"

#import "Environment/Apple/AppleBundle.h"
#import "Environment/Apple/AppleDetail.h"
#import "Environment/Apple/AppleLog.h"

#import "Environment/iOS/iOSApplication.h"
#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSLog.h"
#import "Environment/iOS/iOSNetwork.h"

typedef void (^iOSDidBecomeActiveOperationBlock)(void (^completion)(void));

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

- (id _Nullable)getPluginDelegateOfClass:(Class)delegateClass {
    for (id delegate in self.m_pluginDelegates) {
        if ([delegate isKindOfClass:delegateClass] == NO) {
            continue;
        }

        return delegate;
    }

    return nil;
}

- (id _Nullable)getPluginDelegateOfProtocol:(Protocol *)protocol {
    for (id delegate in self.m_pluginDelegates) {
        if ([delegate conformsToProtocol:protocol] == NO) {
            continue;
        }

        return delegate;
    }

    return nil;
}

- (void)eventLog:(AppleLogRecordParam *)record {
    @autoreleasepool {
        for (NSObject<iOSPluginLoggerDelegateInterface> * delegate in self.m_pluginLoggerDelegates) {
            [delegate onLogger:record];
        }
    }
}

- (void)eventConfig:(NSDictionary *)config ids:(NSDictionary *)ids {
    @autoreleasepool {
        for (NSObject<iOSPluginConfigDelegateInterface> * delegate in self.m_pluginConfigDelegates) {
            [delegate onConfig:config ids:ids];
        }
    }
}

- (void)eventAnalytic:(NSString * _Nonnull)event category:(iOSAnalyticsEventCategory)category params:(NSDictionary * _Nonnull)params {
    @autoreleasepool {
        for (NSObject<iOSPluginAnalyticDelegateInterface> * delegate in self.m_pluginAnalyticDelegates) {
            [delegate onAnalyticEvent:event category:category params:params];
        }
    }
}

- (void)eventAnalyticScreen:(NSString *)name type:(NSString *)type {
    @autoreleasepool {
        for (NSObject<iOSPluginAnalyticDelegateInterface> * delegate in self.m_pluginAnalyticDelegates) {
            [delegate onAnalyticScreen:name type:type];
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

- (void)eventAttribution:(NSString *)name value:(id)value {
    @autoreleasepool {
        for (NSObject<iOSPluginAttributionDelegateInterface> * delegate in self.m_pluginAttributionDelegates) {
            [delegate onAttribution:name value:value];
        }
    }
}

- (void)eventSetUserId:(iOSUserParam *)userId {
    @autoreleasepool {
        for (NSObject<iOSPluginUserIdDelegateInterface> * delegate in self.m_pluginUserIdDelegates) {
            [delegate onUserId:userId];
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

- (void)eventAdRevenue:(iOSAdRevenueParam *)revenue {
    @autoreleasepool {
        for (NSObject<iOSPluginAdRevenueDelegateInterface> * delegate in self.m_pluginAdRevenueDelegates) {
            [delegate onAdRevenue:revenue];
        }
    }
}

- (void)eventAppTrackingTransparency:(iOSAppTrackingTransparencyParam * _Nonnull)tracking {
    @autoreleasepool {
        for (NSObject<iOSPluginAppTrackingTransparencyDelegateInterface> * delegate in self.m_pluginAppTrackingTransparencyDelegates) {
            [delegate onAppTrackingTransparency:tracking];
        }
    }
}

- (void)eventTransparencyConsent:(iOSTransparencyConsentParam *)consent {
    @autoreleasepool {
        for (NSObject<iOSPluginTransparencyConsentDelegateInterface> * delegate in self.m_pluginTransparencyConsentDelegates) {
            [delegate onTransparencyConsent:consent];
        }
    }
}

- (void)addDidBecomeActiveOperationWithCompletion:(iOSDidBecomeActiveOperationBlock)block {
    @synchronized (self.m_didBecomeActiveOperations) {
        [self.m_didBecomeActiveOperations addObject:block];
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

- (void)processOperation:(iOSDidBecomeActiveOperationBlock)block {
    [AppleDetail addMainQueueOperation:^{
        block(^{
            @synchronized (self.m_didBecomeActiveOperations) {
                self.m_isProcessingDidBecomeActiveOperation = NO;
            }

            [self processNextOperation];
        });
    }];
}

- (void)forEachPluginWithSelector:(SEL)_selector block:(void (^)(id<iOSPluginInterface> plugin))_block {
    @autoreleasepool {
        for (id<iOSPluginInterface> plugin in self.m_plugins) {
            if ([plugin respondsToSelector:_selector] == NO) {
                continue;
            }

            _block(plugin);
        }
    }
}

- (void)reportFatalLaunchFailure:(NSString *)format, ... {
    va_list args;
    va_start( args, format );
    NSString * message = [[NSString alloc] initWithFormat:format arguments:args];
    va_end( args );

    IOS_LOGGER_FATAL( @"Mengine launch failed: %@"
        , message
    );

    [iOSDetail showFatalAlertWithMessage:message];
}

#pragma mark - UIApplicationDelegate

- (BOOL)application:(UIApplication *)application didFinishLaunchingWithOptions:(nullable NSDictionary<UIApplicationLaunchOptionsKey, id> *)launchOptions API_AVAILABLE(ios(3.0)) {
    [AppleLog withFormat:@"Mengine application '%@' didFinishLaunchingWithOptions"
        , [[NSBundle mainBundle] bundleIdentifier]
    ];

    [[iOSNetwork sharedInstance] startMonitoring];

    @autoreleasepool {
        if ([iOSApplication.sharedInstance didFinishLaunchingWithOptions:launchOptions] == NO) {
            [self reportFatalLaunchFailure:@"Mengine engine failed to start. The application cannot continue."];

            return YES;
        }
    }

    @autoreleasepool {
        for (id plugin in self.m_plugins) {
            if ([plugin application:application didFinishLaunchingWithOptions:launchOptions] == NO) {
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

            if ([plugin application:application didPostLaunchingWithOptions:launchOptions] == NO) {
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

- (void)applicationDidBecomeActive:(UIApplication *)application {
    [self handleApplicationDidBecomeActive:application];
}

- (void)applicationWillEnterForeground:(UIApplication *)application {
    [self handleApplicationWillEnterForeground:application];
}

- (void)applicationDidEnterBackground:(UIApplication *)application {
    [self handleApplicationDidEnterBackground:application];
}

- (void)applicationWillResignActive:(UIApplication *)application {
    [self handleApplicationWillResignActive:application];
}

- (void)applicationWillTerminate:(UIApplication *)application {
    [self handleApplicationWillTerminate:application];

    [[iOSNetwork sharedInstance] stopMonitoring];
}

- (void)handleApplicationDidBecomeActive:(UIApplication *)application {
    [AppleLog withFormat:@"Mengine application applicationDidBecomeActive"];

    if (self.m_isApplicationTerminating == NO) {
        [iOSApplication.sharedInstance startPlayTime];

        if (self.m_isIdleTimerDisabled == YES) {
            application.idleTimerDisabled = YES;
        }

        [self processNextOperation];
    }

    @autoreleasepool {
        for (id plugin in self.m_plugins) {
            if ([plugin respondsToSelector:@selector(applicationDidBecomeActive:)] == NO) {
                continue;
            }

            [plugin applicationDidBecomeActive:application];
        }
    }

    [self onApplicationDidBecomeActive];
}

- (void)handleApplicationWillEnterForeground:(UIApplication *)application {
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

            [plugin applicationWillEnterForeground:application];
        }
    }

    [self onApplicationWillEnterForeground];
}

- (void)handleApplicationDidEnterBackground:(UIApplication *)application {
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

            [plugin applicationDidEnterBackground:application];
        }
    }

    [self onApplicationDidEnterBackground];
}

- (void)handleApplicationWillResignActive:(UIApplication *)application {
    [AppleLog withFormat:@"Mengine application applicationWillResignActive"];

    [iOSApplication.sharedInstance stopPlayTime];

    if (self.m_isIdleTimerDisabled == YES) {
        application.idleTimerDisabled = NO;
    }

    @autoreleasepool {
        for (id plugin in self.m_plugins) {
            if ([plugin respondsToSelector:@selector(applicationWillResignActive:)] == NO) {
                continue;
            }

            [plugin applicationWillResignActive:application];
        }
    }

    [self onApplicationWillResignActive];
}

- (void)handleApplicationWillTerminate:(UIApplication *)application {
    if (self.m_isApplicationTerminating == YES) {
        return;
    }

    self.m_isApplicationTerminating = YES;
    self.m_isApplicationForeground = NO;

    [AppleLog withFormat:@"Mengine application applicationWillTerminate"];

    [iOSApplication.sharedInstance stopPlayTime];

    if (self.m_isIdleTimerDisabled == YES) {
        application.idleTimerDisabled = NO;
    }

    @autoreleasepool {
        for (id plugin in self.m_plugins) {
            if ([plugin respondsToSelector:@selector(applicationWillTerminate:)] == NO) {
                continue;
            }

            [plugin applicationWillTerminate:application];
        }
    }

    [self onApplicationWillTerminate];
}

- (BOOL)application:(UIApplication *)application openURL:(NSURL *)url options:(NSDictionary<UIApplicationOpenURLOptionsKey, id> *)options API_AVAILABLE(ios(9.0)) {
    BOOL anySuccess = NO;

    @autoreleasepool {
        for (id plugin in self.m_plugins) {
            if ([plugin respondsToSelector:@selector(application: openURL: options:)] == NO) {
                continue;
            }

            BOOL result = [plugin application:application openURL:url options:options];

            if (result == YES) {
                anySuccess = YES;
            }
        }
    }

    return anySuccess;
}

- (BOOL)application:(UIApplication *)application continueUserActivity:(NSUserActivity *)userActivity restorationHandler:(void (^)(NSArray<id<UIUserActivityRestoring>> * _Nullable restorableObjects))restorationHandler {
    BOOL anySuccess = NO;

    @autoreleasepool {
        for (id plugin in self.m_plugins) {
            if ([plugin respondsToSelector:@selector(application:continueUserActivity:restorationHandler:)] == NO) {
                continue;
            }

            BOOL result = [plugin application:application continueUserActivity:userActivity restorationHandler:restorationHandler];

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

- (void)setWindow:(UIWindow *)window {
    self.m_window = window;
}

@end
