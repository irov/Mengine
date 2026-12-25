#import "iOSFirebaseRemoteConfigPlugin.h"

#import "Environment/Apple/AppleDetail.h"

#import "Environment/iOS/iOSNetwork.h"
#import "Environment/iOS/iOSApplication.h"
#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSLog.h"

#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
#   include "iOSFirebaseRemoteConfigScriptEmbedding.h"
#endif

#include "Kernel/Logger.h"
#include "Kernel/ScriptEmbeddingHelper.h"

#import <FirebaseRemoteConfig/FirebaseRemoteConfig.h>

@implementation iOSFirebaseRemoteConfigPlugin

- (instancetype)init {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_configs = nil;
    self.m_ids = nil;

    return self;
}

+ (instancetype)sharedInstance {
    static iOSFirebaseRemoteConfigPlugin *sharedInstance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        sharedInstance = [iOSDetail getPluginDelegateOfClass:[iOSFirebaseRemoteConfigPlugin class]];
    });
    return sharedInstance;
}

#pragma mark - iOSPluginInterface

- (void)onRunBegin {
#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    Mengine::Helper::addScriptEmbedding<Mengine::iOSFirebaseRemoteConfigScriptEmbedding>( MENGINE_DOCUMENT_FUNCTION );
#endif
}

- (void)onStopEnd {
#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    Mengine::Helper::removeScriptEmbedding<Mengine::iOSFirebaseRemoteConfigScriptEmbedding>();
#endif
}

- (BOOL)application:(UIApplication *)_application didFinishLaunchingWithOptions:(NSDictionary *)_launchOptions {
    self.m_configs = [NSMutableDictionary dictionary];

    FIRRemoteConfigSettings *remoteConfigSettings = [[FIRRemoteConfigSettings alloc] init];
#if defined(MENGINE_DEBUG)
    remoteConfigSettings.minimumFetchInterval = 0;
#endif

    FIRRemoteConfig * remoteConfig = [FIRRemoteConfig remoteConfig];

    [remoteConfig setConfigSettings:remoteConfigSettings];

    [remoteConfig setDefaultsFromPlistFileName:@MENGINE_FIREBASE_REMOTECONFIG_PLIST_NAME];

    return YES;
}

- (BOOL)application:(UIApplication *)_application didPostLaunchingWithOptions:(NSDictionary *)_launchOptions {
    FIRRemoteConfig * remoteConfig = [FIRRemoteConfig remoteConfig];

    [self updateRemoteConfigValues:remoteConfig];
    [self fetchRemoteConfigValues:remoteConfig];

    return YES;
}

#pragma mark - iOSPluginTransparencyConsentDelegateInterface

- (void)onTransparencyConsent:(iOSTransparencyConsentParam *)_consent {
    NSObject * userId = [self getUserIdSignal:_consent];
    NSDictionary<NSString *, NSObject *> * signals = @{
        @"user_id": userId
    };

    [[FIRRemoteConfig remoteConfig] setCustomSignals:signals withCompletion:^(NSError *_error) {
        if (_error != nil) {
            IOS_LOGGER_ERROR(@"Firebase Remote Config user id signal error: %@", [_error description]);
        }
    }];
}

- (NSObject *)getUserIdSignal:(iOSTransparencyConsentParam *)_consent {
    if ([_consent getConsentAnalyticsWithTCF] == YES) {
        NSString * userId = [[iOSApplication sharedInstance] getUserId];

        if (userId.length != 0) {
            return userId;
        }
    }

    NSNull * empty = [NSNull null];

    return empty;
}

- (NSDictionary<NSString *, NSObject *> *)makeCustomSignals {
    iOSApplication * mengineApplication = [iOSApplication sharedInstance];
    NSInteger installTimestamp = [mengineApplication getInstallTimestamp];
    NSInteger sessionTimestamp = [mengineApplication getSessionTimestamp];
    NSInteger installAgeSeconds = [AppleDetail getTimestampOffsetSeconds:sessionTimestamp baseTimestamp:installTimestamp];

    NSInteger sessionDateYear = [mengineApplication getSessionDateYear];
    NSInteger sessionDateMonth = [mengineApplication getSessionDateMonth];
    NSInteger sessionDateDay = [mengineApplication getSessionDateDay];
    NSInteger sessionDateHour = [mengineApplication getSessionDateHour];
    NSInteger sessionDateWeekday = [mengineApplication getSessionDateWeekday];
    NSInteger sessionRND = [mengineApplication getSessionRND];
    NSInteger sessionGap = [mengineApplication getSessionGap];

    iOSTransparencyConsentParam * consent = [iOSApplication.sharedInstance getTransparencyConsent];

    NSDictionary<NSString *, NSObject *> * signals = @{
        @"user_id": [self getUserIdSignal:consent],
        @"session_dateyear": @(sessionDateYear),
        @"session_datemonth": @(sessionDateMonth),
        @"session_dateday": @(sessionDateDay),
        @"session_datehour": @(sessionDateHour),
        @"session_dateweekday": @(sessionDateWeekday),
        @"session_timestamp": @(sessionTimestamp),
        @"session_rnd": @(sessionRND),
        @"session_gap": @(sessionGap),
        @"install_age": @(installAgeSeconds)
    };

    return signals;
}

- (void)fetchRemoteConfigValues:(FIRRemoteConfig *)_remoteConfig {
    if ([[iOSNetwork sharedInstance] isNetworkAvailable] == NO) {
        return;
    }

    NSDictionary<NSString *, NSObject *> * signals = [self makeCustomSignals];

    [_remoteConfig setCustomSignals:signals withCompletion:^(NSError *_error) {
        if (_error != nil) {
            IOS_LOGGER_ERROR(@"Firebase Remote Config signals error: %@", [_error description]);
        }

        [self fetchAndActivateRemoteConfigValues:[FIRRemoteConfig remoteConfig]];
    }];
}

- (void)fetchAndActivateRemoteConfigValues:(FIRRemoteConfig *)_remoteConfig {
    [_remoteConfig fetchWithCompletionHandler:^(FIRRemoteConfigFetchStatus _status, NSError *_error) {
        switch (_status) {
            case FIRRemoteConfigFetchStatusNoFetchYet: {
                IOS_LOGGER_MESSAGE(@"FIRRemoteConfigFetchStatusNoFetchYet: %@"
                                   , [_error description]
                                   );

            } break;
            case FIRRemoteConfigFetchStatusSuccess: {
                IOS_LOGGER_MESSAGE(@"FIRRemoteConfigFetchStatusSuccess");

                [[FIRRemoteConfig remoteConfig] activateWithCompletion:^(BOOL _changed, NSError * _Nullable _error) {
                    if (_error != nil) {
                        IOS_LOGGER_ERROR(@"FIRRemoteConfigFetchStatusSuccess activate error: %@"
                              , [_error description]
                              );

                        return;
                    }

                    IOS_LOGGER_MESSAGE(@"FIRRemoteConfigFetchStatusSuccess activate changed: %d"
                          , _changed
                          );

                    if (_changed == YES) {
                        [self updateRemoteConfigValues:_remoteConfig];
                    }
                }];
            } break;
            case FIRRemoteConfigFetchStatusFailure: {
                IOS_LOGGER_ERROR(@"FIRRemoteConfigFetchStatusFailure: %@"
                                   , [_error description]
                                   );

            } break;
            case FIRRemoteConfigFetchStatusThrottled: {
                IOS_LOGGER_MESSAGE(@"FIRRemoteConfigFetchStatusThrottled: %@"
                                   , [_error description]
                                   );

            } break;
            default:
                break;
        }
    }];
}

- (void)updateRemoteConfigValues:(FIRRemoteConfig *)_remoteConfig {
    NSArray<NSString *> * remoteKeys = [_remoteConfig allKeysFromSource:FIRRemoteConfigSourceDefault];

    Class dictionaryClass = [NSDictionary class];

    NSMutableDictionary * configs = [NSMutableDictionary dictionary];
    NSMutableDictionary * ids = [NSMutableDictionary dictionary];

    for (NSString * key in remoteKeys) {
        FIRRemoteConfigValue * value = [_remoteConfig configValueForKey:key];

        if (value == nil) {
            IOS_LOGGER_MESSAGE(@"iOS Firebase Remote Config has no value: %@", key);

            continue;
        }

        id jsonValue = [value JSONValue];

        if ([jsonValue isKindOfClass:dictionaryClass] == NO) {
            IOS_LOGGER_ERROR(@"[ERROR] iOS Firebase Remote Config value is not a JSON object: %@", key);

            continue;
        }

        NSDictionary * json = (NSDictionary *)jsonValue;

        [configs setObject:json forKey:key];

        id idValueObj = [json objectForKey:@"id"];

        if (idValueObj == nil) {
            continue;
        }

        if ([idValueObj isKindOfClass:[NSNumber class]] == NO) {
            continue;
        }

        [ids setObject:(NSNumber *)idValueObj forKey:key];
    }

    @synchronized (self) {
        self.m_configs = configs;
        self.m_ids = ids;
    }

    [iOSDetail config:configs ids:ids];
}

- (BOOL)hasRemoteConfig:(NSString *)_key {
    @synchronized (self) {
        BOOL exist = [self.m_configs objectForKey:_key] != nil;

        return exist;
    }
}

- (NSDictionary *)getRemoteConfigValue:(NSString *)_key {
    @synchronized (self) {
        NSDictionary * value = [self.m_configs objectForKey:_key];

        return value;
    }
}



@end
