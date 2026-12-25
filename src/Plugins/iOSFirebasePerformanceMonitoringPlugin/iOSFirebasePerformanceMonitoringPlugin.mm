#import "iOSFirebasePerformanceMonitoringPlugin.h"

#import <FirebasePerformance/FirebasePerformance.h>

@implementation iOSFirebasePerformanceMonitoringPlugin

#pragma mark - iOSPluginInterface

- (BOOL)application:(UIApplication *)application didFinishLaunchingWithOptions:(NSDictionary *)launchOptions {
    return YES;
}

#pragma mark - iOSPluginTransparencyConsentDelegateInterface

- (void)onTransparencyConsent:(iOSTransparencyConsentParam *)consent {
    // Keep the SDK's last setting for the app start trace until consent is resolved.
    if ([consent isPending] == YES) {
        return;
    }

    BOOL enabled = [consent getConsentAnalyticsStorage];
    [FIRPerformance sharedInstance].dataCollectionEnabled = enabled;
}

@end
