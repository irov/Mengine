#pragma once

#import "Environment/iOS/iOSPluginInterface.h"
#import "Environment/iOS/iOSPluginUserIdDelegateInterface.h"
#import "Environment/iOS/iOSPluginTransparencyConsentDelegateInterface.h"

#import <AdjustSdk/Adjust.h>
#import <AdjustSdk/ADJConfig.h>

@interface iOSAdjustPlugin : NSObject<iOSPluginInterface, iOSPluginUserIdDelegateInterface, iOSPluginTransparencyConsentDelegateInterface, AdjustDelegate>

@property (nonatomic, strong) NSData * m_pushToken;
@property (nonatomic, assign) BOOL m_configured;
@property (nonatomic, assign) BOOL m_started;

+ (instancetype)sharedInstance;

- (void)eventTraking:(NSString *)token;
- (void)revenueTracking:(NSString *)token amount:(double)amount currency:(NSString *)currency;

@end
