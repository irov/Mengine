#pragma once

#import "Environment/iOS/iOSPluginInterface.h"
#import "Environment/iOS/iOSPluginUserIdDelegateInterface.h"
#import "Environment/iOS/iOSPluginLoggerDelegateInterface.h"
#import "Environment/iOS/iOSPluginTransparencyConsentDelegateInterface.h"

#import "iOSFirebaseCrashlyticsInterface.h"

@interface iOSFirebaseCrashlyticsPlugin : NSObject<iOSFirebaseCrashlyticsInterface, iOSPluginInterface, iOSPluginLoggerDelegateInterface, iOSPluginUserIdDelegateInterface, iOSPluginTransparencyConsentDelegateInterface>

@property (atomic, assign) BOOL m_userIdAllowed;

@end
