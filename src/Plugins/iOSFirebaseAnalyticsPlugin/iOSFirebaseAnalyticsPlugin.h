#pragma once

#import "Environment/iOS/iOSPluginInterface.h"
#import "Environment/iOS/iOSPluginUserIdDelegateInterface.h"
#import "Environment/iOS/iOSPluginAdRevenueDelegateInterface.h"
#import "Environment/iOS/iOSPluginTransparencyConsentDelegateInterface.h"
#import "Environment/iOS/iOSPluginAnalyticDelegateInterface.h"
#import "Environment/iOS/iOSPluginAttributionDelegateInterface.h"

@interface iOSFirebaseAnalyticsPlugin : NSObject<iOSPluginInterface, iOSPluginAdRevenueDelegateInterface, iOSPluginTransparencyConsentDelegateInterface, iOSPluginUserIdDelegateInterface, iOSPluginAnalyticDelegateInterface, iOSPluginAttributionDelegateInterface>

+ (instancetype)sharedInstance;

- (void)sendEvent:(NSString *)_name parameters:(NSDictionary<NSString *, id> *)_parameters;

@property (nonatomic, assign) BOOL m_analyticsEnabled;

@end
