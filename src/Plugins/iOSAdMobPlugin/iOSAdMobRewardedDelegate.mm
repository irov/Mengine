#import "iOSAdMobRewardedDelegate.h"

#include "Interface/PlatformServiceInterface.h"
#include "Interface/ApplicationInterface.h"
#include "Interface/SoundServiceInterface.h"

#include "Kernel/ConstStringHelper.h"

#import "Environment/Apple/AppleDetail.h"
#import "Environment/Apple/AppleString.h"

#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSLog.h"
#import "Environment/iOS/iOSNetwork.h"

#import "iOSAdMobPlugin.h"

@implementation iOSAdMobRewardedDelegate

- (instancetype _Nullable) initWithAdUnitIdentifier:(NSString * _Nonnull)_adUnitId advertisement:(id<iOSAdvertisementInterface> _Nonnull)_advertisement {
    self = [super initWithAdUnitIdentifier:_adUnitId adFormat:@"rewarded" advertisement:_advertisement];

    if (self == nil) {
        return nil;
    }

    self.m_rewardedAd = nil;

    self.m_showing = NO;

    [self loadAd];

    return self;
}

- (void) dealloc {
    [self destroyRewardedAd];
}

- (void) destroyRewardedAd {
    if (self.m_rewardedAd != nil) {
        self.m_rewardedAd.fullScreenContentDelegate = nil;

        self.m_rewardedAd = nil;
    }
}

- (void) eventRewarded:(NSString * _Nonnull) _eventName params:(NSDictionary<NSString *, id> * _Nullable) _params {
    [self event:[@"mng_admob_rewarded_" stringByAppendingString:_eventName] params:_params];
}

- (BOOL) canOffer:(NSString * _Nonnull)_placement {
    BOOL ready = (self.m_rewardedAd != nil);

    [self log:@"canOffer" withParams:@{@"placement":_placement, @"ready":@(ready)}];

    [self eventRewarded:@"offer" params:@{
        @"placement": _placement,
        @"ready": @(ready)
    }];

    return ready;
}

- (BOOL) canYouShow:(NSString * _Nonnull)_placement {
    BOOL ready = (self.m_rewardedAd != nil);

    [self log:@"canYouShow" withParams:@{@"placement":_placement, @"ready":@(ready)}];

    if (ready == NO) {
        [self eventRewarded:@"show" params:@{
            @"placement": _placement,
            @"ready": @(NO)
        }];

        return NO;
    }

    if ([[iOSNetwork sharedInstance] isNetworkAvailable] == NO) {
        return NO;
    }

    return YES;
}

- (BOOL) show:(NSString * _Nonnull)_placement {
    BOOL ready = (self.m_rewardedAd != nil);

    [self log:@"show" withParams:@{@"placement":_placement, @"ready":@(ready)}];

    [self eventRewarded:@"show" params:@{
        @"placement": _placement,
        @"ready": @(ready)
    }];

    if (ready == NO) {
        return NO;
    }

    self.m_placement = _placement;

    self.m_showing = YES;

    UIViewController * viewController = [iOSDetail getRootViewController];

    __weak GADRewardedAd * weakAd = self.m_rewardedAd;
    __weak iOSAdMobRewardedDelegate * weakSelf = self;

    [self.m_rewardedAd presentFromRootViewController:viewController
                             userDidEarnRewardHandler:^{
        __strong iOSAdMobRewardedDelegate * strongSelf = weakSelf;

        if (strongSelf == nil) {
            return;
        }

        if (strongSelf.m_showing == NO) {
            return;
        }

        if (strongSelf.m_rewardedAd != weakAd) {
            return;
        }

        GADAdReward * reward = strongSelf.m_rewardedAd.adReward;

        [strongSelf log:@"userDidEarnReward"];

        [strongSelf eventRewarded:@"rewarded" params:@{
            @"placement": _placement,
            @"label": reward.type != nil ? reward.type : @"",
            @"amount": @(reward.amount.doubleValue)
        }];

        [strongSelf.m_advertisement onAdUserRewarded:_placement];

        id<iOSAdvertisementCallbackInterface> callback = [[iOSAdMobPlugin sharedInstance] getAdvertisementRewardedCallback];

        if (callback != nil) {
            NSString * label = reward.type != nil ? reward.type : @"";
            NSInteger amount = (NSInteger)reward.amount.doubleValue;
            [callback oniOSAdvertisementUserRewarded:_placement withLabel:label withAmount:amount];
        }
    }];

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

    [self eventRewarded:@"load" params:@{}];

    GADRequest * request = [self createAdRequest];

    __weak iOSAdMobRewardedDelegate * weakSelf = self;

    [GADRewardedAd loadWithAdUnitID:self.m_adUnitId
                             request:request
                   completionHandler:^(GADRewardedAd * _Nullable _rewardedAd, NSError * _Nullable _error) {
        __strong iOSAdMobRewardedDelegate * strongSelf = weakSelf;

        if (strongSelf == nil) {
            return;
        }

        if (_error != nil) {
            [strongSelf log:@"loadWithAdUnitID:completionHandler" withError:_error];

            [strongSelf eventRewarded:@"load_failed" params:@{
                @"error": [strongSelf getGADAdErrorParams:_error],
                @"error_code": @(_error.code)
            }];

            [strongSelf retryLoadAd];

            return;
        }

        if (_rewardedAd == nil) {
            return;
        }

        _rewardedAd.fullScreenContentDelegate = strongSelf;
        strongSelf.m_rewardedAd = _rewardedAd;

        [strongSelf log:@"loadWithAdUnitID:completionHandler" withParams:[strongSelf getGADResponseInfoParams:_rewardedAd.responseInfo]];

        [strongSelf eventRewarded:@"loaded" params:@{
            @"response": [strongSelf getGADResponseInfoParams:_rewardedAd.responseInfo]
        }];

        strongSelf.m_requestAttempt = 0;
    }];
}

#pragma mark - GADFullScreenContentDelegate

- (void)ad:(id<GADFullScreenPresentingAd>)_ad didRecordPaidEventWithAdValue:(GADAdValue *)_adValue {
    GADRewardedAd * rewardedAd = (GADRewardedAd *)_ad;
    GADResponseInfo * responseInfo = rewardedAd.responseInfo;

    [self log:@"ad:didRecordPaidEventWithAdValue" withParams:@{
        @"value": _adValue.value,
        @"currencyCode": _adValue.currencyCode
    }];

    NSString * placement = self.m_placement;
    [self eventRevenue:_adValue responseInfo:responseInfo placement:placement format:@"ADFORMAT_REWARDED"];

    id<iOSAdvertisementCallbackInterface> callback = [[iOSAdMobPlugin sharedInstance] getAdvertisementRewardedCallback];

    if (callback == nil) {
        return;
    }

    NSDecimalNumber * value = _adValue.value;
    double revenue = value.doubleValue;
    [callback oniOSAdvertisementRevenuePaid:placement withRevenue:revenue];
}

- (void)adWillPresentFullScreenContent:(id<GADFullScreenPresentingAd>)_ad {
    [self log:@"adWillPresentFullScreenContent"];

    [self eventRewarded:@"will_present" params:@{}];

    [self setAdFreeze:YES];
}

- (void)adWillDismissFullScreenContent:(id<GADFullScreenPresentingAd>)_ad {
    [self log:@"adWillDismissFullScreenContent"];

    [self eventRewarded:@"will_dismiss" params:@{}];
}

- (void)ad:(id<GADFullScreenPresentingAd>)_ad didFailToPresentFullScreenContentWithError:(NSError *)_error {
    [self log:@"ad:didFailToPresentFullScreenContentWithError" withError:_error];

    [self eventRewarded:@"present_failed" params:@{
        @"error": [self getGADAdErrorParams:_error],
        @"error_code": @(_error.code)
    }];

    [self setAdFreeze:NO];

    [self destroyRewardedAd];

    self.m_showing = NO;

    id<iOSAdvertisementCallbackInterface> callback = [[iOSAdMobPlugin sharedInstance] getAdvertisementRewardedCallback];

    if (callback != nil) {
        [callback oniOSAdvertisementShowFailed:self.m_placement withError:_error.code];
    }

    self.m_placement = nil;

    [self loadAd];
}

- (void)adDidDismissFullScreenContent:(id<GADFullScreenPresentingAd>)_ad {
    [self log:@"adDidDismissFullScreenContent"];

    [self eventRewarded:@"dismissed" params:@{}];

    [self setAdFreeze:NO];

    [self destroyRewardedAd];

    self.m_showing = NO;

    id<iOSAdvertisementCallbackInterface> callback = [[iOSAdMobPlugin sharedInstance] getAdvertisementRewardedCallback];

    if (callback != nil) {
        [callback oniOSAdvertisementShowSuccess:self.m_placement];
    }

    self.m_placement = nil;

    [self loadAd];
}

- (void)adDidRecordImpression:(id<GADFullScreenPresentingAd>)_ad {
    [self log:@"adDidRecordImpression"];

    [self eventRewarded:@"impression" params:@{}];
}

- (void)adDidRecordClick:(id<GADFullScreenPresentingAd>)_ad {
    [self log:@"adDidRecordClick"];

    [self eventRewarded:@"clicked" params:@{}];
}

@end
