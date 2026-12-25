#pragma once

#import "Environment/Apple/AppleIncluder.h"
#import "Environment/iOS/iOSAdFormat.h"

NS_ASSUME_NONNULL_BEGIN

typedef NS_ENUM( NSInteger, EiOSAdvertisementBannerAnchor ) {
    IOS_ADVERTISEMENT_BANNER_ANCHOR_BOTTOM,
    IOS_ADVERTISEMENT_BANNER_ANCHOR_TOP
};

@protocol iOSAdvertisementCallbackInterface <NSObject>
- (void)oniOSAdvertisementShowSuccess:(NSString *)_placement;
- (void)oniOSAdvertisementShowFailed:(NSString *)_placement withError:(NSInteger)_code;
- (void)oniOSAdvertisementRevenuePaid:(NSString *)_placement withRevenue:(double)_revenue;
- (void)oniOSAdvertisementUserRewarded:(NSString *)_placement withLabel:(NSString *)_label withAmount:(NSInteger)_amount;
@end

@protocol iOSAdvertisementProviderInterface <NSObject>
- (BOOL)hasBanner;
- (BOOL)isBannerLoaded;
- (void)showBanner;
- (void)hideBanner;
- (BOOL)getBannerWidth:(uint32_t *)_width height:(uint32_t *)_height;

- (BOOL)hasTopper;
- (BOOL)isTopperLoaded;
- (void)showTopper;
- (void)hideTopper;
- (BOOL)getTopperWidth:(uint32_t *)_width height:(uint32_t *)_height;

- (BOOL)hasInterstitial;
- (BOOL)canYouShowInterstitial:(NSString *)_placement;
- (BOOL)showInterstitial:(NSString *)_placement;
- (BOOL)isShowingInterstitial;

- (BOOL)hasRewarded;
- (BOOL)canOfferRewarded:(NSString *)_placement;
- (BOOL)canYouShowRewarded:(NSString *)_placement;
- (BOOL)showRewarded:(NSString *)_placement;
- (BOOL)isShowingRewarded;

- (BOOL)hasRewardedInterstitial;
- (BOOL)canYouShowRewardedInterstitial:(NSString *)_placement;
- (BOOL)showRewardedInterstitial:(NSString *)_placement;
- (BOOL)isShowingRewardedInterstitial;
@end

@protocol iOSAdvertisementInterface <iOSAdvertisementProviderInterface>
+ (instancetype)sharedInstance;

- (void)setProvider:(id<iOSAdvertisementProviderInterface> _Nullable)_provider;
- (id<iOSAdvertisementProviderInterface> _Nullable)getProvider;

- (void)onAdUserRewarded:(NSString *)_placement;

- (void)readyAdProvider:(BOOL)_successful;

- (BOOL)isShowingInterstitial;
- (BOOL)isShowingRewarded;

- (BOOL)getNoAds;

- (void)setBannerCallback:(id<iOSAdvertisementCallbackInterface> _Nullable)_callback;
- (id<iOSAdvertisementCallbackInterface> _Nullable)getBannerCallback;

- (void)setInterstitialCallback:(id<iOSAdvertisementCallbackInterface> _Nullable)_callback;
- (id<iOSAdvertisementCallbackInterface> _Nullable)getInterstitialCallback;

- (void)setRewardedCallback:(id<iOSAdvertisementCallbackInterface> _Nullable)_callback;
- (id<iOSAdvertisementCallbackInterface> _Nullable)getRewardedCallback;

- (void)setAdFreeze:(NSString *)_adName freeze:(BOOL)_freeze;
@end

NS_ASSUME_NONNULL_END
