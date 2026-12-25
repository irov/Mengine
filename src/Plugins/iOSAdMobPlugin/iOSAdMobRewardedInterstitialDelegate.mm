#import "iOSAdMobRewardedInterstitialDelegate.h"

#import "Environment/Apple/AppleDetail.h"

#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSNetwork.h"

@implementation iOSAdMobRewardedInterstitialDelegate

- (instancetype)initWithAdUnitIdentifier:(NSString *)_adUnitId advertisement:(id<iOSAdvertisementInterface>)_advertisement {
    self = [super initWithAdUnitIdentifier:_adUnitId adFormat:@"rewarded_interstitial" advertisement:_advertisement];

    if (self == nil) {
        return nil;
    }

    self.m_loading = NO;
    self.m_showing = NO;
    self.m_rewarded = NO;
    self.m_loadedTimestamp = 0.0;

    [self loadAd];

    return self;
}

- (void)dealloc {
    self.m_ad.fullScreenContentDelegate = nil;
}

- (void)eventRewardedInterstitial:(NSString *)_name params:(NSDictionary *)_params {
    NSString * eventName = [@"mng_admob_rewarded_interstitial_" stringByAppendingString:_name];
    [self event:eventName params:_params];
}

- (BOOL)canYouShow:(NSString *)_placement {
    if (self.m_showing == NO) {
        if (self.m_ad != nil) {
            NSTimeInterval now = [AppleDetail getSystemUptime];

            if (now - self.m_loadedTimestamp >= 3600.0) {
                [self log:@"rewardedInterstitial.expired"];
                self.m_ad.fullScreenContentDelegate = nil;
                self.m_ad = nil;

                [self loadAd];
            }
        }
    }

    BOOL ready = NO;

    if (self.m_ad != nil) {
        if (self.m_showing == NO) {
            ready = [[iOSNetwork sharedInstance] isNetworkAvailable];
        }
    }

    [self log:@"rewardedInterstitial.canYouShow" withParams:@{@"placement":_placement, @"ready":@(ready), @"loading":@(self.m_loading)}];

    return ready;
}

- (BOOL)show:(NSString *)_placement {
    if ([self canYouShow:_placement] == NO) {
        return NO;
    }

    UIViewController * viewController = [iOSDetail getRootViewController];

    if (viewController == nil) {
        [self log:@"rewardedInterstitial.rootViewControllerMissing"];
        return NO;
    }

    self.m_placement = _placement;
    self.m_showing = YES;
    self.m_rewarded = NO;

    GADAdReward * reward = self.m_ad.adReward;
    __weak GADRewardedInterstitialAd * weakAd = self.m_ad;
    __weak iOSAdMobRewardedInterstitialDelegate * weakSelf = self;

    [self log:@"rewardedInterstitial.show" withParams:@{@"placement":_placement}];

    [self.m_ad presentFromRootViewController:viewController userDidEarnRewardHandler:^{
        iOSAdMobRewardedInterstitialDelegate * strongSelf = weakSelf;

        if (strongSelf == nil) {
            return;
        }

        if (strongSelf.m_showing == NO) {
            return;
        }

        if (strongSelf.m_ad != weakAd) {
            return;
        }

        if (strongSelf.m_rewarded == YES) {
            return;
        }

        strongSelf.m_rewarded = YES;

        [strongSelf log:@"rewardedInterstitial.userDidEarnReward"];
        [strongSelf eventRewardedInterstitial:@"rewarded" params:@{@"placement":_placement}];

        [strongSelf.m_advertisement onAdUserRewarded:_placement];

        id<iOSAdvertisementCallbackInterface> callback = [strongSelf.m_advertisement getRewardedCallback];
        [callback oniOSAdvertisementUserRewarded:_placement withLabel:reward.type != nil ? reward.type : @"" withAmount:reward.amount.integerValue];
    }];

    return YES;
}

- (BOOL)isShowing {
    return self.m_showing;
}

- (void) requestAd {
    if (self.m_loading == YES) {
        return;
    }

    if (self.m_showing == YES) {
        return;
    }

    if (self.m_ad != nil) {
        return;
    }

    self.m_loading = YES;

    [self increaseRequestId];
    [self log:@"rewardedInterstitial.load"];
    [self eventRewardedInterstitial:@"load" params:@{}];

    GADRequest * request = [self createAdRequest];

    __weak iOSAdMobRewardedInterstitialDelegate * weakSelf = self;

    [GADRewardedInterstitialAd loadWithAdUnitID:self.m_adUnitId request:request
        completionHandler:^(GADRewardedInterstitialAd * _ad, NSError * _error) {
        iOSAdMobRewardedInterstitialDelegate * strongSelf = weakSelf;

        if (strongSelf == nil) {
            return;
        }

        strongSelf.m_loading = NO;

        if (_error != nil) {
            [strongSelf log:@"rewardedInterstitial.loadFailed" withError:_error];
            NSDictionary * errorParams = [strongSelf getGADAdErrorParams:_error];
            [strongSelf eventRewardedInterstitial:@"load_failed" params:@{@"error":errorParams, @"domain":_error.domain}];

            [strongSelf retryLoadAd];
            return;
        }

        if (_ad == nil) {
            [strongSelf log:@"rewardedInterstitial.loadEmpty"];

            [strongSelf retryLoadAd];
            return;
        }

        strongSelf.m_ad = _ad;
        strongSelf.m_loadedTimestamp = [AppleDetail getSystemUptime];
        strongSelf.m_requestAttempt = 0;
        _ad.fullScreenContentDelegate = strongSelf;

        GADResponseInfo * responseInfo = _ad.responseInfo;
        NSDictionary * responseParams = [strongSelf getGADResponseInfoParams:responseInfo];
        [strongSelf log:@"rewardedInterstitial.loaded" withParams:responseParams];
        [strongSelf eventRewardedInterstitial:@"loaded" params:@{}];
    }];
}

- (void)finishAdWithError:(NSError *)_error {
    NSString * placement = self.m_placement;

    [self setAdFreeze:NO];

    self.m_ad.fullScreenContentDelegate = nil;
    self.m_ad = nil;
    self.m_placement = nil;
    self.m_showing = NO;

    id<iOSAdvertisementCallbackInterface> callback = [self.m_advertisement getRewardedCallback];

    if (_error != nil) {
        [callback oniOSAdvertisementShowFailed:placement withError:_error.code];
    } else {
        [callback oniOSAdvertisementShowSuccess:placement];
    }

    [self loadAd];
}

#pragma mark - GADFullScreenContentDelegate

- (void)ad:(id<GADFullScreenPresentingAd>)_ad didRecordPaidEventWithAdValue:(GADAdValue *)_adValue {
    if (self.m_showing == NO) {
        return;
    }

    GADRewardedInterstitialAd * rewardedInterstitialAd = (GADRewardedInterstitialAd *)_ad;
    GADResponseInfo * responseInfo = rewardedInterstitialAd.responseInfo;
    NSString * placement = self.m_placement;
    [self eventRevenue:_adValue responseInfo:responseInfo placement:placement format:@"ADFORMAT_REWARDED_INTERSTITIAL"];

    id<iOSAdvertisementInterface> advertisement = self.m_advertisement;
    id<iOSAdvertisementCallbackInterface> callback = [advertisement getRewardedCallback];

    if (callback == nil) {
        return;
    }

    NSDecimalNumber * value = _adValue.value;
    double revenue = value.doubleValue;
    [callback oniOSAdvertisementRevenuePaid:placement withRevenue:revenue];
}

- (void)adWillPresentFullScreenContent:(id<GADFullScreenPresentingAd>)_ad {
    [self log:@"rewardedInterstitial.willPresent"];
    [self setAdFreeze:YES];
}

- (void)ad:(id<GADFullScreenPresentingAd>)_ad didFailToPresentFullScreenContentWithError:(NSError *)_error {
    [self log:@"rewardedInterstitial.presentFailed" withError:_error];
    [self finishAdWithError:_error];
}

- (void)adDidDismissFullScreenContent:(id<GADFullScreenPresentingAd>)_ad {
    [self log:@"rewardedInterstitial.dismissed"];
    [self finishAdWithError:nil];
}

- (void)adDidRecordImpression:(id<GADFullScreenPresentingAd>)_ad {
    [self eventRewardedInterstitial:@"impression" params:@{}];
}

- (void)adDidRecordClick:(id<GADFullScreenPresentingAd>)_ad {
    [self eventRewardedInterstitial:@"clicked" params:@{}];
}

@end
