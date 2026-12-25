#import "iOSFirebaseAnalyticsPlugin.h"

#import "Environment/Apple/AppleDetail.h"
#import "Environment/iOS/iOSLog.h"

#import "Environment/iOS/iOSApplication.h"
#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSAdRevenueParam.h"
#import "Environment/iOS/iOSAnalyticsEventCategory.h"

#import <FirebaseAnalytics/FirebaseAnalytics.h>

#define PLUGIN_BUNDLE_NAME "MengineiOSFirebaseAnalyticsPlugin"

@implementation iOSFirebaseAnalyticsPlugin

+ (instancetype)sharedInstance {
    static iOSFirebaseAnalyticsPlugin *sharedInstance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        sharedInstance = [iOSDetail getPluginDelegateOfClass:[iOSFirebaseAnalyticsPlugin class]];
    });
    return sharedInstance;
}

- (void)sendEvent:(NSString *)eventName parameters:(NSDictionary<NSString *, id> *)parameters {
    if (self.m_analyticsEnabled == NO) {
        return;
    }

    [FIRAnalytics logEventWithName:eventName parameters:parameters];
}

#pragma mark - iOSPluginInterface

- (BOOL)application:(UIApplication *)application didFinishLaunchingWithOptions:(NSDictionary *)launchOptions {
    iOSTransparencyConsentParam * consent = [iOSApplication.sharedInstance getTransparencyConsent];
    [self onTransparencyConsent:consent];

    return YES;
}

#pragma mark - iOSPluginAttributionDelegateInterface

- (void)onAttribution:(NSString *)name value:(id)value {
    if (self.m_analyticsEnabled == NO) {
        return;
    }

    NSString * propertyName = [@"p_" stringByAppendingString:name];
    NSString * string = nil;
    if (value != nil && value != NSNull.null) {
        if ([value isKindOfClass:NSNumber.class] == YES && CFGetTypeID((__bridge CFTypeRef)value) == CFBooleanGetTypeID()) {
            string = [value boolValue] ? @"true" : @"false";
        } else {
            string = [value description];
        }
    }

    [FIRAnalytics setUserPropertyString:string forName:propertyName];
}

- (void)setupUserProperties {
    NSString * userId = [iOSApplication.sharedInstance getUserId];

    [FIRAnalytics setUserID:userId];

    NSString * installId = [iOSApplication.sharedInstance getInstallId];
    NSInteger installTimestamp = [iOSApplication.sharedInstance getInstallTimestamp];
    NSString * intstallVersion = [iOSApplication.sharedInstance getInstallVersion];
    NSInteger installRND = [iOSApplication.sharedInstance getInstallRND];
    NSInteger sessionIndex = [iOSApplication.sharedInstance getSessionIndex];

    [FIRAnalytics setUserPropertyString:MENGINE_BUILD_PUBLISH_VALUE(@"true", @"false") forName:@"is_publish"];
    [FIRAnalytics setUserPropertyString:MENGINE_DEBUG_VALUE(@"true", @"false") forName:@"is_debug"];
    [FIRAnalytics setUserPropertyString:installId forName:@"install_id"];
    [FIRAnalytics setUserPropertyString:[NSString stringWithFormat:@"%ld", (long)installTimestamp] forName:@"install_timestamp"];
    [FIRAnalytics setUserPropertyString:intstallVersion forName:@"install_version"];
    [FIRAnalytics setUserPropertyString:[NSString stringWithFormat:@"%ld", (long)installRND] forName:@"install_rnd"];
    [FIRAnalytics setUserPropertyString:[NSString stringWithFormat:@"%ld", (long)sessionIndex] forName:@"session_index"];

    [FIRAnalytics setUserPropertyString:nil forName:@"session_timestamp"];

    NSInteger currentTimestamp = [AppleDetail getTimestamp];
    NSInteger lifeTime = currentTimestamp - installTimestamp;

    [FIRAnalytics setUserPropertyString:[NSString stringWithFormat:@"%ld", (long)lifeTime] forName:@"life_time"];

}

- (void)onUserId:(iOSUserParam *)user {
    if (self.m_analyticsEnabled == NO) {
        return;
    }

    [FIRAnalytics setUserID:user.USER_ID];
}

- (void)onRemoveUserData {
    [FIRAnalytics resetAnalyticsData];
    [FIRAnalytics setUserID:nil];
}

#pragma mark - iOSPluginAdRevenueDelegateInterface

- (void)onAdRevenue:(iOSAdRevenueParam *)revenue {
    if (self.m_analyticsEnabled == NO) {
        return;
    }

    [FIRAnalytics logEventWithName:kFIREventAdImpression
                        parameters:@{
                            kFIRParameterAdPlatform:revenue.REVENUE_PLATFORM,
                            kFIRParameterAdSource:revenue.REVENUE_SOURCE,
                            kFIRParameterAdFormat:revenue.REVENUE_FORMAT,
                            kFIRParameterAdUnitName:revenue.REVENUE_UNIT,
                            kFIRParameterCurrency:revenue.REVENUE_CURRENCY,
                            kFIRParameterValue:revenue.REVENUE_VALUE}];
}

#pragma mark iOSPluginTransparencyConsentDelegateInterface

- (void)onTransparencyConsent:(iOSTransparencyConsentParam *)consent {
    @synchronized (self) {
        [self applyConsent:consent];
    }
}

- (FIRConsentStatus _Nullable)consentStatus:(iOSConsentDecision)decision {
    if (decision == iOSConsentDecisionGranted) {
        return FIRConsentStatusGranted;
    }

    if (decision == iOSConsentDecisionDenied) {
        return FIRConsentStatusDenied;
    }

    return nil;
}

- (void)applyConsent:(iOSTransparencyConsentParam *)consent {
    self.m_analyticsEnabled = NO;

    iOSConsentDecision analyticsStorage = [consent getConsentDecision:iOSConsentPurposeAnalyticsStorage];

    if (analyticsStorage != iOSConsentDecisionGranted) {
        [FIRAnalytics setAnalyticsCollectionEnabled:NO];
    }

    iOSConsentDecision adStorage = [consent getConsentDecision:iOSConsentPurposeAdStorage];
    iOSConsentDecision adUserData = [consent getConsentDecision:iOSConsentPurposeAdUserData];
    iOSConsentDecision adPersonalization = [consent getConsentDecision:iOSConsentPurposeAdPersonalization];

    // Firebase persists each supplied choice independently of the collection switch.
    NSMutableDictionary<FIRConsentType, FIRConsentStatus> * values = [NSMutableDictionary dictionary];
    values[FIRConsentTypeAnalyticsStorage] = [self consentStatus:analyticsStorage];
    values[FIRConsentTypeAdStorage] = [self consentStatus:adStorage];
    values[FIRConsentTypeAdUserData] = [self consentStatus:adUserData];
    values[FIRConsentTypeAdPersonalization] = [self consentStatus:adPersonalization];

    if (values.count != 0) {
        [FIRAnalytics setConsent:values];
    }

    IOS_LOGGER_MESSAGE( @"[FirebaseAnalytics] consent %@"
        , values
    );

    if (analyticsStorage != iOSConsentDecisionGranted) {
        return;
    }

    [FIRAnalytics setAnalyticsCollectionEnabled:YES];
    [self setupUserProperties];
    self.m_analyticsEnabled = YES;
}

#pragma mark - iOSPluginAnalyticDelegateInterface

- (void)onAnalyticEvent:(NSString *)event category:(iOSAnalyticsEventCategory)category params:(NSDictionary *)params {
    if (self.m_analyticsEnabled == NO) {
        return;
    }

    if (category == iOSAnalyticsEventCategory_System) {
        return;
    }

    [FIRAnalytics logEventWithName:event parameters:params];
}

- (void)onAnalyticScreen:(NSString *)screen type:(NSString *)type {
    if (self.m_analyticsEnabled == NO) {
        return;
    }

    [FIRAnalytics logEventWithName:kFIREventScreenView
                        parameters:@{
                            kFIRParameterScreenClass: type,
                            kFIRParameterScreenName: screen
                        }];
}

- (void)onAnalyticFlush {
    // Firebase Analytics automatically flushes events, no manual flush needed
}

@end
