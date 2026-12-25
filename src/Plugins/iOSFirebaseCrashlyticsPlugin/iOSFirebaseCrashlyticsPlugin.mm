#import "iOSFirebaseCrashlyticsPlugin.h"

#import "Environment/Apple/AppleString.h"
#import "Environment/Apple/AppleDetail.h"

#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSApplication.h"
#import "Environment/iOS/iOSLog.h"

#import "iOSFirebaseCrashlyticsANRMonitor.h"

#import <FirebaseCrashlytics/FirebaseCrashlytics.h>

#define PLUGIN_BUNDLE_NAME "MengineiOSFirebaseAnalyticsPlugin"

@implementation iOSFirebaseCrashlyticsPlugin

+ (instancetype)sharedInstance {
    static iOSFirebaseCrashlyticsPlugin *sharedInstance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        sharedInstance = [iOSDetail getPluginDelegateOfClass:[iOSFirebaseCrashlyticsPlugin class]];
    });
    return sharedInstance;
}

- (void)log:(NSString *)_message {
    [[FIRCrashlytics crashlytics] log:_message];
}

- (void)setCustomValue:(NSString *)_value forKey:(NSString *)_key {
    [[FIRCrashlytics crashlytics] setCustomValue:_value forKey:_key];
}

- (void)setCustomKeysAndValues:(NSDictionary *)_keysAndValues {
    [[FIRCrashlytics crashlytics] setCustomKeysAndValues:_keysAndValues];
}

- (void)recordError:(NSString *)_name errorCode:(NSInteger)_code {
    IOS_LOGGER_MESSAGE( @"record error name: %@ code: %lu"
        , _name
        , _code
    );

    NSDictionary *userInfo = @{
        NSLocalizedDescriptionKey:_name
    };

    NSError * error = [NSError errorWithDomain:@("com.mengine.firebase")
                                          code:_code
                                      userInfo:userInfo];

    [[FIRCrashlytics crashlytics] recordError:error];
}

- (void)recordError:(NSError *)_error {
    IOS_LOGGER_MESSAGE( @"record error: %@"
        , [AppleDetail getMessageFromNSError:_error]
    );

    [[FIRCrashlytics crashlytics] recordError:_error];
}

#pragma mark - iOSPluginInterface

- (BOOL)application:(UIApplication *)_application didFinishLaunchingWithOptions:(NSDictionary *)_launchOptions {
    [[FIRCrashlytics crashlytics] setCrashlyticsCollectionEnabled:MENGINE_DEBUG_VALUE(NO, YES)];

    iOSTransparencyConsentParam * consent = [iOSApplication.sharedInstance getTransparencyConsent];

    [self onTransparencyConsent:consent];

    [[iOSFirebaseCrashlyticsANRMonitor sharedInstance] runANRMainWatcher];

    return YES;
}

- (void)applicationWillTerminate:(UIApplication *)_application {
    (void)_application;

    [[iOSFirebaseCrashlyticsANRMonitor sharedInstance] stopANRWatcher];
}

- (void)onFinalize {
    [[iOSFirebaseCrashlyticsANRMonitor sharedInstance] stopANRWatcher];
}

#pragma mark - iOSPluginTransparencyConsentDelegateInterface

// Crashes are reported in any case, but whose they are only with the consent of the player.
- (void)onTransparencyConsent:(iOSTransparencyConsentParam *)_consent {
    self.m_userIdAllowed = [_consent getConsentAnalyticsWithTCF];

    if (self.m_userIdAllowed == NO) {
        [[FIRCrashlytics crashlytics] setUserID:nil];

        return;
    }

    NSString * userId = [iOSApplication.sharedInstance getUserId];

    [[FIRCrashlytics crashlytics] setUserID:userId];
}

#pragma mark - iOSPluginUserIdDelegateInterface

- (void)onUserId:(iOSUserParam *)_user {
    if (self.m_userIdAllowed == NO) {
        return;
    }

    [[FIRCrashlytics crashlytics] setUserID:_user.USER_ID];
}

- (void)onRemoveUserData {
    [[FIRCrashlytics crashlytics] deleteUnsentReports];
    [[FIRCrashlytics crashlytics] setUserID:nil];
}

#pragma mark - iOSPluginLoggerDelegateInterface

- (void)onLogger:(AppleLogRecordParam *)_record {
    switch (_record.LOG_LEVEL) {
        case Mengine::LM_ERROR: {
            if ((_record.LOG_FILTER & Mengine::LFILTER_EXCEPTION) == Mengine::LFILTER_EXCEPTION) {
                NSDictionary *userInfo = @{
                    NSLocalizedDescriptionKey:_record.LOG_DATA
                };

                NSError * error = [NSError errorWithDomain:_record.LOG_CATEGORY
                                                      code:0
                                                  userInfo:userInfo];

                [[FIRCrashlytics crashlytics] recordError:error];
            } else {
                [[FIRCrashlytics crashlytics] log:_record.LOG_DATA];
            }
        }break;
        case Mengine::LM_FATAL: {
            NSDictionary *userInfo = @{
                NSLocalizedDescriptionKey:_record.LOG_DATA
            };

            NSError * error = [NSError errorWithDomain:_record.LOG_CATEGORY
                                                  code:0
                                              userInfo:userInfo];

            [[FIRCrashlytics crashlytics] recordError:error];
        }break;
        default:
            break;
    }
}

@end
