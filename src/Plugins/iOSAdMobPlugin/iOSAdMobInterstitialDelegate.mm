#import "iOSAdMobInterstitialDelegate.h"

#include "Interface/PlatformServiceInterface.h"
#include "Interface/ApplicationInterface.h"
#include "Interface/SoundServiceInterface.h"

#include "Kernel/ConstStringHelper.h"

#import "Environment/Apple/AppleDetail.h"
#import "Environment/Apple/AppleString.h"

#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSLog.h"

#import "iOSAdMobPlugin.h"

@implementation iOSAdMobInterstitialDelegate

- (instancetype _Nullable) initWithAdUnitIdentifier:(NSString * _Nonnull)_adUnitId advertisement:(id<iOSAdvertisementInterface> _Nonnull)_advertisement {
    self = [super initWithAdUnitIdentifier:_adUnitId adFormat:@"interstitial" advertisement:_advertisement];

    if (self == nil) {
        return nil;
    }

    self.m_interstitialAd = nil;

    self.m_showing = NO;

    [self loadAd];

    return self;
}

- (void) dealloc {
    [self destroyInterstitialAd];
}

- (void) destroyInterstitialAd {
    if (self.m_interstitialAd != nil) {
        self.m_interstitialAd.fullScreenContentDelegate = nil;

        self.m_interstitialAd = nil;
    }
}

- (void) eventInterstitial:(NSString * _Nonnull) _eventName params:(NSDictionary<NSString *, id> * _Nullable) _params {
    [self event:[@"mng_admob_interstitial_" stringByAppendingString:_eventName] params:_params];
}

- (BOOL) canYouShow:(NSString * _Nonnull)_placement {
    BOOL ready = (self.m_interstitialAd != nil);

    [self log:@"canYouShow" withParams:@{@"placement":_placement, @"ready":@(ready)}];

    if (ready == NO) {
        [self eventInterstitial:@"show" params:@{
            @"placement": _placement,
            @"ready": @(NO)
        }];

        return NO;
    }

    return YES;
}

- (BOOL) show:(NSString * _Nonnull)_placement {
    BOOL ready = (self.m_interstitialAd != nil);

    [self log:@"show" withParams:@{@"placement":_placement, @"ready":@(ready)}];

    [self eventInterstitial:@"show" params:@{
        @"placement": _placement,
        @"ready": @(ready)
    }];

    if (ready == NO) {
        return NO;
    }

    self.m_placement = _placement;

    self.m_showing = YES;

    UIViewController * viewController = [iOSDetail getRootViewController];

    [self.m_interstitialAd presentFromRootViewController:viewController];

    return YES;
}

- (BOOL) isShowing {
    return self.m_showing;
}

- (void) requestAd {
    if (self.m_adUnitId == nil) {
        return;
    }

    [self increaseRequestId];

    [self log:@"loadAd"];

    [self eventInterstitial:@"load" params:@{}];

    GADRequest * request = [self createAdRequest];

    __weak iOSAdMobInterstitialDelegate * weakSelf = self;

    [GADInterstitialAd loadWithAdUnitID:self.m_adUnitId
                                request:request
                      completionHandler:^(GADInterstitialAd * _Nullable _interstitialAd, NSError * _Nullable _error) {
        __strong iOSAdMobInterstitialDelegate * strongSelf = weakSelf;

        if (strongSelf == nil) {
            return;
        }

        if (_error != nil) {
            [strongSelf log:@"loadWithAdUnitID:completionHandler" withError:_error];

            [strongSelf eventInterstitial:@"load_failed" params:@{
                @"error": [strongSelf getGADAdErrorParams:_error],
                @"error_code": @(_error.code)
            }];

            [strongSelf retryLoadAd];

            return;
        }

        if (_interstitialAd == nil) {
            return;
        }

        _interstitialAd.fullScreenContentDelegate = strongSelf;
        strongSelf.m_interstitialAd = _interstitialAd;

        [strongSelf log:@"loadWithAdUnitID:completionHandler" withParams:[strongSelf getGADResponseInfoParams:_interstitialAd.responseInfo]];

        [strongSelf eventInterstitial:@"loaded" params:@{
            @"response": [strongSelf getGADResponseInfoParams:_interstitialAd.responseInfo]
        }];

        strongSelf.m_requestAttempt = 0;
    }];
}

#pragma mark - GADFullScreenContentDelegate

- (void)ad:(id<GADFullScreenPresentingAd>)_ad didRecordPaidEventWithAdValue:(GADAdValue *)_adValue {
    GADInterstitialAd * interstitialAd = (GADInterstitialAd *)_ad;
    GADResponseInfo * responseInfo = interstitialAd.responseInfo;

    [self log:@"ad:didRecordPaidEventWithAdValue" withParams:@{
        @"value": _adValue.value,
        @"currencyCode": _adValue.currencyCode
    }];

    NSString * placement = self.m_placement;
    [self eventRevenue:_adValue responseInfo:responseInfo placement:placement format:@"ADFORMAT_INTERSTITIAL"];

    id<iOSAdvertisementCallbackInterface> callback = [[iOSAdMobPlugin sharedInstance] getAdvertisementInterstitialCallback];

    if (callback == nil) {
        return;
    }

    NSDecimalNumber * value = _adValue.value;
    double revenue = value.doubleValue;
    [callback oniOSAdvertisementRevenuePaid:placement withRevenue:revenue];
}

- (void)adWillPresentFullScreenContent:(id<GADFullScreenPresentingAd>)_ad {
    [self log:@"adWillPresentFullScreenContent"];

    [self eventInterstitial:@"will_present" params:@{}];

    [self setAdFreeze:YES];
}

- (void)adWillDismissFullScreenContent:(id<GADFullScreenPresentingAd>)_ad {
    [self log:@"adWillDismissFullScreenContent"];

    [self eventInterstitial:@"will_dismiss" params:@{}];
}

- (void)ad:(id<GADFullScreenPresentingAd>)_ad didFailToPresentFullScreenContentWithError:(NSError *)_error {
    [self log:@"ad:didFailToPresentFullScreenContentWithError" withError:_error];

    [self eventInterstitial:@"present_failed" params:@{
        @"error": [self getGADAdErrorParams:_error],
        @"error_code": @(_error.code)
    }];

    [self setAdFreeze:NO];

    self.m_showing = NO;

    [self destroyInterstitialAd];

    id<iOSAdvertisementCallbackInterface> callback = [[iOSAdMobPlugin sharedInstance] getAdvertisementInterstitialCallback];

    if (callback != nil) {
        [callback oniOSAdvertisementShowFailed:self.m_placement withError:_error.code];
    }

    self.m_placement = nil;

    [self loadAd];
}

- (void)adDidDismissFullScreenContent:(id<GADFullScreenPresentingAd>)_ad {
    [self log:@"adDidDismissFullScreenContent"];

    [self eventInterstitial:@"dismissed" params:@{}];

    [self setAdFreeze:NO];

    self.m_showing = NO;

    [self destroyInterstitialAd];

    id<iOSAdvertisementCallbackInterface> callback = [[iOSAdMobPlugin sharedInstance] getAdvertisementInterstitialCallback];

    if (callback != nil) {
        [callback oniOSAdvertisementShowSuccess:self.m_placement];
    }

    self.m_placement = nil;

    [self loadAd];
}

- (void)adDidRecordImpression:(id<GADFullScreenPresentingAd>)_ad {
    [self log:@"adDidRecordImpression"];

    [self eventInterstitial:@"impression" params:@{}];
}

- (void)adDidRecordClick:(id<GADFullScreenPresentingAd>)_ad {
    [self log:@"adDidRecordClick"];

    [self eventInterstitial:@"clicked" params:@{}];
}

@end
