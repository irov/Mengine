#import "iOSAppLovinInterstitialAmazonLoader.h"

#import <DTBiOSSDK/DTBAdLoader.h>

@implementation iOSAppLovinInterstitialAmazonLoader

- (instancetype _Nonnull) initWithSlotId:(NSString* _Nullable) _amazonAdSlotId interstitialAd:(MAInterstitialAd* _Nonnull) _interstitialAd {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_interstitialAd = _interstitialAd;

    DTBAdLoader *adLoader = [[DTBAdLoader alloc] init];
    [adLoader setAdSizes: @[
        [[DTBAdSize alloc] initInterstitialAdSizeWithSlotUUID: _amazonAdSlotId]
    ]];

    [adLoader loadAd: self];

    return self;
}

#pragma mark - DTBAdCallback Protocol

- (void) onFailure:(DTBAdError) _error dtbAdErrorInfo:(DTBAdErrorInfo *) _errorInfo {
    [self.m_interstitialAd setLocalExtraParameterForKey: @"amazon_ad_error" value: _errorInfo];
    [self.m_interstitialAd loadAd];
}

- (void) onSuccess:(DTBAdResponse *) _adResponse {
    [self.m_interstitialAd setLocalExtraParameterForKey: @"amazon_ad_response" value: _adResponse];
    [self.m_interstitialAd loadAd];
}

@end
