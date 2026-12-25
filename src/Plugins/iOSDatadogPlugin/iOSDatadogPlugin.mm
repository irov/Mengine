#import "iOSDatadogPlugin.h"

#import "Environment/Apple/AppleBundle.h"

#import "Environment/iOS/iOSApplication.h"
#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSLog.h"

@import DatadogCore;
@import DatadogLogs;

#define PLUGIN_BUNDLE_NAME "MengineiOSDatadogPlugin"

@implementation iOSDatadogPlugin

+ (instancetype)sharedInstance {
    static iOSDatadogPlugin *sharedInstance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        sharedInstance = [iOSDetail getPluginDelegateOfClass:[iOSDatadogPlugin class]];
    });
    return sharedInstance;
}

- (instancetype)init {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_enableDebugMessage = MENGINE_RELEASE_VALUE(NO, YES);
    self.m_enableInfoMessage = NO;

    self.m_logger = nil;

    return self;
}

- (DDTrackingConsent *)getTrackingConsent:(iOSTransparencyConsentParam *)_consent {
    DDTrackingConsent * trackingConsent;

    if (_consent == nil) {
        trackingConsent = [DDTrackingConsent pending];
    } else if ([_consent isPending] == YES) {
        trackingConsent = [DDTrackingConsent pending];
    } else if ([_consent getConsentDiagnostics] == YES) {
        trackingConsent = [DDTrackingConsent granted];
    } else {
        trackingConsent = [DDTrackingConsent notGranted];
    }

    return trackingConsent;
}

#pragma mark - iOSPluginInterface

- (BOOL)application:(UIApplication *)_application didFinishLaunchingWithOptions:(NSDictionary *)_launchOptions {
    NSString * iOSDatadogPlugin_ClientToken = [AppleBundle getPluginConfigString:@PLUGIN_BUNDLE_NAME withKey:@"ClientToken" withDefault:nil];

    if (iOSDatadogPlugin_ClientToken == nil) {
        IOS_LOGGER_ERROR(@"plugin %@ ClientToken not found", @PLUGIN_BUNDLE_NAME);

        return NO;
    }

    NSString * bundleIdentifier = [AppleBundle getIdentifier];

    NSString * iOSDatadogPlugin_Service = [AppleBundle getPluginConfigString:@PLUGIN_BUNDLE_NAME withKey:@"Service" withDefault:bundleIdentifier];

    DDConfiguration * configuration = [[DDConfiguration alloc] initWithClientToken:iOSDatadogPlugin_ClientToken
#if defined(MENGINE_DEBUG)
                                                                               env:@"dev"
#else
                                                                               env:@"prod"
#endif
    ];

    configuration.service = iOSDatadogPlugin_Service;

    NSString * iOSDatadogPlugin_Site = [AppleBundle getPluginConfigString:@PLUGIN_BUNDLE_NAME withKey:@"Site" withDefault:@"us1"];

    if ([iOSDatadogPlugin_Site isEqual:@"us1"] == YES) {
        configuration.site = [DDSite us1];
    } else if ([iOSDatadogPlugin_Site isEqual:@"us3"] == YES) {
        configuration.site = [DDSite us3];
    } else if ([iOSDatadogPlugin_Site isEqual:@"eu1"] == YES) {
        configuration.site = [DDSite eu1];
    } else {
        IOS_LOGGER_ERROR(@"plugin %@ Site %@ not found", @PLUGIN_BUNDLE_NAME, iOSDatadogPlugin_Site);

        return NO;
    }

    iOSTransparencyConsentParam * consent = [iOSApplication.sharedInstance getTransparencyConsent];

    DDTrackingConsent * trackingConsent = [self getTrackingConsent:consent];

    [DDDatadog initializeWithConfiguration:configuration
                           trackingConsent:trackingConsent];

    NSString * userId = [iOSApplication.sharedInstance getUserId];
    [self updateUser:userId consent:consent];

    DDLogsConfiguration * logsConfiguration = [[DDLogsConfiguration alloc] initWithCustomEndpoint:nil];

    [DDLogs enableWith:logsConfiguration];

    DDLoggerConfiguration * loggerConfiguration = [[DDLoggerConfiguration alloc]
                                                   initWithService:iOSDatadogPlugin_Service
                                                   name:nil
                                                   networkInfoEnabled:NO
                                                   bundleWithRumEnabled:NO
                                                   bundleWithTraceEnabled:NO
                                                   remoteSampleRate:100
                                                   remoteLogThreshold:DDLogLevelDebug
                                                   printLogsToConsole:NO];

    DDLogger * logger = [DDLogger createWith:loggerConfiguration];

    [logger addAttributeForKey:@"mng_base" value:@{
        @"build.debug": MENGINE_DEBUG_VALUE(@(YES), @(NO)),
        @"version.code": [iOSDetail getBuildNumber],
        @"version.name": [iOSDetail getBuildVersion],
        @"install.timestamp": @([[iOSApplication sharedInstance] getInstallTimestamp]),
        @"install.version": [[iOSApplication sharedInstance] getInstallVersion],
        @"install.rnd": @([[iOSApplication sharedInstance] getInstallRND]),
        @"session.index": @([[iOSApplication sharedInstance] getSessionIndex]),
        @"session.timestamp": @([[iOSApplication sharedInstance] getSessionTimestamp]),
        @"session.rnd": @([[iOSApplication sharedInstance] getSessionRND]),
        @"device.model": [iOSDetail getDeviceModel],
    }];

    self.m_logger = logger;

    IOS_LOGGER_MESSAGE(@"[Datadog] initialized service=%@ site=%@", iOSDatadogPlugin_Service, iOSDatadogPlugin_Site);

    return YES;
}

#pragma mark - iOSPluginUserIdDelegateInterface

- (void)onUserId:(iOSUserParam *)_user {
    iOSTransparencyConsentParam * consent = [iOSApplication.sharedInstance getTransparencyConsent];
    [self updateUser:_user.USER_ID consent:consent];
}

- (void)updateUser:(NSString *)_userId consent:(iOSTransparencyConsentParam *)_consent {
    if ([_consent getConsentDiagnostics] == NO || _userId == nil) {
        [DDDatadog setUserInfoWithUserId:@"" name:nil email:nil extraInfo:@{}];

        return;
    }

    NSString * installId = [iOSApplication.sharedInstance getInstallId];
    [DDDatadog setUserInfoWithUserId:_userId name:nil email:nil extraInfo:@{@"install_id": installId}];
}

- (void)onRemoveUserData {
    [DDDatadog setUserInfoWithUserId:@"" name:nil email:nil extraInfo:@{}];

    [DDDatadog clearAllData];
}

#pragma mark - iOSPluginLoggerDelegateInterface

- (void)onLogger:(AppleLogRecordParam * _Nonnull)_record {
    if (self.m_logger == nil) {
        return;
    }

    if ((_record.LOG_FILTER & Mengine::LFILTER_PROTECTED) != 0) {
        return;
    }

    NSMutableDictionary * recordAttributes = [NSMutableDictionary dictionary];

    NSString * category = _record.LOG_CATEGORY;

    if (category != nil) {
        [recordAttributes setObject:category forKey:@"code.category"];
    }

    NSString * thread = _record.LOG_THREAD;

    if (thread != nil) {
        [recordAttributes setObject:thread forKey:@"code.thread"];
    }

#ifdef MENGINE_DEBUG
    NSString * file = _record.LOG_FILE;

    if (file != nil) {
        [recordAttributes setObject:file forKey:@"code.file"];
    }

    NSNumber * line = @(_record.LOG_LINE);

    [recordAttributes setObject:line forKey:@"code.line"];

    NSString * function = _record.LOG_FUNCTION;

    if (function != nil) {
        [recordAttributes setObject:function forKey:@"code.function"];
    }
#endif

    NSDictionary * attributes = @{ @"mng_record": recordAttributes };

    switch (_record.LOG_LEVEL) {
        case Mengine::LM_SILENT:
        case Mengine::LM_VERBOSE:
        case Mengine::LM_DEBUG: {
            //Empty
        }break;
        case Mengine::LM_INFO: {
            if (self.m_enableInfoMessage == NO) {
                return;
            }

            [self.m_logger info:_record.LOG_DATA attributes:attributes];
        }break;
        case Mengine::LM_MESSAGE:
        case Mengine::LM_MESSAGE_RELEASE: {
            if (self.m_enableDebugMessage == NO) {
                return;
            }

            [self.m_logger info:_record.LOG_DATA attributes:attributes];
        }break;
        case Mengine::LM_WARNING: {
            [self.m_logger warn:_record.LOG_DATA attributes:attributes];
        }break;
        case Mengine::LM_ERROR: {
            [self.m_logger error:_record.LOG_DATA attributes:attributes];
        }break;
        case Mengine::LM_FATAL: {
            [self.m_logger critical:_record.LOG_DATA attributes:attributes];
        }break;
    }
}

#pragma mark - iOSPluginConfigDelegateInterface

- (void)onConfig:(NSDictionary * _Nonnull)_config ids:(NSDictionary * _Nonnull)_ids {
    NSDictionary * datadog_debug_message = [_config objectForKey:@"datadog_debug_message"];

    if (datadog_debug_message != nil) {
        BOOL enable = [[datadog_debug_message objectForKey:@"enable"] boolValue];

        self.m_enableDebugMessage = enable;
    }

    NSDictionary * datadog_info_message = [_config objectForKey:@"datadog_info_message"];

    if (datadog_info_message != nil) {
        BOOL enable = [[datadog_info_message objectForKey:@"enable"] boolValue];

        self.m_enableInfoMessage = enable;
    }

    if (self.m_logger != nil) {
        [self.m_logger addAttributeForKey:@"mng_ids" value:_ids];
    }
}

#pragma mark - iOSPluginTransparencyConsentDelegateInterface

- (void)onTransparencyConsent:(iOSTransparencyConsentParam *)_consent {
    DDTrackingConsent * trackingConsent = [self getTrackingConsent:_consent];

    [DDDatadog setTrackingConsentWithConsent:trackingConsent];

    NSString * userId = [iOSApplication.sharedInstance getUserId];
    [self updateUser:userId consent:_consent];
}

@end
