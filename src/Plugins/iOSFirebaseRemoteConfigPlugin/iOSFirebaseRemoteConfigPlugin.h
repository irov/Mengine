#pragma once

#import "Environment/iOS/iOSPluginInterface.h"
#import "Environment/iOS/iOSPluginTransparencyConsentDelegateInterface.h"

#import "iOSFirebaseRemoteConfigInterface.h"

@interface iOSFirebaseRemoteConfigPlugin : NSObject<iOSPluginInterface, iOSPluginTransparencyConsentDelegateInterface, iOSFirebaseRemoteConfigInterface>

@property (nonatomic) NSDictionary * m_configs;
@property (nonatomic) NSDictionary * m_ids;

@end
