#pragma once

#import "iOSAdMobBaseDelegate.h"

@interface iOSAdMobRewardedInterstitialDelegate : iOSAdMobBaseDelegate<GADFullScreenContentDelegate>

- (instancetype _Nullable)initWithAdUnitIdentifier:(NSString * _Nonnull)_adUnitId advertisement:(id<iOSAdvertisementInterface> _Nonnull)_advertisement;

- (BOOL)canYouShow:(NSString * _Nonnull)_placement;
- (BOOL)show:(NSString * _Nonnull)_placement;
- (BOOL)isShowing;

@property (nonatomic, strong) GADRewardedInterstitialAd * _Nullable m_ad;
@property (nonatomic, copy) NSString * _Nullable m_placement;
@property (nonatomic, assign) BOOL m_loading;
@property (nonatomic, assign) BOOL m_showing;
@property (nonatomic, assign) BOOL m_rewarded;
@property (nonatomic, assign) NSTimeInterval m_loadedTimestamp;

@end
