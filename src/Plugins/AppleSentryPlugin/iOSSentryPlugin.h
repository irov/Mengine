#pragma once

#import "Environment/iOS/iOSPluginInterface.h"
#import "Environment/iOS/iOSPluginLoggerDelegateInterface.h"
#import "Environment/iOS/iOSPluginTransparencyConsentDelegateInterface.h"

@interface iOSSentryPlugin : NSObject<iOSPluginInterface, iOSPluginLoggerDelegateInterface, iOSPluginTransparencyConsentDelegateInterface>

@end
