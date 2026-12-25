#pragma once

#import <Foundation/Foundation.h>
#import <AppLovinSDK/AppLovinSDK.h>
#import <DTBiOSSDK/DTBAdCallback.h>

@interface iOSAppLovinInterstitialAmazonLoader : NSObject<DTBAdCallback>

- (instancetype _Nonnull) initWithSlotId:(NSString* _Nullable)_amazonAdSlotId interstitialAd:(MAInterstitialAd* _Nonnull) _interstitialAd;

@property (nonatomic, strong) MAInterstitialAd * _Nonnull m_interstitialAd;

@end
