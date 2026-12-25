#import "iOSAppLovinBannerDelegate.h"

#import "Environment/Apple/AppleDetail.h"
#import "Environment/Apple/AppleBundle.h"
#import "Environment/Apple/AppleString.h"

#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSLog.h"

#import "iOSAppLovinPlugin.h"

@implementation iOSAppLovinBannerDelegate

- (instancetype _Nullable) initWithAdUnitIdentifier:(NSString * _Nonnull)_adUnitId
                                      advertisement:(id<iOSAdvertisementInterface> _Nonnull)_advertisement
                                          placement:(NSString * _Nonnull)_placement
                                             anchor:(EiOSAdvertisementBannerAnchor)_anchor
                                           adaptive:(BOOL)_adaptive {
    self = [super initWithAdUnitIdentifier:_adUnitId adFormat:MAAdFormat.banner advertisement:_advertisement];

    if (self == nil) {
        return nil;
    }

    self.m_bannerAdaptive = _adaptive;
    self.m_bannerLoaded = NO;
    self.m_bannerShowRequested = NO;

    MAAdView * adView;

    @try {
        MAAdViewConfiguration * configuration = [MAAdViewConfiguration configurationWithBuilderBlock:^(MAAdViewConfigurationBuilder *_builder) {
            _builder.adaptiveType = MAAdViewAdaptiveTypeAnchored;
          }];

        adView = [[MAAdView alloc] initWithAdUnitIdentifier:_adUnitId adFormat:MAAdFormat.banner configuration:configuration];
    } @catch (NSException * ex) {
        IOS_LOGGER_ERROR(@"[Error] iOSAppLovinBannerDelegate invalid create MAAdView adUnitId: %@ exception: %@ [%@]"
            , _adUnitId
            , ex.reason
            , ex.name
        );

        return nil;
    }

    [adView setPlacement:_placement];

    adView.delegate = self;
    adView.revenueDelegate = self;
    adView.requestDelegate = self;
    adView.adReviewDelegate = self;

    UIViewController * viewController = [iOSDetail getRootViewController];
    UIView * gameView = viewController.view;
    UILayoutGuide * safeArea = gameView.safeAreaLayoutGuide;

    CGSize size = [self getSize];

    CGFloat banner_height = size.height;

    adView.translatesAutoresizingMaskIntoConstraints = NO;

    adView.backgroundColor = UIColor.clearColor;

    [gameView addSubview:adView];
    adView.hidden = YES;

    NSLayoutConstraint * edgeConstraint;

    switch (_anchor) {
    case IOS_ADVERTISEMENT_BANNER_ANCHOR_BOTTOM:
        edgeConstraint = [adView.bottomAnchor constraintEqualToAnchor:safeArea.bottomAnchor];
        break;
    case IOS_ADVERTISEMENT_BANNER_ANCHOR_TOP:
        edgeConstraint = [adView.topAnchor constraintEqualToAnchor:safeArea.topAnchor];
        break;
    }

    NSLayoutConstraint * leftConstraint = [adView.leadingAnchor constraintEqualToAnchor:gameView.leadingAnchor];
    NSLayoutConstraint * rightConstraint = [adView.trailingAnchor constraintEqualToAnchor:gameView.trailingAnchor];
    NSLayoutConstraint * heightConstraint = [adView.heightAnchor constraintEqualToConstant:banner_height];
    [NSLayoutConstraint activateConstraints:@[leftConstraint, rightConstraint, heightConstraint, edgeConstraint]];

    self.m_adView = adView;

#if defined(MENGINE_PLUGIN_IOS_APPLOVIN_MEDIATION_AMAZON)
    [gameView layoutIfNeeded];

    CGRect rect = adView.frame;

    self.m_amazonLoader = [[iOSAppLovinBannerAmazonLoader alloc] initWithSlotId:amazonSlotId adView:self.m_adView rect:rect];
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

    if (self.m_adView != nil) {
        self.m_adView.delegate = nil;
        self.m_adView.revenueDelegate = nil;
        self.m_adView.requestDelegate = nil;
        self.m_adView.adReviewDelegate = nil;

        [self.m_adView removeFromSuperview];
        self.m_adView = nil;
    }
}

- (void) eventBanner:(NSString * _Nonnull) _eventName params:(NSDictionary<NSString *, id> * _Nullable) _params {
    [self event:[@"mng_applovin_banner_" stringByAppendingString:_eventName] params:_params];
}

- (void) show {
    self.m_bannerShowRequested = YES;
    self.m_adView.hidden = self.m_bannerLoaded == NO;

    [self.m_adView startAutoRefresh];
}

- (void) hide {
    self.m_bannerShowRequested = NO;
    self.m_adView.hidden = YES;

    [self.m_adView setExtraParameterForKey:@"allow_pause_auto_refresh_immediately" value:@"true"];
    [self.m_adView stopAutoRefresh];
}

- (void) loadAd {
    if (self.m_adView == nil) {
        return;
    }

    [self increaseRequestId];

    [self log:@"loadAd"];

    [self eventBanner:@"load" params:@{}];

    [self.m_adView loadAd];
}

- (CGSize) getSize {
    if (self.m_bannerAdaptive == YES) {
        return MAAdFormat.banner.adaptiveSize;
    } else {
        BOOL isPad = UIDevice.currentDevice.userInterfaceIdiom == UIUserInterfaceIdiomPad;

        if (isPad == YES) {
            return MAAdFormat.leader.size;
        } else {
            return MAAdFormat.banner.size;
        }
    }
}

- (CGRect) getRect {
    if (self.m_adView == nil) {
        return CGRectZero;
    }

    CGRect frame = self.m_adView.frame;

    return frame;
}

- (CGFloat) getHeightPx {
    CGSize banner_size = [self getSize];

    CGFloat banner_heightDp = banner_size.height;
    CGFloat banner_scale = UIScreen.mainScreen.scale;

    CGFloat banner_heightPx = banner_heightDp * banner_scale;

    return banner_heightPx;
}

- (CGFloat) getWidthPx {
    CGSize banner_size = [self getSize];

    CGFloat banner_widthDp = banner_size.width;
    CGFloat banner_scale = UIScreen.mainScreen.scale;

    CGFloat banner_widthPx = banner_widthDp * banner_scale;

    return banner_widthPx;
}

#pragma mark - MAAdRequestDelegate

- (void) didStartAdRequestForAdUnitIdentifier:(NSString *)_adUnitIdentifier {
    [self increaseRequestId];

    [self log:@"didStartAdRequestForAdUnitIdentifier"];

    [self eventBanner:@"request_started" params:@{}];
}

#pragma mark - MAAdDelegate

- (void) didLoadAd:(MAAd *)_ad {
    self.m_bannerLoaded = YES;
    self.m_adView.hidden = self.m_bannerShowRequested == NO;

    [self log:@"didLoadAd" withMAAd:_ad];

    [self eventBanner:@"loaded" params:@{
        @"ad": [self getMAAdParams:_ad]
    }];

    self.m_requestAttempt = 0;
}

- (void) didFailToLoadAdForAdUnitIdentifier:(NSString *)_adUnitIdentifier withError:(MAError *)_error {
    self.m_bannerLoaded = NO;
    self.m_adView.hidden = YES;

    [self log:@"didFailToLoadAdForAdUnitIdentifier" withMAError:_error];

    [self eventBanner:@"load_failed" params:@{
        @"error": [self getMAErrorParams:_error],
        @"error_code": @(_error.code)
    }];

    self.m_requestAttempt++;
}

- (void) didDisplayAd:(MAAd *)_ad {
    [self log:@"didDisplayAd" withMAAd:_ad];

    [self eventBanner:@"displayed" params:@{
        @"ad": [self getMAAdParams:_ad]
    }];
}

- (void) didHideAd:(MAAd *)_ad {
    [self log:@"didHideAd" withMAAd:_ad];

    [self eventBanner:@"hidden" params:@{
        @"ad": [self getMAAdParams:_ad]
    }];
}

- (void) didClickAd:(MAAd *)_ad {
    [self log:@"didClickAd" withMAAd:_ad];

    [self eventBanner:@"clicked" params:@{
        @"ad": [self getMAAdParams:_ad]
    }];
}

- (void) didFailToDisplayAd:(MAAd *)_ad withError:(MAError *)_error {
    [self log:@"didFailToDisplayAd" withMAAd:_ad withMAError:_error];

    [self eventBanner:@"display_failed" params:@{
        @"error": [self getMAErrorParams:_error],
        @"error_code": @(_error.code),
        @"ad": [self getMAAdParams:_ad]
    }];
}


#pragma mark - MAAdViewAdDelegate

- (void) didExpandAd:(MAAd *)_ad {
    [self log:@"didExpandAd" withMAAd:_ad];

    [self eventBanner:@"expand" params:@{
        @"ad": [self getMAAdParams:_ad]
    }];
}

- (void) didCollapseAd:(MAAd *)_ad {
    [self log:@"didCollapseAd" withMAAd:_ad];

    [self eventBanner:@"collapse" params:@{
        @"ad": [self getMAAdParams:_ad]
    }];
}

#pragma mark - MAAdRevenueDelegate

- (void) didPayRevenueForAd:(MAAd *)_ad {
    [self log:@"didPayRevenueForAd" withMAAd:_ad];

    [self eventRevenue:_ad];

    id<iOSAdvertisementCallbackInterface> callback = [[iOSAppLovinPlugin sharedInstance] getAdvertisementBannerCallback];

    if (callback != nil) {
        [callback oniOSAdvertisementRevenuePaid:_ad.placement withRevenue:_ad.revenue];
    }
}

#pragma mark - MAAdReviewDelegate

- (void) didGenerateCreativeIdentifier:(NSString *)_creativeIdentifier forAd:(MAAd *)_ad {
    //ToDo
}

@end
