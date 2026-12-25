#import "iOSAdvertisementPlugin.h"

#import "iOSAdvertisementFrequency.h"

#include "Interface/ApplicationInterface.h"
#include "Interface/SoundServiceInterface.h"

#import "Environment/Apple/AppleDetail.h"
#import "Environment/Apple/AppleSemaphoreService.h"
#import "Environment/Apple/AppleString.h"

#import "Environment/iOS/iOSApplication.h"
#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSLog.h"

#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
#   include "iOSAdvertisementScriptEmbedding.h"
#endif

#include "Kernel/ConstStringHelper.h"
#include "Kernel/ScriptEmbeddingHelper.h"

@implementation iOSAdvertisementPlugin

- (instancetype)init {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_optionNoAds = [AppleDetail hasOption:@"ad.no_ads"];
    self.m_noAds = NO;

    self.m_lastShowInterstitial = -1;
    self.m_lastShowRewarded = -1;

    self.m_countShowInterstitial = 0;
    self.m_countShowRewarded = 0;

    self.m_attempts = [NSMutableDictionary dictionary];
    self.m_cooldowns = [NSMutableDictionary dictionary];
    self.m_rewardedFrequencies = [NSMutableDictionary dictionary];

    self.m_interstitialPoints = nil;
    self.m_rewardedPoints = nil;

    return self;
}

#pragma mark - iOSAdvertisementInterface

+ (instancetype)sharedInstance {
    static iOSAdvertisementPlugin * sharedInstance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        sharedInstance = [iOSDetail getPluginDelegateOfClass:[iOSAdvertisementPlugin class]];
    });
    return sharedInstance;
}

- (BOOL)getNoAds {
    if (self.m_optionNoAds == YES) {
        return YES;
    }

    if (self.m_noAds == NO) {
        return NO;
    }

    return YES;
}

- (void)setProvider:(id<iOSAdvertisementProviderInterface>)_provider {
    [self.m_provider hideBanner];
    [self.m_provider hideTopper];
    self.m_provider = _provider;
}

- (id<iOSAdvertisementProviderInterface>)getProvider {
    return self.m_provider;
}

- (void)readyAdProvider:(BOOL)_successful {
    [AppleSemaphoreService.sharedInstance activateSemaphore:@"AdServiceReady" withValue:@(_successful)];
}

- (void)setBannerCallback:(id<iOSAdvertisementCallbackInterface>)_callback {
    self.m_bannerCallback = _callback;
}

- (id<iOSAdvertisementCallbackInterface>)getBannerCallback {
    return self.m_bannerCallback;
}

- (void)setInterstitialCallback:(id<iOSAdvertisementCallbackInterface>)_callback {
    self.m_interstitialCallback = _callback;
}

- (id<iOSAdvertisementCallbackInterface>)getInterstitialCallback {
    return self.m_interstitialCallback;
}

- (void)setRewardedCallback:(id<iOSAdvertisementCallbackInterface>)_callback {
    self.m_rewardedCallback = _callback;
}

- (id<iOSAdvertisementCallbackInterface>)getRewardedCallback {
    return self.m_rewardedCallback;
}

- (void)setAdFreeze:(NSString *)_adName freeze:(BOOL)_freeze {
    Mengine::ConstString adNameConst = [AppleString NSStringToConstString:_adName];

    APPLICATION_SERVICE()
        ->setUpdateFreeze( adNameConst, _freeze );

    APPLICATION_SERVICE()
        ->setRenderFreeze( adNameConst, _freeze );

    SOUND_SERVICE()
        ->setMute( adNameConst, _freeze );
}

#pragma mark - iOSAdvertisementProviderInterface

- (BOOL)hasBanner {
    if (self.m_provider == nil) {
        return NO;
    }

    BOOL noAds = [self getNoAds];

    if (noAds == YES) {
        return NO;
    }

    if ([self.m_provider hasBanner] == NO) {
        return NO;
    }

    return YES;
}

- (BOOL)isBannerLoaded {
    if (self.m_provider == nil) {
        return NO;
    }

    if ([self getNoAds] == YES) {
        return NO;
    }

    BOOL loaded = [self.m_provider isBannerLoaded];

    return loaded;
}

- (void)showBanner {
    if (self.m_provider == nil) {
        return;
    }

    BOOL noAds = [self getNoAds];

    if (noAds == YES) {
        return;
    }

    [self.m_provider showBanner];
}

- (void)hideBanner {
    if (self.m_provider == nil) {
        return;
    }

    [self.m_provider hideBanner];
}

- (BOOL)getBannerWidth:(uint32_t *)_width height:(uint32_t *)_height {
    if (self.m_provider == nil) {
        return NO;
    }

    BOOL noAds = [self getNoAds];

    if (noAds == YES) {
        return NO;
    }

    if ([self.m_provider getBannerWidth:_width height:_height] == NO) {
        return NO;
    }

    return YES;
}

- (BOOL)hasTopper {
    if (self.m_provider == nil) {
        return NO;
    }

    BOOL noAds = [self getNoAds];

    if (noAds == YES) {
        return NO;
    }

    if ([self.m_provider hasTopper] == NO) {
        return NO;
    }

    return YES;
}

- (BOOL)isTopperLoaded {
    if (self.m_provider == nil) {
        return NO;
    }

    if ([self getNoAds] == YES) {
        return NO;
    }

    BOOL loaded = [self.m_provider isTopperLoaded];

    return loaded;
}

- (void)showTopper {
    if (self.m_provider == nil) {
        return;
    }

    BOOL noAds = [self getNoAds];

    if (noAds == YES) {
        return;
    }

    [self.m_provider showTopper];
}

- (void)hideTopper {
    if (self.m_provider == nil) {
        return;
    }

    [self.m_provider hideTopper];
}

- (BOOL)getTopperWidth:(uint32_t *)_width height:(uint32_t *)_height {
    if (self.m_provider == nil) {
        return NO;
    }

    BOOL noAds = [self getNoAds];

    if (noAds == YES) {
        return NO;
    }

    if ([self.m_provider getTopperWidth:_width height:_height] == NO) {
        return NO;
    }

    return YES;
}

- (BOOL)hasInterstitial {
    if (self.m_provider == nil) {
        return NO;
    }

    BOOL noAds = [self getNoAds];

    if (noAds == YES) {
        return NO;
    }

    if ([self.m_provider hasInterstitial] == NO) {
        return NO;
    }

    return YES;
}

- (BOOL)canYouShowInterstitial:(NSString *)_placement {
    if ([self canShowFullscreenAd] == NO) {
        return NO;
    }

    iOSAdvertisementInterstitialPoint * adPoint = [self getAdInterstitialPoint:_placement];

    if (adPoint == nil) {
        IOS_LOGGER_ERROR(@"interstitial ad point '%@' not found", _placement);

        return NO;
    }

    if (self.m_provider == nil) {
        return NO;
    }

    BOOL noAds = [self getNoAds];

    if (noAds == YES) {
        return NO;
    }

    if ([adPoint canYouShowAd] == NO) {
        return NO;
    }

    if ([self.m_provider canYouShowInterstitial:_placement] == NO) {
        return NO;
    }

    return YES;
}

- (BOOL)showInterstitial:(NSString *)_placement {
    if ([self canShowFullscreenAd] == NO) {
        return NO;
    }

    iOSAdvertisementInterstitialPoint * adPoint = [self getAdInterstitialPoint:_placement];

    if (adPoint == nil) {
        IOS_LOGGER_ERROR(@"interstitial ad point '%@' not found", _placement);

        return NO;
    }

    if (self.m_provider == nil) {
        return NO;
    }

    BOOL noAds = [self getNoAds];

    if (noAds == YES) {
        return NO;
    }

    if ([self.m_provider showInterstitial:_placement] == NO) {
        return NO;
    }

    self.m_lastShowInterstitial = [AppleDetail getTimestamp];
    self.m_countShowInterstitial += 1;

    [adPoint showAd];

    return YES;
}

- (BOOL)isShowingInterstitial {
    if (self.m_provider == nil) {
        return NO;
    }

    BOOL noAds = [self getNoAds];

    if (noAds == YES) {
        return NO;
    }

    if ([self.m_provider isShowingInterstitial] == NO) {
        return NO;
    }

    return YES;
}

- (BOOL)hasRewarded {
    if (self.m_provider == nil) {
        return NO;
    }

    if ([self.m_provider hasRewarded] == NO) {
        return NO;
    }

    return YES;
}

- (BOOL)canShowFullscreenAd {
    iOSTransparencyConsentParam * consent = [iOSApplication.sharedInstance getTransparencyConsent];

    if ([consent canRequestAds] == NO) {
        return NO;
    }

    if ([self.m_provider isShowingInterstitial] == YES) {
        return NO;
    }

    if ([self.m_provider isShowingRewarded] == YES) {
        return NO;
    }

    if ([self.m_provider isShowingRewardedInterstitial] == YES) {
        return NO;
    }

    return YES;
}

- (BOOL)canOfferRewarded:(NSString *)_placement {
    iOSAdvertisementRewardedPoint * adPoint = [self getAdRewardedPoint:_placement];

    if (self.m_provider == nil) {
        return NO;
    }

    if (adPoint == nil) {
        return NO;
    }

    if ([adPoint canOfferAd] == NO) {
        return NO;
    }

    if ([self canShowFullscreenAd] == NO) {
        return NO;
    }

    BOOL canOffer = [self.m_provider canOfferRewarded:_placement];

    return canOffer;
}

- (BOOL)canYouShowRewarded:(NSString *)_placement {
    iOSAdvertisementRewardedPoint * adPoint = [self getAdRewardedPoint:_placement];

    if (self.m_provider == nil) {
        return NO;
    }

    if (adPoint == nil) {
        return NO;
    }

    if ([self canShowFullscreenAd] == NO) {
        return NO;
    }

    if ([adPoint canYouShowAd] == NO) {
        return NO;
    }

    BOOL canShow = [self.m_provider canYouShowRewarded:_placement];

    return canShow;
}

- (BOOL)showRewarded:(NSString *)_placement {
    iOSAdvertisementRewardedPoint * adPoint = [self getAdRewardedPoint:_placement];

    if (self.m_provider == nil) {
        return NO;
    }

    if (adPoint == nil) {
        return NO;
    }

    if ([self canShowFullscreenAd] == NO) {
        return NO;
    }

    if ([adPoint canOfferAd] == NO) {
        return NO;
    }

    if ([self.m_provider showRewarded:_placement] == NO) {
        return NO;
    }

    self.m_lastShowRewarded = [AppleDetail getTimestamp];
    self.m_countShowRewarded += 1;
    [adPoint showAd];

    return YES;
}

- (void)onAdUserRewarded:(NSString *)_placement {
    iOSAdvertisementRewardedPoint * adPoint = [self getAdRewardedPoint:_placement];
    [adPoint recordShown];
}

- (BOOL)isShowingRewarded {
    if (self.m_provider == nil) {
        return NO;
    }

    if ([self.m_provider isShowingRewarded] == YES) {
        return YES;
    }

    if ([self.m_provider isShowingRewardedInterstitial] == YES) {
        return YES;
    }

    return NO;
}

- (BOOL)hasRewardedInterstitial {
    BOOL hasRewardedInterstitial = [self.m_provider hasRewardedInterstitial];

    return hasRewardedInterstitial;
}

- (BOOL)canYouShowRewardedInterstitial:(NSString *)_placement {
    if ([self canShowFullscreenAd] == NO) {
        return NO;
    }

    iOSAdvertisementRewardedPoint * adPoint = [self getAdRewardedPoint:_placement];

    if (adPoint == nil) {
        IOS_LOGGER_ERROR(@"rewarded interstitial ad point '%@' not found", _placement);
        return NO;
    }

    if ([adPoint canYouShowAd] == NO) {
        return NO;
    }

    BOOL canShow = [self.m_provider canYouShowRewardedInterstitial:_placement];

    return canShow;
}

- (BOOL)showRewardedInterstitial:(NSString *)_placement {
    if ([self canShowFullscreenAd] == NO) {
        return NO;
    }

    iOSAdvertisementRewardedPoint * adPoint = [self getAdRewardedPoint:_placement];

    if (adPoint == nil) {
        return NO;
    }

    if (self.m_provider == nil) {
        return NO;
    }

    if ([adPoint canOfferAd] == NO) {
        return NO;
    }

    if ([self.m_provider showRewardedInterstitial:_placement] == NO) {
        return NO;
    }

    self.m_lastShowRewarded = [AppleDetail getTimestamp];
    self.m_countShowRewarded += 1;

    [adPoint showAd];

    return YES;
}

- (BOOL)isShowingRewardedInterstitial {
    BOOL showing = [self.m_provider isShowingRewardedInterstitial];

    return showing;
}

#pragma mark - iOSPluginConfigDelegateInterface

- (iOSAdvertisementInterstitialPoint *)getAdInterstitialPoint:(NSString *)_placement {
    @synchronized (self) {
        return [self.m_interstitialPoints objectForKey:_placement];
    }
}

- (iOSAdvertisementRewardedPoint *)getAdRewardedPoint:(NSString *)_placement {
    @synchronized (self) {
        return [self.m_rewardedPoints objectForKey:_placement];
    }
}

- (void)setupAdBasePointAttemts:(iOSAdvertisementBasePoint *)_point {
    NSString * name = [_point getName];

    iOSAdvertisementAttempts * attempts = [self.m_attempts objectForKey:name];

    if (attempts == nil) {
        NSString * preferenceKey = [@"mengine.ad.attempts." stringByAppendingString:name];
        attempts = [[iOSAdvertisementAttempts alloc] initWithPreferenceKey:preferenceKey];

        [self.m_attempts setObject:attempts forKey:name];
    }

    [_point setAttempts:attempts];
}

- (void)setupAdBasePointCooldown:(iOSAdvertisementBasePoint *)_point {
    NSString * cooldownGroupName = [_point getCooldownGroupName];
    NSString * preferenceKey = nil;

    if (cooldownGroupName != nil) {
        preferenceKey = [@"mengine.ad.cooldown.group." stringByAppendingString:cooldownGroupName];
    } else if ([_point isKindOfClass:iOSAdvertisementInterstitialPoint.class] == YES) {
        NSString * pointName = [_point getName];
        preferenceKey = [@"mengine.ad.cooldown.interstitial." stringByAppendingString:pointName];
    }

    if (preferenceKey == nil) {
        iOSAdvertisementCooldown * cooldown = [[iOSAdvertisementCooldown alloc] initWithPreferenceKey:nil];
        [_point setCooldown:cooldown];

        return;
    }

    iOSAdvertisementCooldown * cooldown = [self.m_cooldowns objectForKey:preferenceKey];

    if (cooldown == nil) {
        cooldown = [[iOSAdvertisementCooldown alloc] initWithPreferenceKey:preferenceKey];

        [self.m_cooldowns setObject:cooldown forKey:preferenceKey];
    }

    [_point setCooldown:cooldown];
}

- (void)parseAdInterstitialAdPoint:(NSMutableDictionary *)_points withName:(NSString *)_name withJson:(NSDictionary *)_json {
    if ([_points objectForKey:_name] != nil) {
        IOS_LOGGER_ERROR(@"already exist interstitial ad point '%@'", _name);

        return;
    }

    iOSAdvertisementInterstitialPoint * point = [[iOSAdvertisementInterstitialPoint alloc] initWithName:_name withJson:_json];

    [self setupAdBasePointCooldown:point];
    [self setupAdBasePointAttemts:point];

    [_points setObject:point forKey:_name];
}

- (void)parseAdRewardedAdPoint:(NSMutableDictionary *)_points withName:(NSString *)_name withJson:(NSDictionary *)_json {
    if ([_points objectForKey:_name] != nil) {
        IOS_LOGGER_ERROR(@"already exist rewarded ad point '%@'", _name);

        return;
    }

    iOSAdvertisementRewardedPoint * point = [[iOSAdvertisementRewardedPoint alloc] initWithName:_name withJson:_json];

    [self setupAdBasePointCooldown:point];
    [self setupAdBasePointAttemts:point];

    iOSAdvertisementFrequency * frequency = [self.m_rewardedFrequencies objectForKey:_name];

    if (frequency == nil) {
        frequency = [[iOSAdvertisementFrequency alloc] initWithPlacement:_name];

        [self.m_rewardedFrequencies setObject:frequency forKey:_name];
    }

    [point setFrequency:frequency];

    [_points setObject:point forKey:_name];
}

- (void)onConfig:(NSDictionary * _Nonnull)_config ids:(NSDictionary * _Nonnull)_ids {
    @synchronized (self) {
        NSMutableDictionary * interstitialPoints = [NSMutableDictionary dictionary];
        NSMutableDictionary * rewardedPoints = [NSMutableDictionary dictionary];

        NSString * adInterstitialPrefix = @"ad_interstitial_";
        NSString * adRewardedPrefix = @"ad_rewarded_";

        for (NSString * key in _config) {
            id adPointConfig = [_config objectForKey:key];

            if ([key hasPrefix:adInterstitialPrefix]) {
                NSString * adPointName = [key substringFromIndex:adInterstitialPrefix.length];

                [self parseAdInterstitialAdPoint:interstitialPoints withName:adPointName withJson:adPointConfig];
            } else if ([key hasPrefix:adRewardedPrefix]) {
                NSString * adPointName = [key substringFromIndex:adRewardedPrefix.length];

                [self parseAdRewardedAdPoint:rewardedPoints withName:adPointName withJson:adPointConfig];
            }
        }

        self.m_interstitialPoints = interstitialPoints;
        self.m_rewardedPoints = rewardedPoints;
    }
}

#pragma mark - iOSPluginInterface

- (void)onRunBegin {
#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    Mengine::Helper::addScriptEmbedding<Mengine::iOSAdvertisementScriptEmbedding>( MENGINE_DOCUMENT_FUNCTION );
#endif
}

- (void)onStopEnd {
    [self setProvider:nil];
    self.m_bannerCallback = nil;
    self.m_interstitialCallback = nil;
    self.m_rewardedCallback = nil;

#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    Mengine::Helper::removeScriptEmbedding<Mengine::iOSAdvertisementScriptEmbedding>();
#endif
}

- (BOOL)application:(UIApplication *)_application didFinishLaunchingWithOptions:(NSDictionary *)_launchOptions {

    return YES;
}

- (void)applicationDidEnterBackground:(UIApplication *)_application {
    MENGINE_UNUSED( _application );

    @synchronized (self) {
        for (iOSAdvertisementAttempts * attempts in [self.m_attempts objectEnumerator]) {
            [attempts save];
        }

        for (iOSAdvertisementCooldown * cooldown in [self.m_cooldowns objectEnumerator]) {
            [cooldown save];
        }

        for (iOSAdvertisementFrequency * frequency in [self.m_rewardedFrequencies objectEnumerator]) {
            [frequency save];
        }
    }
}

@end
