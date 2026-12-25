#import "iOSAdMobBannerDelegate.h"

#import "Environment/Apple/AppleDetail.h"
#import "Environment/Apple/AppleBundle.h"
#import "Environment/Apple/AppleString.h"

#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSLog.h"

#import "iOSAdMobPlugin.h"

@implementation iOSAdMobBannerDelegate

- (instancetype _Nullable) initWithAdUnitIdentifier:(NSString * _Nonnull)_adUnitId
                                      advertisement:(id<iOSAdvertisementInterface> _Nonnull)_advertisement
                                          placement:(NSString * _Nonnull)_placement
                                             anchor:(EiOSAdvertisementBannerAnchor)_anchor
                                           adaptive:(BOOL)_adaptive {
    self = [super initWithAdUnitIdentifier:_adUnitId adFormat:@"banner" advertisement:_advertisement];

    if (self == nil) {
        return nil;
    }

    self.m_bannerAdaptive = _adaptive;
    self.m_bannerLoaded = NO;
    self.m_bannerShowRequested = NO;
    self.m_placement = _placement;

    GADAdSize adSize;
    if (self.m_bannerAdaptive == YES) {
        CGFloat screen_width = CGRectGetWidth(UIScreen.mainScreen.bounds);
        adSize = GADLargeAnchoredAdaptiveBannerAdSizeWithWidth(screen_width);
    } else {
        BOOL isPad = UIDevice.currentDevice.userInterfaceIdiom == UIUserInterfaceIdiomPad;

        if (isPad == YES) {
            adSize = GADAdSizeLeaderboard;
        } else {
            adSize = GADAdSizeBanner;
        }
    }

    GADBannerView * bannerView;

    @try {
        bannerView = [[GADBannerView alloc] initWithAdSize:adSize];
        bannerView.adUnitID = _adUnitId;
    } @catch (NSException * ex) {
        IOS_LOGGER_ERROR(@"[Error] iOSAdMobBannerDelegate invalid create GADBannerView adUnitId: %@ exception: %@ [%@]"
            , _adUnitId
            , ex.reason
            , ex.name
        );

        return nil;
    }

    UIViewController * viewController = [iOSDetail getRootViewController];

    if (viewController == nil) {
        IOS_LOGGER_ERROR(@"[Error] iOSAdMobBannerDelegate invalid root view controller for adUnitId: %@", _adUnitId);

        return nil;
    }

    if (viewController.view == nil) {
        IOS_LOGGER_ERROR(@"[Error] iOSAdMobBannerDelegate invalid root view controller for adUnitId: %@", _adUnitId);

        return nil;
    }

    bannerView.delegate = self;
    bannerView.adSizeDelegate = self;

    UIView * gameView = viewController.view;
    UILayoutGuide * safeArea = gameView.safeAreaLayoutGuide;

    bannerView.translatesAutoresizingMaskIntoConstraints = NO;
    bannerView.backgroundColor = UIColor.clearColor;
    bannerView.hidden = YES;

    [gameView addSubview:bannerView];

    NSLayoutConstraint * edgeConstraint;

    switch (_anchor) {
    case IOS_ADVERTISEMENT_BANNER_ANCHOR_BOTTOM:
        edgeConstraint = [bannerView.bottomAnchor constraintEqualToAnchor:safeArea.bottomAnchor];
        break;
    case IOS_ADVERTISEMENT_BANNER_ANCHOR_TOP:
        edgeConstraint = [bannerView.topAnchor constraintEqualToAnchor:safeArea.topAnchor];
        break;
    }

    NSLayoutConstraint * centerConstraint = [bannerView.centerXAnchor constraintEqualToAnchor:gameView.centerXAnchor];
    [NSLayoutConstraint activateConstraints:@[centerConstraint, edgeConstraint]];

    self.m_bannerView = bannerView;

    [self loadAd];

    return self;
}

- (void) dealloc {
    if (self.m_bannerView != nil) {
        self.m_bannerView.delegate = nil;
        self.m_bannerView.adSizeDelegate = nil;

        [self.m_bannerView removeFromSuperview];
        self.m_bannerView = nil;
    }
}

- (void) eventBanner:(NSString * _Nonnull) _eventName params:(NSDictionary<NSString *, id> * _Nullable) _params {
    [self event:[@"mng_admob_banner_" stringByAppendingString:_eventName] params:_params];
}

- (BOOL) shouldShowBanner {
    if (self.m_bannerShowRequested == NO) {
        return NO;
    }

    if (self.m_bannerLoaded == NO) {
        return NO;
    }

    if ([self canRequestAds] == NO) {
        return NO;
    }

    return YES;
}

- (void) updateVisible {
    self.m_bannerView.hidden = [self shouldShowBanner] == NO;
}

- (void) onConsentChanged {
    [super onConsentChanged];

    [self updateVisible];
}

- (void) show {
    [self log:@"show" withParams:@{@"loaded": @(self.m_bannerLoaded)}];
    self.m_bannerShowRequested = YES;
    [self updateVisible];
}

- (void) hide {
    [self log:@"hide"];
    self.m_bannerShowRequested = NO;
    [self updateVisible];
}

- (void) requestAd {
    if (self.m_bannerView == nil) {
        return;
    }

    [self increaseRequestId];

    [self log:@"loadAd"];

    [self eventBanner:@"load" params:@{}];

    UIViewController * viewController = [iOSDetail getRootViewController];

    if (viewController == nil) {
        IOS_LOGGER_ERROR(@"[Error] iOSAdMobBannerDelegate invalid root view controller in loadAd for adUnitId: %@", self.m_adUnitId);

        return;
    }

    self.m_bannerView.rootViewController = viewController;

    GADRequest * request = [self createAdRequest];
    [self.m_bannerView loadRequest:request];
}

- (CGSize) getSize {
    if (self.m_bannerView == nil) {
        return CGSizeZero;
    }

    return self.m_bannerView.adSize.size;
}

- (CGRect) getRect {
    if (self.m_bannerView == nil) {
        return CGRectZero;
    }

    CGRect frame = self.m_bannerView.frame;

    return frame;
}

- (CGFloat) getHeightPx {
    CGSize banner_size = [self getSize];

    CGFloat banner_scale = UIScreen.mainScreen.scale;

    return banner_size.height * banner_scale;
}

- (CGFloat) getWidthPx {
    CGSize banner_size = [self getSize];

    CGFloat banner_scale = UIScreen.mainScreen.scale;

    return banner_size.width * banner_scale;
}

#pragma mark - GADBannerViewDelegate

- (void)bannerViewDidReceiveAd:(GADBannerView *)_bannerView {
    self.m_bannerLoaded = YES;
    [self updateVisible];

    NSDictionary<NSString *, id> * responseParams = [self getGADResponseInfoParams:_bannerView.responseInfo];

    [self log:@"bannerViewDidReceiveAd" withParams:responseParams];

    [self eventBanner:@"loaded" params:@{
        @"response": responseParams
    }];

    self.m_requestAttempt = 0;
}

- (void)bannerView:(GADBannerView *)_bannerView didFailToReceiveAdWithError:(NSError *)_error {
    self.m_bannerLoaded = NO;
    [self updateVisible];

    [self log:@"bannerView:didFailToReceiveAdWithError" withError:_error];

    [self eventBanner:@"load_failed" params:@{
        @"error": [self getGADAdErrorParams:_error],
        @"error_code": @(_error.code)
    }];

    IOS_LOGGER_WARNING(@"[AdMob] banner unavailable: adUnitId=%@ domain=%@ code=%ld reason=%@; retry scheduled"
        , self.m_adUnitId
        , _error.domain
        , (long)_error.code
        , _error.localizedDescription
    );

    [self retryLoadAd];
}

- (void)bannerView:(GADBannerView *)_bannerView didRecordPaidEventWithAdValue:(GADAdValue *)_adValue {
    [self log:@"bannerView:didRecordPaidEventWithAdValue" withParams:@{
        @"value": _adValue.value,
        @"currencyCode": _adValue.currencyCode
    }];

    GADResponseInfo * responseInfo = _bannerView.responseInfo;
    NSString * placement = self.m_placement;
    [self eventRevenue:_adValue responseInfo:responseInfo placement:placement format:@"ADFORMAT_BANNER"];

    id<iOSAdvertisementCallbackInterface> callback = [[iOSAdMobPlugin sharedInstance] getAdvertisementBannerCallback];

    if (callback == nil) {
        return;
    }

    NSDecimalNumber * value = _adValue.value;
    double revenue = value.doubleValue;
    [callback oniOSAdvertisementRevenuePaid:placement withRevenue:revenue];
}

- (void)bannerViewDidRecordImpression:(GADBannerView *)_bannerView {
    [self log:@"bannerViewDidRecordImpression"];

    [self eventBanner:@"impression" params:@{}];
}

- (void)bannerViewDidRecordClick:(GADBannerView *)_bannerView {
    [self log:@"bannerViewDidRecordClick"];

    [self eventBanner:@"clicked" params:@{}];
}

- (void)bannerViewWillPresentScreen:(GADBannerView *)_bannerView {
    [self log:@"bannerViewWillPresentScreen"];

    [self eventBanner:@"will_present" params:@{}];
}

- (void)bannerViewWillDismissScreen:(GADBannerView *)_bannerView {
    [self log:@"bannerViewWillDismissScreen"];

    [self eventBanner:@"will_dismiss" params:@{}];
}

- (void)bannerViewDidDismissScreen:(GADBannerView *)_bannerView {
    [self log:@"bannerViewDidDismissScreen"];

    [self eventBanner:@"dismissed" params:@{}];
}

#pragma mark - GADAdSizeDelegate

- (void)adView:(GADBannerView *)_bannerView willChangeAdSizeTo:(GADAdSize)_size {
    NSDictionary<NSString *, id> * params = @{
        @"width": @(_size.size.width),
        @"height": @(_size.size.height)
    };

    [self log:@"adView:willChangeAdSizeTo" withParams:params];

    [self eventBanner:@"will_change_size" params:params];
}

@end
