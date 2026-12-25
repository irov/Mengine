#import "iOSSentryPlugin.h"

#import "AppleSentry.h"
#import "AppleSentryNotificationObserver.h"

#import "Environment/Apple/AppleBundle.h"
#import "Environment/iOS/iOSApplication.h"

#include "Kernel/FactorableUnique.h"

@import Sentry;

static constexpr NSTimeInterval SESSION_TIMEOUT = 30.0;

@implementation iOSSentryPlugin {
    Mengine::AppleSentryNotificationObserverPtr m_notificationObserver;
    BOOL m_sessionActive;
    NSTimer * m_sessionEndTimer;
}

- (instancetype _Nonnull)init {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    m_notificationObserver = nullptr;

    return self;
}

- (void)cancelSessionEnd_ {
    [m_sessionEndTimer invalidate];
    m_sessionEndTimer = nil;
}

- (void)endSession_ {
    if (m_sessionActive == NO) {
        return;
    }

    [self cancelSessionEnd_];
    m_sessionActive = NO;
    [SentrySDK endSession];
}

- (void)resumeSession_ {
    if (m_sessionEndTimer != nil) {
        if (m_sessionEndTimer.fireDate.timeIntervalSinceNow > 0.0) {
            [self cancelSessionEnd_];

            return;
        }

        [self endSession_];
    }

    if (m_sessionActive == YES) {
        return;
    }

    m_sessionActive = YES;
    [SentrySDK startSession];
}

#pragma mark - iOSPluginInterface

- (BOOL)application:(UIApplication *)_application didFinishLaunchingWithOptions:(NSDictionary *)_launchOptions {
    (void)_application;
    (void)_launchOptions;

    if ([AppleBundle getPluginConfigBoolean:@"MengineiOSSentryPlugin" withKey:@"Available" withDefault:YES] == NO) {
        return YES;
    }

    NSString * dsn = [AppleBundle getPluginConfigString:@"MengineiOSSentryPlugin" withKey:@"DSN" withDefault:nil];

    if (dsn == nil) {
        return YES;
    }

    [SentrySDK startWithConfigureOptions:^(SentryOptions * options) {
        [AppleSentry configureOptions:options dsn:dsn];
        options.sendDefaultPii = NO;
        options.enableAutoSessionTracking = NO;
    }];

    return YES;
}

- (void)applicationDidBecomeActive:(UIApplication *)application {
    (void)application;

    if ([SentrySDK isEnabled] == NO) {
        return;
    }

    iOSTransparencyConsentParam * consent = [iOSApplication.sharedInstance getTransparencyConsent];
    if ([consent getConsentDiagnostics] == NO) {
        [self endSession_];

        return;
    }

    [self resumeSession_];
}

- (void)applicationDidEnterBackground:(UIApplication *)application {
    (void)application;

    if (m_sessionActive == NO) {
        return;
    }

    if (m_sessionEndTimer != nil) {
        return;
    }

    __weak iOSSentryPlugin * weakSelf = self;
    m_sessionEndTimer = [NSTimer scheduledTimerWithTimeInterval:SESSION_TIMEOUT repeats:NO block:^(NSTimer * timer) {
        (void)timer;
        [weakSelf endSession_];
    }];
}

- (void)onBootstrapEnd {
    if ([SentrySDK isEnabled] == NO) {
        return;
    }

    m_notificationObserver = Mengine::Helper::makeFactorableUnique<Mengine::AppleSentryNotificationObserver>( MENGINE_DOCUMENT_FUNCTION );
    m_notificationObserver->initialize();
}

- (void)onFinalize {
    [self endSession_];

    if (m_notificationObserver != nullptr) {
        m_notificationObserver->finalize();
        m_notificationObserver = nullptr;
    } else if ([SentrySDK isEnabled] == YES) {
        [SentrySDK close];
    }
}

#pragma mark - iOSPluginTransparencyConsentDelegateInterface

- (void)onTransparencyConsent:(iOSTransparencyConsentParam *)consent {
    if ([SentrySDK isEnabled] == NO) {
        return;
    }

    if ([consent getConsentDiagnostics] == NO) {
        [self endSession_];

        return;
    }

    if (UIApplication.sharedApplication.applicationState == UIApplicationStateActive) {
        [self resumeSession_];
    }
}

#pragma mark - iOSPluginLoggerDelegateInterface

- (void)onLogger:(AppleLogRecordParam *)_record {
    [AppleSentry captureRecord:_record];
}

@end
