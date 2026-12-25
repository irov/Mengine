#pragma once

#import <AppLovinSDK/AppLovinSDK.h>
#import <Foundation/Foundation.h>
#import <DTBiOSSDK/DTBAdCallback.h>

@interface iOSAppLovinRewardedAmazonLoader : NSObject<DTBAdCallback>

- (instancetype _Nonnull) initWithSlotId:(NSString * _Nonnull) _amazonAdSlotId rewardedAd:(MARewardedAd *_Nonnull) _rewardedAd;

@property (nonatomic, strong) MARewardedAd *_Nonnull m_rewardedAd;

@end
