#pragma once

#import "Environment/iOS/iOSPluginInterface.h"
#import "Environment/iOS/iOSPluginTransparencyConsentDelegateInterface.h"

@interface iOSFirebasePerformanceMonitoringPlugin : NSObject<iOSPluginInterface, iOSPluginTransparencyConsentDelegateInterface>

@end
