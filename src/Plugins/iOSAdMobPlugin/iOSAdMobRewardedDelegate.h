#pragma once

#import "iOSAdMobBaseDelegate.h"

#import "Environment/Apple/AppleIncluder.h"

#include "Configuration/Configurations.h"

#import <GoogleMobileAds/GoogleMobileAds.h>

@interface iOSAdMobRewardedDelegate : iOSAdMobBaseDelegate<GADFullScreenContentDelegate>

- (instancetype _Nullable) initWithAdUnitIdentifier:(NSString * _Nonnull)_adUnitId advertisement:(id<iOSAdvertisementInterface> _Nonnull)_advertisement;

- (BOOL) canOffer:(NSString * _Nonnull)_placement;
- (BOOL) canYouShow:(NSString * _Nonnull)_placement;
- (BOOL) show:(NSString * _Nonnull)_placement;
- (BOOL) isShowing;

@property (nonatomic, strong) GADRewardedAd * _Nullable m_rewardedAd;
@property (nonatomic, strong) NSString * _Nullable m_placement;

@property (atomic, assign) BOOL m_showing;

@end
