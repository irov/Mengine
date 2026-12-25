#pragma once

#import "Environment/Apple/AppleIncluder.h"

#import "iOSAdMobBaseDelegate.h"

#include "Configuration/Configurations.h"

#import <GoogleMobileAds/GoogleMobileAds.h>

@interface iOSAdMobBannerDelegate : iOSAdMobBaseDelegate<GADBannerViewDelegate, GADAdSizeDelegate>

- (instancetype _Nullable)initWithAdUnitIdentifier:(NSString * _Nonnull) _adUnitId
                                     advertisement:(id<iOSAdvertisementInterface> _Nonnull)_advertisement
                                         placement:(NSString * _Nonnull) _placement
                                            anchor:(EiOSAdvertisementBannerAnchor)_anchor
                                          adaptive:(BOOL) _adaptive;

- (void)show;
- (void)hide;

- (CGSize)getSize;
- (CGRect)getRect;

- (CGFloat)getHeightPx;
- (CGFloat)getWidthPx;

@property (nonatomic, strong) GADBannerView * _Nullable m_bannerView;
@property (nonatomic, strong) NSString * _Nonnull m_placement;

@property (assign) BOOL m_bannerAdaptive;
@property (nonatomic, assign) BOOL m_bannerLoaded;
@property (nonatomic, assign) BOOL m_bannerShowRequested;

@end
