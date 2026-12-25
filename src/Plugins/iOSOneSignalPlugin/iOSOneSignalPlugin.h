#pragma once

#import "Environment/iOS/iOSPluginInterface.h"
#import "Environment/iOS/iOSPluginTransparencyConsentDelegateInterface.h"

@interface iOSOneSignalPlugin : NSObject<iOSPluginInterface, iOSPluginTransparencyConsentDelegateInterface>

@end
