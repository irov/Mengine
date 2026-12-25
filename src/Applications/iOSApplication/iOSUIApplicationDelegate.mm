#import "iOSUIApplicationDelegate.h"
#import "iOSSceneDelegate.h"

#include "Interface/PlatformServiceInterface.h"
#include "Interface/PluginServiceInterface.h"
#include "Interface/RenderPlatformInterface.h"

#import "iOSViewController.h"

#import "Environment/Apple/AppleApplicationConfig.h"
#import "Environment/Apple/AppleDetail.h"
#import "Environment/Apple/AppleLog.h"
#import "Environment/Apple/AppleString.h"
#import "Environment/iOS/iOSDetail.h"
#include "Environment/iOS/iOSPlatformServiceExtensionInterface.h"

#include "iOSApplication.h"

#include "Kernel/NotificationHelper.h"

#import "Environment/Apple/AppleGameControllerInput.h"

@interface iOSUIApplicationDelegate ()

@property (nonatomic, strong) CADisplayLink * m_displayLink;
@property (nonatomic, assign) CFTimeInterval m_prevTimestamp;
@property (nonatomic, assign) BOOL m_hasRenderedFirstFrame;
@property (nonatomic, assign) BOOL m_hasDismissedLaunchScreen;
@property (nonatomic, assign) void * m_application;
@property (nonatomic, strong) AppleGameControllerInput * m_gameControllerInput;

- (void)startEngineLoop;
- (void)stopEngineLoop;
- (void)engineFrame:(CADisplayLink *)displayLink;
- (BOOL)dismissLaunchScreen;
- (void)finishApplication;

@end

@implementation iOSUIApplicationDelegate

- (instancetype)init {
    NSArray<NSString *> * delegateClassNames = [AppleApplicationConfig getDelegateClassNames];

    self = [super initWithPluginDelegates:delegateClassNames];

    if (self == nil) {
        return nil;
    }

    self.m_application = nullptr;
    self.m_displayLink = nil;
    self.m_prevTimestamp = 0.0;
    self.m_hasRenderedFirstFrame = NO;
    self.m_hasDismissedLaunchScreen = NO;

    return self;
}

#pragma mark - iOSUIBaseApplicationDelegate

- (void)onApplicationDidFinishLaunching {
    [self performSelector:@selector(postFinishLaunch) withObject:nil afterDelay:0.0];
}

- (Mengine::iOSPlatformServiceExtensionInterface *)getPlatformExtension {
    if (SERVICE_PROVIDER_EXIST() == false) {
        return nullptr;
    }

    if (SERVICE_IS_INITIALIZE( Mengine::PlatformServiceInterface ) == false) {
        return nullptr;
    }

    Mengine::iOSPlatformServiceExtensionInterface * extension = PLATFORM_SERVICE()
        ->getDynamicUnknown();

    return extension;
}

- (void)onApplicationDidBecomeActive {
    Mengine::iOSPlatformServiceExtensionInterface * extension = [self getPlatformExtension];

    if (extension == nullptr) {
        return;
    }

    extension->handleApplicationDidBecomeActive();
}

- (void)onApplicationWillEnterForeground {
    Mengine::iOSPlatformServiceExtensionInterface * extension = [self getPlatformExtension];

    if (extension == nullptr) {
        return;
    }

    extension->handleApplicationWillEnterForeground();
}

- (void)onApplicationDidEnterBackground {
    Mengine::iOSPlatformServiceExtensionInterface * extension = [self getPlatformExtension];

    if (extension == nullptr) {
        return;
    }

    extension->handleApplicationDidEnterBackground();
}

- (void)onApplicationWillResignActive {
    Mengine::iOSPlatformServiceExtensionInterface * extension = [self getPlatformExtension];

    if (extension == nullptr) {
        return;
    }

    extension->handleApplicationWillResignActive();
}

- (void)onApplicationWillTerminate {
    Mengine::iOSPlatformServiceExtensionInterface * extension = [self getPlatformExtension];

    if (extension == nullptr) {
        return;
    }

    extension->handleApplicationWillTerminate();
}

#pragma mark - UISceneSession lifecycle

- (UISceneConfiguration *)application:(UIApplication *)application configurationForConnectingSceneSession:(UISceneSession *)connectingSceneSession options:(UISceneConnectionOptions *)options API_AVAILABLE(ios(13.0)) {
    UISceneConfiguration * configuration = [[UISceneConfiguration alloc] initWithName:nil sessionRole:connectingSceneSession.role];
    configuration.delegateClass = [iOSSceneDelegate class];

    return configuration;
}

- (void)application:(UIApplication *)application didDiscardSceneSessions:(NSSet<UISceneSession *> *)sceneSessions API_AVAILABLE(ios(13.0)) {
    // Called when the user discards a scene session
}

- (void)application:(UIApplication *)application didRegisterForRemoteNotificationsWithDeviceToken:(NSData *)deviceToken API_AVAILABLE(ios(3.0)) {
    [AppleLog withFormat:@"Mengine application didRegisterForRemoteNotificationsWithDeviceToken"];

    NSArray<iOSPluginInterface> * plugins = [self getPlugins];

    @autoreleasepool {
        for (id plugin in plugins) {
            if ([plugin respondsToSelector:@selector(application: didRegisterForRemoteNotificationsWithDeviceToken:)] == NO) {
                continue;
            }

            [plugin application:application didRegisterForRemoteNotificationsWithDeviceToken:deviceToken];
        }
    }
}

- (void)dispatchRemoteNotification_:(NSDictionary *)userInfo toPlugin:(id<iOSPluginInterface>)plugin {
    if ([plugin respondsToSelector:@selector(handleRemoteNotification:opened:)] == NO) {
        return;
    }

    [plugin handleRemoteNotification:userInfo opened:NO];
}

- (void)application:(UIApplication *)application didReceiveRemoteNotification:(NSDictionary *)userInfo fetchCompletionHandler:(void (^)(UIBackgroundFetchResult result))completionHandler API_AVAILABLE(ios(7.0)) {
    [AppleLog withFormat:@"Mengine application didReceiveRemoteNotification"];

    BOOL handled = NO;

    NSArray<iOSPluginInterface> * plugins = [self getPlugins];

    @autoreleasepool {
        for (id plugin in plugins) {
            [self dispatchRemoteNotification_:userInfo toPlugin:plugin];

            if ([plugin respondsToSelector:@selector(application: didReceiveRemoteNotification: fetchCompletionHandler:)] == NO) {
                continue;
            }

            [plugin application:application didReceiveRemoteNotification:userInfo fetchCompletionHandler:completionHandler];

            handled = YES;
        }
    }

    if (handled == NO) {
        completionHandler( UIBackgroundFetchResultNoData );
    }
}

- (void)startEngineLoop {
    if (self.m_displayLink != nil) {
        return;
    }

    self.m_prevTimestamp = 0.0;

    CADisplayLink * displayLink = [CADisplayLink displayLinkWithTarget:self selector:@selector(engineFrame:)];
    [displayLink addToRunLoop:[NSRunLoop mainRunLoop] forMode:NSRunLoopCommonModes];

    self.m_displayLink = displayLink;
}

- (void)stopEngineLoop {
    if (self.m_displayLink == nil) {
        return;
    }

    [self.m_displayLink invalidate];
    self.m_displayLink = nil;
    self.m_prevTimestamp = 0.0;
}

- (BOOL)dismissLaunchScreen {
    UIViewController * rootViewController = [iOSDetail getRootViewController];

    if ([rootViewController isKindOfClass:[iOSViewController class]] == NO) {
        rootViewController = self.window.rootViewController;
    }

    if ([rootViewController isKindOfClass:[iOSViewController class]] == NO) {
        return NO;
    }

    return [(iOSViewController *)rootViewController dismissLaunchScreen];
}

- (void)engineFrame:(CADisplayLink *)displayLink {
    if (self.m_application == nullptr) {
        [self stopEngineLoop];

        return;
    }

    if (self.m_hasRenderedFirstFrame == YES && self.m_hasDismissedLaunchScreen == NO) {
        self.m_hasDismissedLaunchScreen = [self dismissLaunchScreen];
    }

    NOTIFICATION_NOTIFY( Mengine::NOTIFICATOR_PLATFORM_UPDATE );

    if (PLATFORM_SERVICE()
        ->updatePlatform() == false) {
        [self finishApplication];

        return;
    }

    CFTimeInterval frameTime = (self.m_prevTimestamp > 0.0)
        ? ((displayLink.timestamp - self.m_prevTimestamp) * 1000.0)
        : (displayLink.duration * 1000.0);

    self.m_prevTimestamp = displayLink.timestamp;

    float frameTimeF = (float)frameTime;

    PLATFORM_SERVICE()
        ->tickPlatform( frameTimeF );

    Mengine::RenderPlatformInterface * renderPlatform = PLATFORM_SERVICE()
        ->getRenderPlatform();

    bool rendered = renderPlatform->renderPlatform();

    if (rendered == true && self.m_hasRenderedFirstFrame == NO) {
        self.m_hasRenderedFirstFrame = YES;
    }
}

- (void)finishApplication {
    if (self.m_application == nullptr) {
        return;
    }

    [self handleApplicationWillTerminate:[UIApplication sharedApplication]];

    [self stopEngineLoop];

    [self.m_gameControllerInput stop];
    self.m_gameControllerInput = nil;

    [AppleDetail cancelAllQueueOperations];

    Mengine::iOSApplication * application = static_cast<Mengine::iOSApplication *>(self.m_application);

    [self forEachPluginWithSelector:@selector(onLoopEnd) block:^(id<iOSPluginInterface> plugin) {
        [plugin onLoopEnd];
    }];

    [self forEachPluginWithSelector:@selector(onStopBegin) block:^(id<iOSPluginInterface> plugin) {
        [plugin onStopBegin];
    }];

    application->stop();

    [self forEachPluginWithSelector:@selector(onStopEnd) block:^(id<iOSPluginInterface> plugin) {
        [plugin onStopEnd];
    }];

    [self forEachPluginWithSelector:@selector(onFinalize) block:^(id<iOSPluginInterface> plugin) {
        [plugin onFinalize];
    }];

    application->finalize();
    delete application;
    self.m_application = nullptr;

    [AppleLog withFormat:@"Mengine application finish"];

    ::exit( EXIT_SUCCESS );
}


- (void)postFinishLaunch {
    Mengine::iOSApplication * application = new Mengine::iOSApplication();
    self.m_application = application;

    NSArray<NSString *> * arguments = [[NSProcessInfo processInfo] arguments];

    [self forEachPluginWithSelector:@selector(onBootstrapBegin:) block:^(id<iOSPluginInterface> plugin) {
        [plugin onBootstrapBegin:arguments];
    }];

    if (application->bootstrap( arguments ) == false) {
        [AppleLog withFormat:@"🔴 [ERROR] Mengine application bootstrap [Failed]"];

        application->finalize();
        delete application;
        self.m_application = nullptr;

        [iOSDetail showOkAlertWithTitle:@"Failed..."
                                message:@"Mengine bootstraped application"
                                     ok:^{
            [AppleDetail cancelAllQueueOperations];

            ::exit( EXIT_FAILURE );
        }];

        return;
    }

    if (SERVICE_IS_INITIALIZE( Mengine::PluginServiceInterface ) == true) {
        NSArray<NSString *> * delegateClassNames = [AppleApplicationConfig getDelegateClassNames];

        for (NSString * pluginNameString in delegateClassNames) {
            Mengine::ConstString pluginName = [AppleString NSStringToConstString:pluginNameString];

            PLUGIN_SERVICE()
                ->setAvailablePlugin( pluginName, true );
        }
    }

    [self forEachPluginWithSelector:@selector(onBootstrapEnd) block:^(id<iOSPluginInterface> plugin) {
        [plugin onBootstrapEnd];
    }];

    [self forEachPluginWithSelector:@selector(onRunBegin) block:^(id<iOSPluginInterface> plugin) {
        [plugin onRunBegin];
    }];

    if (application->run() == false) {
        [AppleLog withFormat:@"🔴 [ERROR] Mengine application run [Failed]"];

        [self forEachPluginWithSelector:@selector(onFinalize) block:^(id<iOSPluginInterface> plugin) {
            [plugin onFinalize];
        }];

        application->finalize();
        delete application;
        self.m_application = nullptr;

        [iOSDetail showOkAlertWithTitle:@"Failed..."
                                message:@"Mengine run application"
                                     ok:^{
            [AppleDetail cancelAllQueueOperations];

            ::exit( EXIT_FAILURE );
        }];

        return;
    }

    self.m_gameControllerInput = [[AppleGameControllerInput alloc] init];
    [self.m_gameControllerInput start];

    [self forEachPluginWithSelector:@selector(onRunEnd) block:^(id<iOSPluginInterface> plugin) {
        [plugin onRunEnd];
    }];

    [self forEachPluginWithSelector:@selector(onLoopBegin) block:^(id<iOSPluginInterface> plugin) {
        [plugin onLoopBegin];
    }];

    [self startEngineLoop];
}

@end
