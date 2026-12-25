#import "iOSAppLovinBannerAmazonLoader.h"

#import <DTBiOSSDK/DTBAdLoader.h>

@implementation iOSAppLovinBannerAmazonLoader

- (instancetype _Nonnull) initWithSlotId:(NSString * _Nullable) _amazonAdSlotId adView:(MAAdView * _Nonnull) _adView rect:(CGRect) _rect {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_adView = _adView;

    DTBAdSize *size = [[DTBAdSize alloc] initBannerAdSizeWithWidth: _rect.size.width
                                                            height: _rect.size.height
                                                       andSlotUUID: _amazonAdSlotId];

    DTBAdLoader *adLoader = [[DTBAdLoader alloc] init];
    [adLoader setAdSizes: @[size]];
    [adLoader loadAd: self];

    return self;
}

#pragma mark - DTBAdCallback Protocol

- (void) onFailure:(DTBAdError) _error dtbAdErrorInfo:(DTBAdErrorInfo *) _errorInfo {
    [self.m_adView setLocalExtraParameterForKey: @"amazon_ad_error" value: _errorInfo];
    [self.m_adView loadAd];
}

- (void) onSuccess:(DTBAdResponse *) _adResponse {
    [self.m_adView setLocalExtraParameterForKey: @"amazon_ad_response" value: _adResponse];
    [self.m_adView loadAd];
}

@end
