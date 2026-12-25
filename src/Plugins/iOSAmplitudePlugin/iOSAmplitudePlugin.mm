#import "iOSAmplitudePlugin.h"

#import "Environment/Apple/AppleBundle.h"
#import "Environment/Apple/AppleDetail.h"

#import "Environment/iOS/iOSApplication.h"
#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSAdRevenueParam.h"
#import "Environment/iOS/iOSLog.h"
#import "Environment/iOS/iOSUserParam.h"
#import "Environment/iOS/iOSAnalyticsEventCategory.h"

#import "Amplitude.h"

#define PLUGIN_BUNDLE_NAME "MengineiOSAmplitudePlugin"

@implementation iOSAmplitudePlugin {
    BOOL m_analyticsAllowed;
}

#pragma mark - UIApplicationDelegate

- (BOOL)application:(UIApplication *)_application didFinishLaunchingWithOptions:(NSDictionary *)_launchOptions {
    MENGINE_UNUSED( _application );
    MENGINE_UNUSED( _launchOptions );

    if ([AppleBundle hasPluginConfig:@PLUGIN_BUNDLE_NAME] == NO) {
        IOS_LOGGER_ERROR( @"[iOSAmplitude] plugin config '%s' not found", PLUGIN_BUNDLE_NAME );

        return NO;
    }

    NSString * apiKey = [AppleBundle getPluginConfigString:@PLUGIN_BUNDLE_NAME withKey:@"ApiKey" withDefault:nil];

    if (apiKey == nil || apiKey.length == 0) {
        IOS_LOGGER_ERROR( @"[iOSAmplitude] plugin config '%s.ApiKey' is not specified", PLUGIN_BUNDLE_NAME );

        return NO;
    }

    self.m_apiKey = apiKey;

    return YES;
}

#pragma mark - iOSPluginTransparencyConsentDelegateInterface

- (void)onTransparencyConsent:(iOSTransparencyConsentParam *)_consent {
    if (self.m_apiKey == nil) {
        return;
    }

    BOOL analyticsAllowed = [_consent getConsentAnalyticsWithTCF];

    IOS_LOGGER_MESSAGE( @"[iOSAmplitude] consent ANALYTICS_STORAGE: %@"
        , analyticsAllowed == YES ? @"YES" : @"NO"
    );

    if (analyticsAllowed == NO) {
        m_analyticsAllowed = NO;

        if (self.m_started == YES) {
            [[Amplitude instance] setOptOut:YES];
        }

        return;
    }

    if (self.m_started == YES) {
        [[Amplitude instance] setOptOut:NO];
    } else {
        [self startAmplitude];
    }

    m_analyticsAllowed = YES;
}

- (void)startAmplitude {
    self.m_started = YES;

    // The SDK remembers the refusal between the launches.
    [[Amplitude instance] setOptOut:NO];

    NSString * userId = [iOSApplication.sharedInstance getUserId];

    [[Amplitude instance] initializeApiKey:self.m_apiKey userId:userId];

    NSString * installId = [iOSApplication.sharedInstance getInstallId];

    [[Amplitude instance] setDeviceId:installId];

    NSInteger installTimestamp = [iOSApplication.sharedInstance getInstallTimestamp];
    NSString * installVersion = [iOSApplication.sharedInstance getInstallVersion];
    NSInteger installRND = [iOSApplication.sharedInstance getInstallRND];
    NSInteger sessionIndex = [iOSApplication.sharedInstance getSessionIndex];
    NSInteger sessionTimestamp = [iOSApplication.sharedInstance getSessionTimestamp];

    AMPIdentify * identify = [AMPIdentify identify];

    [identify set:@"is_publish" value:MENGINE_BUILD_PUBLISH_VALUE(@(YES), @(NO))];
    [identify set:@"is_debug" value:MENGINE_DEBUG_VALUE(@(YES), @(NO))];
    [identify set:@"install_id" value:installId];
    [identify set:@"install_timestamp" value:@(installTimestamp)];
    [identify set:@"install_version" value:installVersion];
    [identify set:@"install_rnd" value:@(installRND)];
    [identify set:@"session_index" value:@(sessionIndex)];
    [identify set:@"session_timestamp" value:@(sessionTimestamp)];

    NSInteger currentTimestamp = [AppleDetail getTimestamp];
    NSInteger lifeTime = currentTimestamp - installTimestamp;

    [identify set:@"life_time" value:@(lifeTime)];

    [[Amplitude instance] identify:identify];
}

#pragma mark - iOSPluginUserIdDelegateInterface

- (void)onUserId:(iOSUserParam *)_user {
    if (self.m_started == NO) {
        return;
    }

    [[Amplitude instance] setUserId:_user.USER_ID];
}

- (void)onRemoveUserData {
    if (self.m_started == NO) {
        return;
    }

    Amplitude * amplitude = [Amplitude instance];

    [amplitude setUserId:nil];
    [amplitude setDeviceId:[iOSApplication.sharedInstance getInstallId]];
}

#pragma mark - iOSPluginAdRevenueDelegateInterface

- (void)onAdRevenue:(iOSAdRevenueParam *)_revenue {
    if (m_analyticsAllowed == NO) {
        return;
    }

    AMPRevenue * ampRevenue = [AMPRevenue revenue];

    [ampRevenue setQuantity:1];
    [ampRevenue setPrice:_revenue.REVENUE_VALUE];

    if (_revenue.REVENUE_FORMAT != nil) {
        [ampRevenue setRevenueType:_revenue.REVENUE_FORMAT];
    }

    NSMutableDictionary<NSString *, id> * properties = [NSMutableDictionary dictionary];

    if (_revenue.REVENUE_PLATFORM != nil) {
        properties[@"ad_platform"] = _revenue.REVENUE_PLATFORM;
    }

    if (_revenue.REVENUE_SOURCE != nil) {
        properties[@"ad_source"] = _revenue.REVENUE_SOURCE;
    }

    if (_revenue.REVENUE_FORMAT != nil) {
        properties[@"ad_format"] = _revenue.REVENUE_FORMAT;
    }

    if (_revenue.REVENUE_UNIT != nil) {
        properties[@"ad_unit_id"] = _revenue.REVENUE_UNIT;
    }

    if (_revenue.REVENUE_PLACEMENT != nil) {
        properties[@"placement"] = _revenue.REVENUE_PLACEMENT;
    }

    if (_revenue.REVENUE_NETWORK_PLACEMENT != nil) {
        properties[@"network_placement"] = _revenue.REVENUE_NETWORK_PLACEMENT;
    }

    if (_revenue.REVENUE_COUNTRY_CODE != nil) {
        properties[@"country_code"] = _revenue.REVENUE_COUNTRY_CODE;
    }

    if (_revenue.REVENUE_CURRENCY != nil) {
        properties[@"currency"] = _revenue.REVENUE_CURRENCY;
    }

    if (properties.count != 0) {
        [ampRevenue setEventProperties:properties];
    }

    [[Amplitude instance] logRevenueV2:ampRevenue];
}

#pragma mark - iOSPluginAnalyticDelegateInterface

- (void)onAnalyticEvent:(NSString *)_event category:(iOSAnalyticsEventCategory)_category params:(NSDictionary *)_params {
    if (m_analyticsAllowed == NO) {
        return;
    }

    if (_category == iOSAnalyticsEventCategory_System) {
        return;
    }

    [[Amplitude instance] logEvent:_event withEventProperties:_params];
}

- (void)onAnalyticScreen:(NSString *)_screen type:(NSString *)_type {
    if (m_analyticsAllowed == NO) {
        return;
    }

    [[Amplitude instance] logEvent:@"screen_view" withEventProperties:@{
        @"screen_name": _screen,
        @"screen_type": _type
    }];
}

- (void)onAnalyticFlush {
    if (m_analyticsAllowed == NO) {
        return;
    }

    [[Amplitude instance] uploadEvents];
}

@end
