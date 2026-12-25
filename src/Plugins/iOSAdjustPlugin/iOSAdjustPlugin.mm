#import "iOSAdjustPlugin.h"

#import "Environment/Apple/AppleBundle.h"
#import "Environment/Apple/AppleDetail.h"
#import "Environment/iOS/iOSApplication.h"
#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSLog.h"

#import "Plugins/iOSAppTrackingPlugin/iOSAppTrackingInterface.h"

#include "Config/Char.h"

#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
#   include "Kernel/ScriptEmbeddingHelper.h"

#   include "iOSAdjustScriptEmbedding.h"
#endif

#import <AdjustSdk/ADJDeeplink.h>
#import <AdjustSdk/ADJEvent.h>
#import <AdjustSdk/ADJLogger.h>

#define PLUGIN_BUNDLE_NAME @"MengineiOSAdjustPlugin"

@implementation iOSAdjustPlugin {
    BOOL m_attributionAllowed;
    NSURL * m_pendingDeeplink;
}

+ (instancetype)sharedInstance {
    static iOSAdjustPlugin * sharedInstance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        sharedInstance = [iOSDetail getPluginDelegateOfClass:[iOSAdjustPlugin class]];
    });
    return sharedInstance;
}

#pragma mark - iOSPluginInterface

- (void)onRunBegin {
#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    Mengine::Helper::addScriptEmbedding<Mengine::iOSAdjustScriptEmbedding>( MENGINE_DOCUMENT_FUNCTION );
#endif
}

- (void)onStopEnd {
#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    Mengine::Helper::removeScriptEmbedding<Mengine::iOSAdjustScriptEmbedding>();
#endif
}

- (BOOL)application:(UIApplication *)application didFinishLaunchingWithOptions:(NSDictionary *)launchOptions {
    if ([AppleBundle hasPluginConfig:PLUGIN_BUNDLE_NAME] == NO) {
        return NO;
    }

    self.m_configured = YES;

    return YES;
}

- (void)updateConsent:(iOSTransparencyConsentParam *)consent {
    BOOL attributionAllowed = [consent getConsentAttribution];

    IOS_LOGGER_MESSAGE(@"[Adjust] consent attributionAllowed: %@"
        , attributionAllowed == YES ? @"YES" : @"NO"
    );

    if (attributionAllowed == NO) {
        m_attributionAllowed = NO;

        if ([consent isPending] == NO) {
            m_pendingDeeplink = nil;
        }

        if (self.m_started == YES) {
            [Adjust disable];
        }

        return;
    }

    // The SDK remembers that it was disabled between the launches.
    [Adjust enable];

    if (self.m_started == NO) {
        self.m_started = YES;

        [self startAdjust];
    }

    m_attributionAllowed = YES;

    if (m_pendingDeeplink != nil) {
        NSURL * url = m_pendingDeeplink;
        m_pendingDeeplink = nil;

        [self processDeeplink:url];
    }

    if (self.m_pushToken == nil) {
        return;
    }

    [Adjust setPushToken:self.m_pushToken];
}

- (void)onUserId:(iOSUserParam *)user {
    //Empty
}

- (void)onRemoveUserData {
    self.m_pushToken = nil;
    m_pendingDeeplink = nil;
}

- (void)startAdjust {
    NSString * appToken = [AppleBundle getPluginConfigString:PLUGIN_BUNDLE_NAME withKey:@"AppToken" withDefault:nil];
    double delayStart = [AppleBundle getPluginConfigDouble:PLUGIN_BUNDLE_NAME withKey:@"DelayStart" withDefault:0.0];

#ifdef MENGINE_DEBUG
    NSString *environment = ADJEnvironmentSandbox;
#else
    NSString *environment = ADJEnvironmentProduction;
#endif

    ADJConfig * adjustConfig = [[ADJConfig alloc] initWithAppToken:appToken environment:environment];

#ifdef MENGINE_DEBUG
    [adjustConfig setLogLevel:ADJLogLevelVerbose];
#endif

    if (delayStart > 0.0) {
        [adjustConfig enableFirstSessionDelay];
    }
    [adjustConfig setDelegate:self];

    [Adjust initSdk:adjustConfig];

    if (delayStart > 0.0) {
        constexpr double maxDelayStart = 10.0;

        if (delayStart > maxDelayStart) {
            delayStart = maxDelayStart;
        }

        int64_t delayNanoseconds = static_cast<int64_t>(delayStart * NSEC_PER_SEC);
        dispatch_time_t delay = dispatch_time( DISPATCH_TIME_NOW, delayNanoseconds );
        dispatch_queue_t queue = dispatch_get_main_queue();

        dispatch_after( delay, queue, ^{
            [Adjust endFirstSessionDelay];
        } );
    }
}

- (void)application:(UIApplication *)application didRegisterForRemoteNotificationsWithDeviceToken:(NSData *)deviceToken {
    self.m_pushToken = deviceToken;

    // The SDK writes the token to the device even before the start.
    if (m_attributionAllowed == NO) {
        return;
    }

    [Adjust setPushToken:deviceToken];
}

- (BOOL)application:(UIApplication *)application openURL:(NSURL *)url options:(NSDictionary<NSString *,id> *)options {
    BOOL handled = [self processDeeplink:url];

    return handled;
}

- (BOOL)processDeeplink:(NSURL *)url {
    if (self.m_configured == NO) {
        return NO;
    }

    iOSTransparencyConsentParam * consent = [iOSApplication.sharedInstance getTransparencyConsent];

    if ([consent isPending] == YES) {
        m_pendingDeeplink = url;

        return NO;
    }

    if ([consent getConsentAttribution] == NO) {
        return NO;
    }

    if (m_attributionAllowed == NO) {
        m_pendingDeeplink = url;

        return NO;
    }

    ADJDeeplink * deeplink = [[ADJDeeplink alloc] initWithDeeplink:url];

    [Adjust processDeeplink:deeplink];

    return YES;
}

- (BOOL)application:(UIApplication *)application continueUserActivity:(NSUserActivity *)userActivity restorationHandler:(void (^)(NSArray<id<UIUserActivityRestoring>> * _Nullable restorableObjects))restorationHandler {
    MENGINE_UNUSED( application );
    MENGINE_UNUSED( restorationHandler );

    if ([userActivity.activityType isEqualToString:NSUserActivityTypeBrowsingWeb] == NO) {
        return NO;
    }

    NSURL * incomingUrl = userActivity.webpageURL;

    if (incomingUrl == nil) {
        return NO;
    }

    BOOL handled = [self processDeeplink:incomingUrl];

    return handled;
}

#pragma mark - iOSPluginTransparencyConsentDelegateInterface

- (void)onTransparencyConsent:(iOSTransparencyConsentParam *)consent {
    if (self.m_configured == NO) {
        return;
    }

    if (self.m_started == NO) {
        if ([consent isPending] == YES) {
            IOS_LOGGER_MESSAGE(@"[Adjust] consent is pending, still waiting for the answer");

            return;
        }
    }

    [self updateConsent:consent];

    id<iOSAppTrackingInterface> appTracking = [iOSDetail getPluginDelegateOfProtocol:@protocol(iOSAppTrackingInterface)];

    if (appTracking != nil) {
        return;
    }

    if (m_attributionAllowed == NO) {
        IOS_LOGGER_MESSAGE(@"[Adjust] attribution consent is denied, skipping ATT authorization request");

        return;
    }

    [self requestAppTrackingAuthorization];
}

- (void)requestAppTrackingAuthorization {
    // The system shows the window only while the application is active.
    [iOSDetail addDidBecomeActiveOperationWithCompletion:^(void (^ _Nonnull completion)(void)) {
        if (m_attributionAllowed == NO) {
            completion();

            return;
        }

        [Adjust requestAppTrackingAuthorizationWithCompletionHandler:^(NSUInteger status) {
            switch (status) {
                case 0:
                    IOS_LOGGER_MESSAGE(@"[Adjust] ATTrackingManagerAuthorizationStatusNotDetermined");
                    break;
                case 1:
                    IOS_LOGGER_MESSAGE(@"[Adjust] ATTrackingManagerAuthorizationStatusRestricted");
                    break;
                case 2:
                    IOS_LOGGER_MESSAGE(@"[Adjust] ATTrackingManagerAuthorizationStatusDenied");
                    break;
                case 3:
                    IOS_LOGGER_MESSAGE(@"[Adjust] ATTrackingManagerAuthorizationStatusAuthorized");
                    break;
                default:
                    IOS_LOGGER_MESSAGE(@"[Adjust] ATTrackingManagerAuthorizationStatus unknown: %lu", (unsigned long)status);
                    break;
            }

            [AppleDetail addMainQueueOperation:^{
                completion();
            }];
        }];
    }];
}

#pragma mark - iOSAdjustApi

- (void)eventTraking:(NSString *)token {
    if (m_attributionAllowed == NO) {
        return;
    }

    if (token == nil) {
        IOS_LOGGER_MESSAGE(@"[Adjust] eventTraking token is null");
        return;
    }

    IOS_LOGGER_MESSAGE(@"[Adjust] eventTraking token: %s", token.UTF8String);

    ADJEvent * event = [[ADJEvent alloc] initWithEventToken:token];

    [Adjust trackEvent:event];
}

- (void)revenueTracking:(NSString *)token amount:(double)amount currency:(NSString *)currency {
    if (m_attributionAllowed == NO) {
        return;
    }

    if (token == nil) {
        IOS_LOGGER_MESSAGE(@"[Adjust] revenueTracking token is null");
        return;
    }

    NSString * adjustCurrency = currency != nil ? currency : @"EUR";

    IOS_LOGGER_MESSAGE(@"[Adjust] revenueTracking token: %s amount: %lf currency: %s"
        , token.UTF8String
        , amount
        , adjustCurrency.UTF8String
    );

    ADJEvent * event = [[ADJEvent alloc] initWithEventToken:token];

    [event setRevenue:amount currency:adjustCurrency];

    [Adjust trackEvent:event];
}

#pragma mark - AdjustDelegate

- (void)adjustAttributionChanged:(nullable ADJAttribution *)attribution {
    //ToDo
}

- (void)adjustEventTrackingSucceeded:(nullable ADJEventSuccess *)eventSuccessResponseData {
    //ToDo
}

- (void)adjustEventTrackingFailed:(nullable ADJEventFailure *)eventFailureResponseData {
    //ToDo
}

- (void)adjustSessionTrackingSucceeded:(nullable ADJSessionSuccess *)sessionSuccessResponseData {
    //ToDo
}

- (void)adjustSessionTrackingFailed:(nullable ADJSessionFailure *)sessionFailureResponseData {
    //ToDo
}

- (BOOL)adjustDeeplinkResponse:(nullable NSURL *)deeplink {
    return NO;
}

- (void)adjustConversionValueUpdated:(nullable NSNumber *)conversionValue {
    //ToDo
}

@end
