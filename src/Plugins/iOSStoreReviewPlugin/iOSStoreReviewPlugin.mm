#import "iOSStoreReviewPlugin.h"

#import "Environment/Apple/AppleDetail.h"
#import "Environment/Apple/AppleUserDefaults.h"

#import "Environment/iOS/iOSApplication.h"
#import "Environment/iOS/iOSNetwork.h"
#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSLog.h"

#include "Kernel/Logger.h"
#include "Kernel/ScriptEmbeddingHelper.h"

#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
#   include "iOSStoreReviewScriptEmbedding.h"
#endif

#import <StoreKit/StoreKit.h>

static NSString * const MENGINE_REVIEW_LAST_REQUEST = @"mengine.in_app_review.last_request";
static NSInteger const MENGINE_REVIEW_DEFAULT_COOLDOWN_SECONDS = 10368000;

@implementation iOSStoreReviewPlugin {
    NSDictionary * m_reviewConfig;
}

+ (instancetype)sharedInstance {
    static iOSStoreReviewPlugin * sharedInstance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        sharedInstance = [iOSDetail getPluginDelegateOfClass:[iOSStoreReviewPlugin class]];
    });
    return sharedInstance;
}

- (void)launchTheInAppReview {
    IOS_LOGGER_MESSAGE( @"launch the InAppReview" );

    UIWindowScene * foregroundScene = nil;

    for (UIWindowScene * scene in UIApplication.sharedApplication.connectedScenes) {
        if (scene.activationState == UISceneActivationStateForegroundActive) {
            foregroundScene = scene;
        }
    }

    if (foregroundScene != nil) {
        [SKStoreReviewController requestReviewInScene:foregroundScene];
    }
}

#pragma mark - iOSPluginConfigDelegateInterface

- (void)onConfig:(NSDictionary *)config ids:(NSDictionary *)ids {
    MENGINE_UNUSED( ids );

    id reviewConfig = [config objectForKey:@"in_app_review"];

    if ([reviewConfig isKindOfClass:NSDictionary.class] == NO) {
        m_reviewConfig = nil;

        return;
    }

    m_reviewConfig = reviewConfig;
}

- (NSInteger)getReviewThreshold_:(NSString *)key defaultValue:(NSInteger)defaultValue {
    id value = [m_reviewConfig objectForKey:key];

    if (value == nil) {
        return defaultValue;
    }

    if ([value isKindOfClass:NSNumber.class] == NO) {
        return -1;
    }

    CFTypeID valueTypeId = CFGetTypeID((__bridge CFTypeRef)value);

    if (valueTypeId == CFBooleanGetTypeID()) {
        return -1;
    }

    if (CFNumberIsFloatType((__bridge CFNumberRef)value) == true) {
        return -1;
    }

    NSInteger threshold = [value integerValue];

    return threshold;
}

- (BOOL)isEligibleForReview_ {
    if (m_reviewConfig == nil) {
        return NO;
    }

    id enable = [m_reviewConfig objectForKey:@"enable"];

    if (enable != (__bridge id)kCFBooleanTrue) {
        return NO;
    }

    NSInteger minSession = [self getReviewThreshold_:@"offset_session" defaultValue:-1];

    if (minSession < 1) {
        return NO;
    }

    NSInteger minSeconds = [self getReviewThreshold_:@"offset_time" defaultValue:-1];

    if (minSeconds < 0) {
        return NO;
    }

    NSInteger cooldownSeconds = [self getReviewThreshold_:@"cooldown" defaultValue:MENGINE_REVIEW_DEFAULT_COOLDOWN_SECONDS];

    if (cooldownSeconds < 1) {
        return NO;
    }

    NSInteger launchCount = [iOSApplication.sharedInstance getSessionIndex] + 1;

    if (launchCount < minSession) {
        return NO;
    }

    NSInteger playTime = [iOSApplication.sharedInstance getPlayTime];

    NSInteger millisecondsPerSecond = MSEC_PER_SEC;

    NSInteger playedSeconds = playTime / millisecondsPerSecond;

    if (playedSeconds < minSeconds) {
        return NO;
    }

    NSInteger lastRequest = [AppleUserDefaults getIntegerForKey:MENGINE_REVIEW_LAST_REQUEST defaultValue:0];

    if (lastRequest > 0) {
        NSInteger now = [AppleDetail getTimestamp];

        NSInteger elapsedSeconds = [AppleDetail getTimestampOffsetSeconds:now baseTimestamp:lastRequest];

        if (elapsedSeconds < cooldownSeconds) {
            return NO;
        }
    }

    return YES;
}

- (void)requestReviewIfEligible {
    [AppleDetail addMainQueueOperation:^{
        if ([self isEligibleForReview_] == NO) {
            return;
        }

        if ([[iOSNetwork sharedInstance] isNetworkAvailable] == NO) {
            return;
        }

        UIWindow * window = [iOSDetail getRootWindow];

        UIWindowScene * scene = window.windowScene;

        if (scene == nil) {
            return;
        }

        if (scene.activationState != UISceneActivationStateForegroundActive) {
            return;
        }

        UIViewController * rootViewController = window.rootViewController;

        if (rootViewController == nil) {
            return;
        }

        if (rootViewController.presentedViewController != nil) {
            return;
        }

        NSInteger now = [AppleDetail getTimestamp];

        [AppleUserDefaults setIntegerForKey:MENGINE_REVIEW_LAST_REQUEST value:now];

        IOS_LOGGER_MESSAGE( @"request automatic StoreKit review" );

        [SKStoreReviewController requestReviewInScene:scene];
    }];
}

#pragma mark - iOSPluginInterface

#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
- (void)onRunBegin {
    Mengine::Helper::addScriptEmbedding<Mengine::iOSStoreReviewScriptEmbedding>( MENGINE_DOCUMENT_FUNCTION );
}

- (void)onStopEnd {
    Mengine::Helper::removeScriptEmbedding<Mengine::iOSStoreReviewScriptEmbedding>();
}
#endif

- (BOOL)application:(UIApplication *)application didFinishLaunchingWithOptions:(NSDictionary *)launchOptions {
    (void)application;
    (void)launchOptions;

    //ToDo

    return YES;
}

@end
