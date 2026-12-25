#import "iOSAppLovinInterstitialDelegate.h"

#include "Interface/PlatformServiceInterface.h"
#include "Interface/ApplicationInterface.h"
#include "Interface/SoundServiceInterface.h"

#include "Kernel/ConstStringHelper.h"

#import "Environment/Apple/AppleDetail.h"
#import "Environment/Apple/AppleString.h"

#import "Environment/iOS/iOSLog.h"

#import "iOSAppLovinPlugin.h"

@implementation iOSAppLovinInterstitialDelegate

- (instancetype _Nullable) initWithAdUnitIdentifier:(NSString * _Nonnull)_adUnitId advertisement:(id<iOSAdvertisementInterface> _Nonnull)_advertisement {
    self = [super initWithAdUnitIdentifier:_adUnitId adFormat:MAAdFormat.interstitial advertisement:_advertisement];

    if (self == nil) {
        return nil;
    }

    MAInterstitialAd * interstitialAd;

    @try {
        interstitialAd = [[MAInterstitialAd alloc] initWithAdUnitIdentifier:_adUnitId];
    } @catch (NSException * ex) {
        IOS_LOGGER_MESSAGE(@"[Error] iOSAppLovinInterstitialDelegate invalid create MAInterstitialAd adUnitId: %@ exception: %@ [%@]"
            , _adUnitId
            , ex.reason
            , ex.name
        );

        return nil;
    }

    interstitialAd.delegate = self;
    interstitialAd.requestDelegate = self;
    interstitialAd.revenueDelegate = self;
    interstitialAd.expirationDelegate = self;
    interstitialAd.adReviewDelegate = self;

    self.m_interstitialAd = interstitialAd;

    self.m_showing = NO;

#if defined(MENGINE_PLUGIN_IOS_APPLOVIN_MEDIATION_AMAZON)
    self.m_amazonLoader = [[iOSAppLovinInterstitialAmazonLoader alloc] initWithSlotId:amazonSlotId interstitialAd:self.m_interstitialAd];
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

    if (self.m_interstitialAd != nil) {
        self.m_interstitialAd.delegate = nil;
        self.m_interstitialAd.requestDelegate = nil;
        self.m_interstitialAd.revenueDelegate = nil;
        self.m_interstitialAd.expirationDelegate = nil;
        self.m_interstitialAd.adReviewDelegate = nil;

        self.m_interstitialAd = nil;
    }
}

- (void) eventInterstitial:(NSString * _Nonnull) _eventName params:(NSDictionary<NSString *, id> * _Nullable) _params {
    [self event:[@"mng_applovin_interstitial_" stringByAppendingString:_eventName] params:_params];
}

- (BOOL) canYouShow:(NSString * _Nonnull)_placement {
    if (self.m_interstitialAd == nil) {
        return NO;
    }

    BOOL ready = [self.m_interstitialAd isReady];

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
    if (self.m_interstitialAd == nil) {
        return NO;
    }

    BOOL ready = [self.m_interstitialAd isReady];

    [self log:@"show" withParams:@{@"placement":_placement, @"ready":@(ready)}];

    [self eventInterstitial:@"show" params:@{
        @"placement": _placement,
        @"ready": @(ready)
    }];

    if (ready == NO) {
        return NO;
    }

    self.m_showing = YES;

    [self.m_interstitialAd showAdForPlacement:_placement];

    return YES;
}

- (BOOL) isShowing {
    return self.m_showing;
}

- (void) loadAd {
    if (self.m_interstitialAd == nil) {
        return;
    }

    [self increaseRequestId];

    [self log:@"loadAd"];

    [self eventInterstitial:@"load" params:@{}];

    [self.m_interstitialAd loadAd];
}

#pragma mark - MAAdRequestDelegate

- (void) didStartAdRequestForAdUnitIdentifier:(NSString *)_adUnitIdentifier {
    [self log:@"didStartAdRequestForAdUnitIdentifier"];

    [self eventInterstitial:@"request_started" params:@{}];
}

#pragma mark - MAAdDelegate Protocol

- (void) didLoadAd:(MAAd *)_ad {
    [self log:@"didLoadAd" withMAAd:_ad];

    [self eventInterstitial:@"loaded" params:@{
        @"ad": [self getMAAdParams:_ad]
    }];

    self.m_requestAttempt = 0;
}

- (void) didFailToLoadAdForAdUnitIdentifier:(NSString *)_adUnitIdentifier withError:(MAError *)_error {
    [self log:@"didFailToLoadAdForAdUnitIdentifier" withMAError:_error];

    [self eventInterstitial:@"load_failed" params:@{
        @"error": [self getMAErrorParams:_error],
        @"error_code": @(_error.code)
    }];

    [self retryLoadAd];
}

- (void) didDisplayAd:(MAAd *)_ad {
    [self log:@"didDisplayAd" withMAAd:_ad];

    [self eventInterstitial:@"displayed" params:@{
        @"placement": _ad.placement,
        @"ad": [self getMAAdParams:_ad]
    }];

    [self setAdFreeze:YES];
}

- (void) didClickAd:(MAAd *)_ad {
    [self log:@"didClickAd" withMAAd:_ad];

    [self eventInterstitial:@"clicked" params:@{
        @"placement": _ad.placement,
        @"ad": [self getMAAdParams:_ad]
    }];
}

- (void) didHideAd:(MAAd *)_ad {
    [self log:@"didHideAd" withMAAd:_ad];

    [self eventInterstitial:@"hidden" params:@{
        @"placement": _ad.placement,
        @"ad": [self getMAAdParams:_ad]
    }];

    [self setAdFreeze:NO];

    self.m_showing = NO;

    id<iOSAdvertisementCallbackInterface> callback = [[iOSAppLovinPlugin sharedInstance] getAdvertisementInterstitialCallback];

    if (callback != nil) {
        [callback oniOSAdvertisementShowSuccess:_ad.placement];
    }

    [self loadAd];
}

- (void) didFailToDisplayAd:(MAAd *)_ad withError:(MAError *)_error {
    [self log:@"didFailToDisplayAd" withMAAd:_ad withMAError:_error];

    [self eventInterstitial:@"display_failed" params:@{
        @"placement": _ad.placement,
        @"error": [self getMAErrorParams:_error],
        @"error_code": @(_error.code),
        @"ad": [self getMAAdParams:_ad]
    }];

    [self setAdFreeze:NO];

    self.m_showing = NO;

    id<iOSAdvertisementCallbackInterface> callback = [[iOSAppLovinPlugin sharedInstance] getAdvertisementInterstitialCallback];

    if (callback != nil) {
        [callback oniOSAdvertisementShowFailed:_ad.placement withError:_error.code];
    }

    [self loadAd];
}

#pragma mark - MAAdRevenueDelegate

- (void)didPayRevenueForAd:(MAAd *) _ad {
    [self log:@"didPayRevenueForAd" withMAAd:_ad];

    [self eventRevenue:_ad];

    id<iOSAdvertisementCallbackInterface> callback = [[iOSAppLovinPlugin sharedInstance] getAdvertisementInterstitialCallback];

    if (callback != nil) {
        [callback oniOSAdvertisementRevenuePaid:_ad.placement withRevenue:_ad.revenue];
    }
}

#pragma mark - MAAdExpirationDelegate

- (void)didReloadExpiredAd:(MAAd *)_expiredAd withNewAd:(MAAd *)_newAd {
    [self log:@"didReloadExpiredAd" withMAAd:_expiredAd];

    [self eventInterstitial:@"expired" params:@{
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
