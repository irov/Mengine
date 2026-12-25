#pragma once

#import <Foundation/Foundation.h>
#import <AppLovinSDK/AppLovinSDK.h>
#import <DTBiOSSDK/DTBAdCallback.h>

@interface iOSAppLovinBannerAmazonLoader : NSObject<DTBAdCallback>

- (instancetype _Nonnull) initWithSlotId:(NSString * _Nullable) _amazonAdSlotId adView:(MAAdView * _Nonnull) _adView rect:(CGRect) _rect;

@property (nonatomic, strong) MAAdView * _Nonnull m_adView;

@end
