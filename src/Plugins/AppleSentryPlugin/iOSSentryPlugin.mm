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

- (void)cancelSessionEnd {
    [m_sessionEndTimer invalidate];
    m_sessionEndTimer = nil;
}

- (void)endSession {
    if (m_sessionActive == NO) {
        return;
    }

    [self cancelSessionEnd];
    m_sessionActive = NO;
    [SentrySDK endSession];
}

- (void)resumeSession {
    if (m_sessionEndTimer != nil) {
        if (m_sessionEndTimer.fireDate.timeIntervalSinceNow > 0.0) {
            [self cancelSessionEnd];

            return;
        }

        [self endSession];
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

    [SentrySDK startWithConfigureOptions:^(SentryOptions * _options) {
        [AppleSentry configureOptions:_options dsn:dsn];
        _options.sendDefaultPii = NO;
        _options.enableAutoSessionTracking = NO;
    }];

    return YES;
}

- (void)applicationDidBecomeActive:(UIApplication *)_application {
    (void)_application;

    if ([SentrySDK isEnabled] == NO) {
        return;
    }

    iOSTransparencyConsentParam * consent = [iOSApplication.sharedInstance getTransparencyConsent];
    if ([consent getConsentDiagnostics] == NO) {
        [self endSession];

        return;
    }

    [self resumeSession];
}

- (void)applicationDidEnterBackground:(UIApplication *)_application {
    (void)_application;

    if (m_sessionActive == NO) {
        return;
    }

    if (m_sessionEndTimer != nil) {
        return;
    }

    __weak iOSSentryPlugin * weakSelf = self;
    m_sessionEndTimer = [NSTimer scheduledTimerWithTimeInterval:SESSION_TIMEOUT repeats:NO block:^(NSTimer * _timer) {
        (void)_timer;
        [weakSelf endSession];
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
    [self endSession];

    if (m_notificationObserver != nullptr) {
        m_notificationObserver->finalize();
        m_notificationObserver = nullptr;
    } else if ([SentrySDK isEnabled] == YES) {
        [SentrySDK close];
    }
}

#pragma mark - iOSPluginTransparencyConsentDelegateInterface

- (void)onTransparencyConsent:(iOSTransparencyConsentParam *)_consent {
    if ([SentrySDK isEnabled] == NO) {
        return;
    }

    if ([_consent getConsentDiagnostics] == NO) {
        [self endSession];

        return;
    }

    if (UIApplication.sharedApplication.applicationState == UIApplicationStateActive) {
        [self resumeSession];
    }
}

#pragma mark - iOSPluginLoggerDelegateInterface

- (void)onLogger:(AppleLogRecordParam *)_record {
    [AppleSentry captureRecord:_record];
}

@end
