#import "iOSOpButtonPlugin.h"

#if defined(MENGINE_PLUGIN_IOS_USERNOTIFICATIONCENTER)
#   import "Plugins/iOSUserNotificationCenterPlugin/iOSUserNotificationCenterPlugin.h"
#endif

#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
#   include "iOSOpButtonScriptEmbedding.h"
#endif

#import "Environment/Apple/AppleBundle.h"
#import "Environment/Apple/AppleDetail.h"
#import "Environment/Apple/AppleSemaphoreService.h"

#import "Environment/iOS/iOSApplication.h"
#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSLog.h"

#include "Kernel/BuildMode.h"
#include "Kernel/ScriptEmbeddingHelper.h"

@import OpButtonSDK;

#define PLUGIN_BUNDLE_NAME "MengineiOSOpButtonPlugin"

static int64_t const MENGINE_OPBUTTON_METRIC_SAMPLE_INTERVAL_MILLISECONDS = 200;

@interface iOSOpButtonPlugin () <OpButtonObjCSessionDelegate, OpButtonObjCActionDelegate, OpButtonObjCLoggerDelegate>
@end

@implementation iOSOpButtonPlugin {
    NSMutableDictionary<NSString *, OpButtonCommandTab *> * m_commandTabs;
    OpButtonCommandTab * m_notificationsTab;
}

+ (instancetype)sharedInstance {
    static iOSOpButtonPlugin * sharedInstance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        sharedInstance = [iOSDetail getPluginDelegateOfClass:[iOSOpButtonPlugin class]];
    });
    return sharedInstance;
}

- (BOOL)addCommandButton:(NSString *)_tabName identifier:(NSString *)_identifier title:(NSString *)_title handler:(void (^)(void))_handler {
    if ([OpButtonBridge isInitialized] == NO) {
        return NO;
    }

    OpButtonCommandTab * tab = m_commandTabs[_tabName];

    if (tab == nil) {
        tab = [OpButtonBridge createCommandTab:_tabName title:_tabName];
        m_commandTabs[_tabName] = tab;
    }

    [tab addButton:_identifier title:_title onClick:_handler];

    return YES;
}

- (BOOL)setCommandTab:(NSString *)_tabName layout:(NSString *)_layout handler:(void (^)(NSString *, id))_handler {
    if ([OpButtonBridge isInitialized] == NO) {
        return NO;
    }

    OpButtonCommandTab * tab = m_commandTabs[_tabName];

    BOOL created = tab == nil;

    if (tab == nil) {
        tab = [OpButtonBridge createCommandTab:_tabName title:_tabName];
        m_commandTabs[_tabName] = tab;
    }

    NSError * error = nil;

    if ([tab setJson:_layout error:&error onAction:_handler] == NO) {
        if (created == YES) {
            [self removeCommandTab:_tabName];
        }

        return NO;
    }

    return YES;
}

- (void)removeCommandTab:(NSString *)_tabName {
    OpButtonCommandTab * tab = m_commandTabs[_tabName];
    [m_commandTabs removeObjectForKey:_tabName];
    [tab close];
}

#pragma mark - iOSPluginInterface

- (BOOL)application:(UIApplication *)_application didFinishLaunchingWithOptions:(NSDictionary *)_launchOptions {
    (void)_application;
    (void)_launchOptions;

    NSString * apiUrl = [AppleBundle getPluginConfigString:@PLUGIN_BUNDLE_NAME withKey:@"ApiUrl" withDefault:nil];
    NSString * apiToken = [AppleBundle getPluginConfigString:@PLUGIN_BUNDLE_NAME withKey:@"ApiToken" withDefault:nil];

    if (apiToken.length == 0) {
        IOS_LOGGER_WARNING(@"OpButton API token not configured, plugin disabled");
        return YES;
    }

    if (apiUrl.length == 0) {
        IOS_LOGGER_WARNING(@"OpButton API URL not configured, plugin disabled");
        return YES;
    }

    IOS_LOGGER_MESSAGE(@"Initializing OpButton SDK v%@", [OpButtonBridge sdkVersion]);

    iOSTransparencyConsentParam * consent = [iOSApplication.sharedInstance getTransparencyConsent];

    [self onTransparencyConsent:consent];

    NSString * installId = [[iOSApplication sharedInstance] getInstallId];
    NSInteger installTimestamp = [[iOSApplication sharedInstance] getInstallTimestamp];
    NSString * installVersion = [[iOSApplication sharedInstance] getInstallVersion];
    NSInteger installRND = [[iOSApplication sharedInstance] getInstallRND];
    NSInteger sessionIndex = [[iOSApplication sharedInstance] getSessionIndex];
    NSInteger sessionTimestamp = [[iOSApplication sharedInstance] getSessionTimestamp];

    OpButtonSessionAttributeBuilder * sessionAttrs = [[OpButtonSessionAttributeBuilder alloc] init];
    NSNumber * publishAttribute = @(MENGINE_BUILD_PUBLISH_VALUE(YES, NO));
    [sessionAttrs put:@"is_publish" value:publishAttribute];
    NSNumber * debugAttribute = @(MENGINE_DEBUG_VALUE(YES, NO));
    [sessionAttrs put:@"is_debug" value:debugAttribute];
    NSNumber * installTimestampAttribute = @(installTimestamp);
    [sessionAttrs put:@"install_timestamp" value:installTimestampAttribute];
    [sessionAttrs put:@"install_version" value:installVersion];
    NSNumber * sessionIndexAttribute = @(sessionIndex);
    [sessionAttrs put:@"session_index" value:sessionIndexAttribute];
    NSNumber * sessionTimestampAttribute = @(sessionTimestamp);
    [sessionAttrs put:@"session_timestamp" value:sessionTimestampAttribute];
    [self putPlayerProvider:sessionAttrs key:@"install_id" provider:^id _Nullable {
        return installId;
    }];
    NSNumber * installRNDAttribute = @(installRND);
    [self putPlayerProvider:sessionAttrs key:@"install_rnd" provider:^id _Nullable {
        return installRNDAttribute;
    }];
    [self putPlayerProvider:sessionAttrs key:@"user_id" provider:^id _Nullable {
        NSString * userId = [[iOSApplication sharedInstance] getUserId];

        return userId;
    }];

    OpButtonLogConfigBuilder * logConfig = [[OpButtonLogConfigBuilder alloc] init];
    [logConfig setEnabled:YES];
    [logConfig setLogLevel:OpButtonObjCLogLevelInfo];

    OpButtonMetricConfigBuilder * metricConfig = [[OpButtonMetricConfigBuilder alloc] init];
    [metricConfig setEnabled:YES];
    [metricConfig setSampleIntervalMs:MENGINE_OPBUTTON_METRIC_SAMPLE_INTERVAL_MILLISECONDS];

    OpButtonConfigBuilder * config = [[OpButtonConfigBuilder alloc] initWithApiUrl:apiUrl apiToken:apiToken];
    [config setLoggerListener:self];
    [config setSessionListener:self];
    [config setActionListener:self];
    [config setSessionAttributes:sessionAttrs];
    [config setLogConfig:logConfig];
    [config setMetricConfig:metricConfig];

    [OpButtonBridge initialize:config];
    m_commandTabs = [NSMutableDictionary dictionary];

    return YES;
}

// The attribute is empty until the player agrees, and becomes empty again after the refusal.
- (void)putPlayerProvider:(OpButtonSessionAttributeBuilder *)_sessionAttrs key:(NSString *)_key provider:(id _Nullable (^)(void))_provider {
    __weak iOSOpButtonPlugin * weakSelf = self;

    [_sessionAttrs putProvider:_key provider:^id _Nullable {
        iOSOpButtonPlugin * strongSelf = weakSelf;

        if (strongSelf == nil) {
            return nil;
        }

        if (strongSelf.m_playerAllowed == NO) {
            return nil;
        }

        id value = _provider();

        return value;
    }];
}

- (void)onRunBegin {
#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    Mengine::Helper::addScriptEmbedding<Mengine::iOSOpButtonScriptEmbedding>( MENGINE_DOCUMENT_FUNCTION );
#endif
}

- (void)onRunEnd {
    BOOL initialized = [OpButtonBridge isInitialized];

    if (initialized == NO) {
        [AppleSemaphoreService.sharedInstance activateSemaphore:@"OpButtonReady" withValue:@(NO)];

        return;
    }

#if defined(MENGINE_PLUGIN_IOS_USERNOTIFICATIONCENTER)
    NSTimeInterval interval = [AppleBundle getPluginConfigDouble:@PLUGIN_BUNDLE_NAME withKey:@"NotificationIntervalSeconds" withDefault:0.0];

    if (interval > 0.0) {
        m_notificationsTab = [OpButtonBridge createCommandTab:@"Notifications" title:@"Notifications"];
        NSString * title = [NSString stringWithFormat:@"Queue notifications every %g seconds", interval];
        [m_notificationsTab addButton:@"notification_queue" title:title onClick:^{
            [[iOSUserNotificationCenterPlugin sharedInstance] queueNotificationsWithInterval:interval];
        }];
    }
#endif

    [AppleSemaphoreService.sharedInstance activateSemaphore:@"OpButtonReady" withValue:@(YES)];
}

- (void)onStopEnd {
    [AppleSemaphoreService.sharedInstance deactivateSemaphore:@"OpButtonReady"];

    NSArray<NSString *> * tabs = [m_commandTabs allKeys];

    for (NSString * tab in tabs) {
        [self removeCommandTab:tab];
    }

    m_commandTabs = nil;

    [m_notificationsTab close];
    m_notificationsTab = nil;

#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    Mengine::Helper::removeScriptEmbedding<Mengine::iOSOpButtonScriptEmbedding>();
#endif
}

- (void)applicationWillTerminate:(UIApplication *)_application {
    (void)_application;
    [OpButtonBridge shutdown];
}

#pragma mark - iOSPluginLoggerDelegateInterface

- (void)onLogger:(AppleLogRecordParam *)_record {
    if ([_record.LOG_CATEGORY isEqualToString:@(MENGINE_CODE_LIBRARY)] == YES) {
        return;
    }

    OpButtonObjCLogLevel level;

    switch (_record.LOG_LEVEL) {
        case Mengine::LM_FATAL:
            level = OpButtonObjCLogLevelCritical;
            break;
        case Mengine::LM_ERROR:
            level = OpButtonObjCLogLevelError;
            break;
        case Mengine::LM_WARNING:
            level = OpButtonObjCLogLevelWarning;
            break;
        case Mengine::LM_MESSAGE_RELEASE:
        case Mengine::LM_MESSAGE:
        case Mengine::LM_INFO:
            level = OpButtonObjCLogLevelInfo;
            break;
        case Mengine::LM_DEBUG:
        case Mengine::LM_VERBOSE:
            level = OpButtonObjCLogLevelDebug;
            break;
        default:
            return;
    }

    [OpButtonBridge sendLogDetailed:level
                         message:_record.LOG_DATA
                        category:_record.LOG_CATEGORY
                          thread:_record.LOG_THREAD];
}

#pragma mark - iOSPluginAnalyticDelegateInterface

- (void)onAnalyticEvent:(NSString *)_event category:(iOSAnalyticsEventCategory)_category params:(NSDictionary *)_params {
    (void)_category;
    [OpButtonBridge sendEvent:_event metadata:_params];
}

- (void)onAnalyticScreen:(NSString *)_screen type:(NSString *)_type {
    [OpButtonBridge changeScreenWithType:_type name:_screen];
}

- (void)onAnalyticFlush {
    //Empty
}

#pragma mark - iOSPluginAdRevenueDelegateInterface

- (void)onAdRevenue:(iOSAdRevenueParam *)_revenue {
    NSDictionary * metadata = @{
        @"ad_platform": _revenue.REVENUE_PLATFORM,
        @"ad_source": _revenue.REVENUE_SOURCE,
        @"ad_format": _revenue.REVENUE_FORMAT,
        @"ad_unit_name": _revenue.REVENUE_UNIT,
        @"placement": _revenue.REVENUE_PLACEMENT ?: @"",
        @"currency": _revenue.REVENUE_CURRENCY,
        @"value": _revenue.REVENUE_VALUE
    };

    [OpButtonBridge sendRevenue:@"ad_impression" metadata:metadata];
}

#pragma mark - iOSPluginTransparencyConsentDelegateInterface

- (void)onTransparencyConsent:(iOSTransparencyConsentParam *)_consent {
    self.m_playerAllowed = [_consent getConsentAnalyticsWithTCF];
}

#pragma mark - OpButtonObjCSessionDelegate

- (void)onOpButtonSessionConnecting {
    IOS_LOGGER_MESSAGE(@"Connecting to OpButton...");
}

- (void)onOpButtonSessionWaitingApproval:(NSString *)_requestId {
    IOS_LOGGER_MESSAGE(@"Waiting for approval: %@", _requestId);
}

- (void)onOpButtonSessionStarted:(NSString *)_sessionToken {
    (void)_sessionToken;
    IOS_LOGGER_MESSAGE(@"OpButton session started");
}

- (void)onOpButtonSessionClosed {
    IOS_LOGGER_MESSAGE(@"OpButton session closed");
}

- (void)onOpButtonSessionRejected {
    IOS_LOGGER_WARNING(@"OpButton connection rejected");
}

- (void)onOpButtonSessionAuthFailed {
    IOS_LOGGER_ERROR(@"OpButton authentication failed: invalid API token");
}

- (void)onOpButtonSessionError:(NSString *)_message {
    IOS_LOGGER_ERROR(@"OpButton session error: %@", _message);
}

#pragma mark - OpButtonObjCActionDelegate

- (void)onOpButtonActionReceived:(NSString *)_actionId widgetId:(NSInteger)_widgetId actionType:(NSString *)_actionType {
    IOS_LOGGER_MESSAGE(@"OpButton action received: widget=%ld type=%@", (long)_widgetId, _actionType);
}

#pragma mark - OpButtonObjCLoggerDelegate

- (void)onOpButtonLoggerMessage:(OpButtonObjCLogLevel)_level tag:(NSString *)_tag message:(NSString *)_message {
    switch (_level) {
        case OpButtonObjCLogLevelDebug:
        case OpButtonObjCLogLevelInfo:
            IOS_LOGGER_MESSAGE(@"[%@] %@", _tag, _message);
            break;
        case OpButtonObjCLogLevelWarning:
            IOS_LOGGER_WARNING(@"[%@] %@", _tag, _message);
            break;
        case OpButtonObjCLogLevelError:
        case OpButtonObjCLogLevelCritical:
        case OpButtonObjCLogLevelException:
            IOS_LOGGER_ERROR(@"[%@] %@", _tag, _message);
            break;
    }
}

@end
