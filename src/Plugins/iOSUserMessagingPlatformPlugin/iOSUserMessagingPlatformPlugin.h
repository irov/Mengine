#pragma once

#import "Environment/iOS/iOSPluginInterface.h"
#import "Environment/iOS/iOSPluginTransparencyConsentProviderInterface.h"
#import "iOSUserMessagingPlatformInterface.h"

NS_ASSUME_NONNULL_BEGIN

@interface iOSUserMessagingPlatformPlugin : NSObject<iOSPluginInterface, iOSPluginTransparencyConsentProviderInterface, iOSUserMessagingPlatformInterface>

+ (instancetype)sharedInstance;

- (void)showConsentFlow;
- (BOOL)isConsentFlowUserGeographyGDPR;
- (void)waitForConsentCompletion:(void (^)(void))_completion;

@property (atomic, assign) BOOL m_completed;
@property (atomic, assign) iOSUserMessagingPlatformConsentState m_consentState;
@property (atomic, assign) NSInteger m_retryAttempt;
@property (nonatomic, strong) NSMutableArray<void (^)(void)> * m_completionHandlers;

@end


NS_ASSUME_NONNULL_END
