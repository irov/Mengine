#import "iOSAppLovinRewardedAmazonLoader.h"

#import <DTBiOSSDK/DTBAdLoader.h>

@implementation iOSAppLovinRewardedAmazonLoader

- (instancetype _Nonnull) initWithSlotId:(NSString * _Nonnull) _amazonAdSlotId rewardedAd:(MARewardedAd *_Nonnull) _rewardedAd {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_rewardedAd = _rewardedAd;

    DTBAdLoader *adLoader = [[DTBAdLoader alloc] init];

    // Switch video player width and height values(320, 480) depending on device orientation
    [adLoader setAdSizes: @[
        [[DTBAdSize alloc] initVideoAdSizeWithPlayerWidth: UIScreen.mainScreen.bounds.size.width
                                                   height: UIScreen.mainScreen.bounds.size.height
                                              andSlotUUID: _amazonAdSlotId]
    ]];

    [adLoader loadAd: self];

    return self;
}

#pragma mark - DTBAdCallback Protocol

- (void) onFailure:(DTBAdError) _error dtbAdErrorInfo:(DTBAdErrorInfo *) _errorInfo {
    [self.m_rewardedAd setLocalExtraParameterForKey: @"amazon_ad_error" value: _errorInfo];
    [self.m_rewardedAd loadAd];
}

- (void) onSuccess:(DTBAdResponse *) _adResponse {
    [self.m_rewardedAd setLocalExtraParameterForKey: @"amazon_ad_response" value: _adResponse];
    [self.m_rewardedAd loadAd];
}

@end
