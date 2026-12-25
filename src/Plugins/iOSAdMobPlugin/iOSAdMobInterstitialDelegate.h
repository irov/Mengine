#pragma once

#import "iOSAdMobBaseDelegate.h"

#import "Environment/Apple/AppleIncluder.h"

#include "Configuration/Configurations.h"

#import <GoogleMobileAds/GoogleMobileAds.h>

@interface iOSAdMobInterstitialDelegate : iOSAdMobBaseDelegate<GADFullScreenContentDelegate>

- (instancetype _Nullable) initWithAdUnitIdentifier:(NSString * _Nonnull) _adUnitId advertisement:(id<iOSAdvertisementInterface> _Nonnull)_advertisement;

- (BOOL) canYouShow:(NSString * _Nonnull) _placement;
- (BOOL) show:(NSString * _Nonnull) _placement;
- (BOOL) isShowing;

@property (nonatomic, strong) GADInterstitialAd * _Nullable m_interstitialAd;
@property (nonatomic, strong) NSString * _Nullable m_placement;

@property (atomic, assign) BOOL m_showing;

@end
