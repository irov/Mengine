#import "iOSAppLovinRewardedDelegate.h"

#include "Interface/PlatformServiceInterface.h"
#include "Interface/ApplicationInterface.h"
#include "Interface/SoundServiceInterface.h"

#include "Kernel/ConstStringHelper.h"

#import "Environment/Apple/AppleDetail.h"
#import "Environment/Apple/AppleString.h"

#import "Environment/iOS/iOSLog.h"
#import "Environment/iOS/iOSNetwork.h"

#import "iOSAppLovinPlugin.h"

@implementation iOSAppLovinRewardedDelegate

- (instancetype _Nullable) initWithAdUnitIdentifier:(NSString * _Nonnull)_adUnitId advertisement:(id<iOSAdvertisementInterface> _Nonnull)_advertisement {
    self = [super initWithAdUnitIdentifier:_adUnitId adFormat:MAAdFormat.rewarded advertisement:_advertisement];

    if (self == nil) {
        return nil;
    }

    MARewardedAd * rewardedAd;

    @try {
        rewardedAd = [MARewardedAd sharedWithAdUnitIdentifier:_adUnitId];
    } @catch (NSException * ex) {
        IOS_LOGGER_MESSAGE(@"[Error] iOSAppLovinRewardedDelegate invalid create MARewardedAd adUnitId: %@ exception: %@ [%@]"
            , _adUnitId
            , ex.reason
            , ex.name
        );

        return nil;
    }

    rewardedAd.delegate = self;
    rewardedAd.requestDelegate = self;
    rewardedAd.revenueDelegate = self;
    rewardedAd.expirationDelegate = self;
    rewardedAd.adReviewDelegate = self;

    self.m_rewardedAd = rewardedAd;

    self.m_showing = NO;

#if defined(MENGINE_PLUGIN_IOS_APPLOVIN_MEDIATION_AMAZON)
    self.m_amazonLoader = [[iOSAppLovinRewardedAmazonLoader alloc] initWithSlotId:amazonSlotId rewardedAd:self.m_rewardedAd];
#else
    [self loadAd];
#endif

    return self;
}

- (void) dealloc {
#if defined(MENGINE_PLUGIN_IOS_APPLOVIN_MEDIATION_AMAZON)
    if (self.m_amazonLoader != nil) {
        [self.m_amazonLoader release];
        self.m_amazonLoader = nil;
    }
#endif

    if (self.m_rewardedAd != nil) {
        self.m_rewardedAd.delegate = nil;
        self.m_rewardedAd.requestDelegate = nil;
        self.m_rewardedAd.revenueDelegate = nil;
        self.m_rewardedAd.expirationDelegate = nil;
        self.m_rewardedAd.adReviewDelegate = nil;

        self.m_rewardedAd = nil;
    }
}

- (void) eventRewarded:(NSString * _Nonnull) _eventName params:(NSDictionary<NSString *, id> * _Nullable) _params {
    [self event:[@"mng_applovin_rewarded_" stringByAppendingString:_eventName] params:_params];
}

- (BOOL) canOffer:(NSString * _Nonnull)_placement {
    if (self.m_rewardedAd == nil) {
        return NO;
    }

    BOOL ready = [self.m_rewardedAd isReady];

    [self log:@"canOffer" withParams:@{@"placement":_placement, @"ready":@(ready)}];

    [self eventRewarded:@"offer" params:@{
        @"placement": _placement,
        @"ready": @(ready)
    }];

    return ready;
}

- (BOOL) canYouShow:(NSString * _Nonnull)_placement {
    if (self.m_rewardedAd == nil) {
        return NO;
    }

    BOOL ready = [self.m_rewardedAd isReady];

    [self log:@"canYouShow" withParams:@{@"placement":_placement, @"ready":@(ready)}];

    if (ready == NO) {
        [self eventRewarded:@"show" params:@{
            @"placement": _placement,
            @"ready": @(NO)
        }];

        return NO;
    }

    return YES;
}

- (BOOL) show:(NSString * _Nonnull)_placement {
    if (self.m_rewardedAd == nil) {
        return NO;
    }

    BOOL ready = [self.m_rewardedAd isReady];

    [self log:@"show" withParams:@{@"placement":_placement, @"ready":@(ready)}];

    [self eventRewarded:@"show" params:@{
        @"placement": _placement,
        @"ready": @(ready)
    }];

    if (ready == NO) {
        return NO;
    }

    self.m_showing = YES;

    [self.m_rewardedAd showAdForPlacement:_placement];

    return YES;
}

- (BOOL) isShowing {
    return self.m_showing;
}

- (void) loadAd {
    if (self.m_rewardedAd == nil) {
        return;
    }

    [self increaseRequestId];

    [self log:@"loadAd"];

    [self eventRewarded:@"load" params:@{}];

    [self.m_rewardedAd loadAd];
}

#pragma mark - MAAdRequestDelegate

- (void)didStartAdRequestForAdUnitIdentifier:(NSString *)_adUnitIdentifier {
    [self log:@"didStartAdRequestForAdUnitIdentifier"];

    [self eventRewarded:@"request_started" params:@{}];
}


#pragma mark - MAAdDelegate

- (void) didLoadAd:(MAAd *)_ad {
    [self log:@"didLoadAd" withMAAd:_ad];

    [self eventRewarded:@"loaded" params:@{
        @"ad": [self getMAAdParams:_ad]
    }];

    self.m_requestAttempt = 0;
}

- (void) didFailToLoadAdForAdUnitIdentifier:(NSString *)_adUnitIdentifier withError:(MAError *)_error {
    [self log:@"didFailToLoadAdForAdUnitIdentifier" withMAError:_error];

    [self eventRewarded:@"load_failed" params:@{
        @"error": [self getMAErrorParams:_error],
        @"error_code": @(_error.code)
    }];

    [self retryLoadAd];
}

- (void) didDisplayAd:(MAAd *)_ad {
    [self log:@"didDisplayAd" withMAAd:_ad];

    [self eventRewarded:@"displayed" params:@{
        @"placement": _ad.placement,
        @"ad": [self getMAAdParams:_ad]
    }];

    [self setAdFreeze:YES];
}

- (void) didClickAd:(MAAd *)_ad {
    [self log:@"didClickAd" withMAAd:_ad];

    [self eventRewarded:@"clicked" params:@{
        @"placement": _ad.placement,
        @"ad": [self getMAAdParams:_ad]
    }];
}

- (void) didHideAd:(MAAd *)_ad {
    [self log:@"didHideAd" withMAAd:_ad];

    [self eventRewarded:@"hidden" params:@{
        @"placement": _ad.placement,
        @"ad": [self getMAAdParams:_ad]
    }];

    [self setAdFreeze:NO];

    self.m_showing = NO;

    id<iOSAdvertisementCallbackInterface> callback = [[iOSAppLovinPlugin sharedInstance] getAdvertisementRewardedCallback];

    if (callback != nil) {
        [callback oniOSAdvertisementShowSuccess:_ad.placement];
    }

    [self loadAd];
}

- (void) didFailToDisplayAd:(MAAd *)_ad withError:(MAError *)_error {
    [self log:@"didFailToDisplayAd" withMAAd:_ad withMAError:_error];

    [self eventRewarded:@"display_failed" params:@{
        @"placement": _ad.placement,
        @"error": [self getMAErrorParams:_error],
        @"error_code": @(_error.code),
        @"ad": [self getMAAdParams:_ad]
    }];

    [self setAdFreeze:NO];

    self.m_showing = NO;

    id<iOSAdvertisementCallbackInterface> callback = [[iOSAppLovinPlugin sharedInstance] getAdvertisementRewardedCallback];

    if (callback != nil) {
        [callback oniOSAdvertisementShowFailed:_ad.placement withError:_error.code];
    }

    [self loadAd];
}

#pragma mark - MARewardedAdDelegate

- (void) didStartRewardedVideoForAd:(MAAd *)_ad {
    [self log:@"didStartRewardedVideoForAd" withMAAd:_ad];
}

- (void) didCompleteRewardedVideoForAd:(MAAd *)_ad {
    [self log:@"didCompleteRewardedVideoForAd" withMAAd:_ad];
}

- (void) didRewardUserForAd:(MAAd *)_ad withReward:(MAReward *)_reward {
    [self log:@"didRewardUserForAd" withMAAd:_ad withMAReward:_reward];

    [self eventRewarded:@"reward_user" params:@{
        @"placement": _ad.placement,
        @"label": _reward.label,
        @"amount": @(_reward.amount),
        @"ad": [self getMAAdParams:_ad]
    }];

    [self.m_advertisement onAdUserRewarded:_ad.placement];

    id<iOSAdvertisementCallbackInterface> callback = [[iOSAppLovinPlugin sharedInstance] getAdvertisementRewardedCallback];

    if (callback != nil) {
        [callback oniOSAdvertisementUserRewarded:_ad.placement withLabel:_reward.label withAmount:_reward.amount];
    }
}

#pragma mark - MAAdRevenueDelegate

- (void)didPayRevenueForAd:(MAAd *)_ad {
    [self log:@"didPayRevenueForAd" withMAAd:_ad];

    [self eventRevenue:_ad];

    id<iOSAdvertisementCallbackInterface> callback = [[iOSAppLovinPlugin sharedInstance] getAdvertisementRewardedCallback];

    if (callback != nil) {
        [callback oniOSAdvertisementRevenuePaid:_ad.placement withRevenue:_ad.revenue];
    }
}

#pragma mark - MAAdExpirationDelegate

- (void)didReloadExpiredAd:(MAAd *)_expiredAd withNewAd:(MAAd *)_newAd {
    [self log:@"didReloadExpiredAd" withMAAd:_expiredAd];

    [self eventRewarded:@"expired" params:@{
        @"placement": _expiredAd.placement,
        @"ad": [self getMAAdParams:_expiredAd],
        @"new_ad": [self getMAAdParams:_newAd]
    }];
}

#pragma mark - MAAdReviewDelegate

- (void)didGenerateCreativeIdentifier:(NSString *)_creativeIdentifier forAd:(MAAd *)_ad {
    //ToDo
}

@end
