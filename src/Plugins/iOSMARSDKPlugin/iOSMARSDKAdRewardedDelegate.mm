#import "iOSMARSDKAdRewardedDelegate.h"

#import "Environment/Apple/AppleDetail.h"
#import "Environment/iOS/iOSLog.h"

@implementation iOSMARSDKAdRewardedDelegate

#pragma mark -

- (instancetype _Nonnull)initWithMARSDK:(id<iOSMARSDKInterface>)_marsdk {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_marsdk = _marsdk;

    return self;
}

#pragma mark - MARAdRewardedDelegate

- (void) MARAdRewardedDidFailed:(MARAdErrorCode)_code withMessage: (NSString *)_message adDict:(NSDictionary *)_adDict {
    IOS_LOGGER_MESSAGE( @"MARAdRewardedDidFailed code: %d message: %s adDict: %s"
        , (int32_t)_code
        , [_message UTF8String]
        , [[NSString stringWithFormat:@"%@", _adDict] UTF8String]
    );

    id<iOSMARSDKProviderInterface> provider = [self.m_marsdk getProvider];

    if (provider == nil) {
        return;
    }

    [AppleDetail addMainQueueOperation:^{
        [provider onAdRewardedDidFailed];
    }];
}

- (void) MARAdRewardedDidLoaded:(NSDictionary *)_adDict {
    IOS_LOGGER_MESSAGE( @"MARAdRewardedDidLoaded adDict: %s"
        , [[NSString stringWithFormat:@"%@", _adDict] UTF8String]
    );

    id<iOSMARSDKProviderInterface> provider = [self.m_marsdk getProvider];

    if (provider == nil) {
        return;
    }

    [AppleDetail addMainQueueOperation:^{
        [provider onAdRewardedDidLoaded];
    }];
}

- (void) MARAdRewardedDidShow:(NSDictionary *)_adDict {
    IOS_LOGGER_MESSAGE( @"MARAdRewardedDidShow adDict: %s"
        , [[NSString stringWithFormat:@"%@", _adDict] UTF8String]
    );

    id<iOSMARSDKProviderInterface> provider = [self.m_marsdk getProvider];

    if (provider == nil) {
        return;
    }

    [AppleDetail addMainQueueOperation:^{
        [provider onAdRewardedDidShow];
    }];
}

- (void) MARAdRewardedDidShowFailed:(NSDictionary *)_adDict {
    IOS_LOGGER_MESSAGE( @"MARAdRewardedDidShowFailed adDict: %s"
        , [[NSString stringWithFormat:@"%@", _adDict] UTF8String]
    );

    id<iOSMARSDKProviderInterface> provider = [self.m_marsdk getProvider];

    if (provider == nil) {
        return;
    }

    [AppleDetail addMainQueueOperation:^{
        [provider onAdRewardedDidShowFailed];
    }];
}

- (void) MARAdRewardedDidClicked:(NSDictionary *)_adDict {
    IOS_LOGGER_MESSAGE( @"MARAdRewardedDidClicked adDict: %s"
        , [[NSString stringWithFormat:@"%@", _adDict] UTF8String]
    );

    id<iOSMARSDKProviderInterface> provider = [self.m_marsdk getProvider];

    if (provider == nil) {
        return;
    }

    [AppleDetail addMainQueueOperation:^{
        [provider onAdRewardedDidClicked];
    }];
}

- (void) MARAdRewardedDidClosed:(NSDictionary *)_adDict {
    IOS_LOGGER_MESSAGE( @"MARAdRewardedDidClosed adDict: %s"
        , [[NSString stringWithFormat:@"%@", _adDict] UTF8String]
    );

    id<iOSMARSDKProviderInterface> provider = [self.m_marsdk getProvider];

    if (provider == nil) {
        return;
    }

    [AppleDetail addMainQueueOperation:^{
        [provider onAdRewardedDidClosed];
    }];
}

- (void) MARAdRewardedDidSkipped:(NSDictionary *)_adDict {
    IOS_LOGGER_MESSAGE( @"MARAdRewardedDidSkipped adDict: %s"
        , [[NSString stringWithFormat:@"%@", _adDict] UTF8String]
    );

    id<iOSMARSDKProviderInterface> provider = [self.m_marsdk getProvider];

    if (provider == nil) {
        return;
    }

    [AppleDetail addMainQueueOperation:^{
        [provider onAdRewardedDidSkipped];
    }];
}

- (void) MARAdRewardedDidFinished:(NSString *)_itemName itemNum:(int)_itemNum adDict:(NSDictionary *)_adDict {
    IOS_LOGGER_MESSAGE( @"MARAdRewardedDidFinished adDict: %s"
        , [[NSString stringWithFormat:@"%@", _adDict] UTF8String]
    );

    id<iOSMARSDKProviderInterface> provider = [self.m_marsdk getProvider];

    if (provider == nil) {
        return;
    }

    [AppleDetail addMainQueueOperation:^{
        [provider onAdRewardedDidFinished:_itemName itemNum:_itemNum];
    }];
}

@end
