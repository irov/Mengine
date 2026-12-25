#import "iOSFirebasePerformanceMonitoringPlugin.h"

#import <FirebasePerformance/FirebasePerformance.h>

@implementation iOSFirebasePerformanceMonitoringPlugin

#pragma mark - iOSPluginInterface

- (BOOL)application:(UIApplication *)_application didFinishLaunchingWithOptions:(NSDictionary *)_launchOptions {
    return YES;
}

#pragma mark - iOSPluginTransparencyConsentDelegateInterface

- (void)onTransparencyConsent:(iOSTransparencyConsentParam *)_consent {
    // Keep the SDK's last setting for the app start trace until consent is resolved.
    if ([_consent isPending] == YES) {
        return;
    }

    BOOL enabled = [_consent getConsentAnalyticsStorage];
    [FIRPerformance sharedInstance].dataCollectionEnabled = enabled;
}

@end
