#pragma once

#import "Environment/iOS/iOSPluginInterface.h"
#import "Environment/iOS/iOSPluginUserIdDelegateInterface.h"
#import "Environment/iOS/iOSPluginAdRevenueDelegateInterface.h"
#import "Environment/iOS/iOSPluginAnalyticDelegateInterface.h"
#import "Environment/iOS/iOSPluginTransparencyConsentDelegateInterface.h"

@interface iOSAmplitudePlugin : NSObject<iOSPluginInterface, iOSPluginUserIdDelegateInterface, iOSPluginAdRevenueDelegateInterface, iOSPluginAnalyticDelegateInterface, iOSPluginTransparencyConsentDelegateInterface>

@property (nonatomic, strong) NSString * m_apiKey;
@property (nonatomic, assign) BOOL m_started;

@end
