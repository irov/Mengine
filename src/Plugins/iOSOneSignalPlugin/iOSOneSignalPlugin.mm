#import "iOSOneSignalPlugin.h"

#import "Environment/Apple/AppleBundle.h"
#import "Environment/iOS/iOSApplication.h"
#import "Environment/iOS/iOSLog.h"

#import <OneSignalFramework/OneSignalFramework.h>

@implementation iOSOneSignalPlugin

#pragma mark - iOSPluginInterface

- (BOOL)application:(UIApplication *)_application didFinishLaunchingWithOptions:(NSDictionary *)_launchOptions {
    if ([AppleBundle hasPluginConfig:@"MengineiOSOneSignalPlugin"] == NO) {
        return YES;
    }

    NSString * MengineiOSOneSignalPlugin_AppId = [AppleBundle getPluginConfigString:@"MengineiOSOneSignalPlugin" withKey:@"AppId" withDefault:nil];

#ifdef MENGINE_DEBUG
    [OneSignal.Debug setLogLevel:ONE_S_LL_VERBOSE];
#endif

    if (MengineiOSOneSignalPlugin_AppId == nil) {
        return YES;
    }

    [OneSignal setConsentRequired:YES];
    [OneSignal initialize:MengineiOSOneSignalPlugin_AppId withLaunchOptions:_launchOptions];

    iOSTransparencyConsentParam * consent = [iOSApplication.sharedInstance getTransparencyConsent];
    [self onTransparencyConsent:consent];

    return YES;
}

#pragma mark - iOSPluginTransparencyConsentDelegateInterface

- (void)onTransparencyConsent:(iOSTransparencyConsentParam *)_consent {
    BOOL consentGiven = [_consent getPurposeConsentArgument:0] == YES && [_consent getPurposeConsentArgument:3] == YES && [_consent getPurposeConsentArgument:4] == YES;

    IOS_LOGGER_MESSAGE( @"[OneSignal] consent given: %@"
        , consentGiven == YES ? @"YES" : @"NO"
    );

    [OneSignal setConsentGiven:consentGiven];
}

@end
