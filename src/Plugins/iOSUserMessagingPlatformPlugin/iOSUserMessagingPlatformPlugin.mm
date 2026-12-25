#import "iOSUserMessagingPlatformPlugin.h"

#import "Environment/Apple/AppleDetail.h"

#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSLog.h"
#import "Environment/iOS/iOSTransparencyConsentParam.h"
#import "Environment/iOS/iOSApplication.h"

#include "Kernel/ScriptEmbeddingHelper.h"

#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
#   include "iOSUserMessagingPlatformScriptEmbedding.h"
#endif

#import <UserMessagingPlatform/UserMessagingPlatform.h>

static const NSInteger MENGINE_UMP_MAX_CONSENT_RETRY_ATTEMPTS = 6;

@implementation iOSUserMessagingPlatformPlugin

+ (instancetype)sharedInstance {
    static iOSUserMessagingPlatformPlugin * sharedInstance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        sharedInstance = [iOSDetail getPluginDelegateOfClass:[iOSUserMessagingPlatformPlugin class]];
    });
    return sharedInstance;
}

- (instancetype)init {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_completed = NO;
    self.m_consentState = iOSUserMessagingPlatformConsentStatePending;
    self.m_retryAttempt = 0;
    self.m_completionHandlers = [NSMutableArray array];

    return self;
}

#pragma mark - Details

- (void)completedConsent:(NSError * _Nullable)_error {
    BOOL successful = _error == nil;
    self.m_completed = YES;
    self.m_consentState = successful == YES ? iOSUserMessagingPlatformConsentStateCompleted : iOSUserMessagingPlatformConsentStateFailed;

    [self notifyTransparencyConsent:_error];

    if (successful == YES) {
        self.m_retryAttempt = 0;
    } else {
        [self scheduleRetryConsent:_error];
    }

    NSArray<void (^)(void)> * completionHandlers = [self.m_completionHandlers copy];
    [self.m_completionHandlers removeAllObjects];

    [AppleDetail addMainQueueOperation:^{
        for (void (^ completion)(void) in completionHandlers) {
            completion();
        }
    }];
}

- (void)notifyTransparencyConsent:(NSError * _Nullable)_error {
    UMPConsentInformation * information = UMPConsentInformation.sharedInstance;
    iOSApplication * application = iOSApplication.sharedInstance;

    if (information.canRequestAds == NO) {
        [application updateTransparencyConsent:iOSTransparencyConsentStatePending];

        return;
    }

    iOSTransparencyConsentState state;

    switch (information.consentStatus) {
        case UMPConsentStatusNotRequired:
            state = iOSTransparencyConsentStateNotRequired;
            break;
        case UMPConsentStatusObtained:
            state = iOSTransparencyConsentStateObtained;
            break;
        default:
            state = _error != nil ? iOSTransparencyConsentStateAdsOnly : iOSTransparencyConsentStatePending;
            break;
    }

    if (_error != nil) {
        [application updateCachedTransparencyConsent:state];

        return;
    }

    [application updateTransparencyConsent:state];
}

- (void)scheduleRetryConsent:(NSError *)_error {
    NSString * errorDomain = _error.domain;

    if ([errorDomain isEqualToString:UMPErrorDomain] == NO) {
        IOS_LOGGER_WARNING(@"[UMP] consent error is not retryable: domain=%@ code=%ld", errorDomain, (long)_error.code);

        return;
    }

    NSInteger errorCode = _error.code;

    switch (errorCode) {
        case UMPRequestErrorCodeInternal:
        case UMPRequestErrorCodeNetwork:
        case UMPFormErrorCodeInternal:
        case UMPFormErrorCodeUnavailable:
        case UMPFormErrorCodeTimeout:
            break;
        default:
            IOS_LOGGER_WARNING(@"[UMP] consent error is not retryable: domain=%@ code=%ld", errorDomain, (long)errorCode);

            return;
    }

    NSInteger retryAttempt = self.m_retryAttempt;

    if (retryAttempt >= MENGINE_UMP_MAX_CONSENT_RETRY_ATTEMPTS) {
        IOS_LOGGER_WARNING(@"[UMP] consent retry limit reached after %ld attempts", (long)retryAttempt);

        return;
    }

    retryAttempt += 1;
    self.m_retryAttempt = retryAttempt;

    NSTimeInterval delaySec = pow(2.0, retryAttempt);

    IOS_LOGGER_MESSAGE(@"[UMP] schedule consent retry attempt %ld after %.0f seconds"
        , (long)retryAttempt
        , delaySec
    );

    __weak iOSUserMessagingPlatformPlugin * weakSelf = self;

    [AppleDetail addMainQueueOperation:^{
        [weakSelf retryConsent];
    } afterSeconds:delaySec];
}

- (void)waitForConsentCompletion:(void (^ _Nonnull)(void))_completion {
    if (self.m_completed == YES) {
        [AppleDetail addMainQueueOperation:_completion];
        return;
    }

    [self.m_completionHandlers addObject:[_completion copy]];
}

- (void)showConsentFlow {
    UMPPrivacyOptionsRequirementStatus privacyOptionsRequirementStatus = UMPConsentInformation.sharedInstance.privacyOptionsRequirementStatus;

    if (privacyOptionsRequirementStatus != UMPPrivacyOptionsRequirementStatusRequired) {
        IOS_LOGGER_MESSAGE(@"[UMP] privacy options form not required");

        return;
    }

    [iOSDetail addDidBecomeActiveOperationWithCompletion:^(void (^ _Nonnull _completion)(void)) {
        UIViewController * rootVC = [iOSDetail getRootViewController];

        [UMPConsentForm presentPrivacyOptionsFormFromViewController:rootVC completionHandler:^(NSError * _Nullable _error) {
            if (_error != nil) {
                IOS_LOGGER_MESSAGE(@"[UMP] presentPrivacyOptionsFormFromViewController error: %@", _error);
            } else {
                IOS_LOGGER_MESSAGE(@"[UMP] presentPrivacyOptionsFormFromViewController completed");

                self.m_consentState = iOSUserMessagingPlatformConsentStateCompleted;
                self.m_retryAttempt = 0;
                [self notifyTransparencyConsent:nil];
            }

            _completion();
        }];
    }];
}

- (BOOL)isConsentFlowUserGeographyGDPR {
    UMPPrivacyOptionsRequirementStatus status = UMPConsentInformation.sharedInstance.privacyOptionsRequirementStatus;

    if (status != UMPPrivacyOptionsRequirementStatusRequired) {
        return NO;
    }

    return YES;
}

#pragma mark - iOSPluginInterface

- (void)onRunBegin {
#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    Mengine::Helper::addScriptEmbedding<Mengine::iOSUserMessagingPlatformScriptEmbedding>( MENGINE_DOCUMENT_FUNCTION );
#endif
}

- (void)onStopEnd {
#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    Mengine::Helper::removeScriptEmbedding<Mengine::iOSUserMessagingPlatformScriptEmbedding>();
#endif
}

- (void)onFinalize {
    [self.m_completionHandlers removeAllObjects];
}

- (BOOL)application:(UIApplication *)_application didFinishLaunchingWithOptions:(NSDictionary *)_launchOptions {
    [self requestConsentInfoUpdate];

    return YES;
}

- (void)applicationDidBecomeActive:(UIApplication *)_application {
    if (self.m_retryAttempt < MENGINE_UMP_MAX_CONSENT_RETRY_ATTEMPTS) {
        return;
    }

    [self retryConsent];
}

- (void)requestConsentInfoUpdate {
    self.m_completed = NO;
    self.m_consentState = iOSUserMessagingPlatformConsentStatePending;

    UMPRequestParameters * parameters = [[UMPRequestParameters alloc] init];
    parameters.tagForUnderAgeOfConsent = NO;

    // For testing purposes, you can force a UMPDebugGeography of EEA or not EEA.
#if defined(MENGINE_DEBUG)
    UMPDebugSettings *debugSettings = [[UMPDebugSettings alloc] init];
    debugSettings.geography = UMPDebugGeographyEEA;
    //debugSettings.testDeviceIdentifiers = @[@"DB1869F9-B9D0-4D84-B2CB-F63F249E58C9"];
    parameters.debugSettings = debugSettings;
#endif

    __weak iOSUserMessagingPlatformPlugin * weakSelf = self;

    [UMPConsentInformation.sharedInstance requestConsentInfoUpdateWithParameters:parameters completionHandler:^(NSError * _Nullable _error) {
        iOSUserMessagingPlatformPlugin * strongSelf = weakSelf;

        if (strongSelf == nil) {
            return;
        }

        if (_error != nil) {
            IOS_LOGGER_WARNING(@"[UMP] requestConsentInfoUpdate error: %@", _error);

            [strongSelf completedConsent:_error];

            return;
        }

        if (UMPConsentInformation.sharedInstance.consentStatus == UMPConsentStatusRequired) {
            [strongSelf notifyTransparencyConsent:nil];
        }

        [iOSDetail addDidBecomeActiveOperationWithCompletion:^(void (^ _Nonnull _completion)(void)) {
            iOSUserMessagingPlatformPlugin * strongSelf2 = weakSelf;

            if (strongSelf2 == nil) {
                _completion();
                return;
            }

            UIViewController * rootVC = [iOSDetail getRootViewController];

            [UMPConsentForm loadAndPresentIfRequiredFromViewController:rootVC completionHandler:^(NSError * _Nullable _loadError) {
                if (_loadError != nil) {
                    IOS_LOGGER_WARNING(@"[UMP] loadAndPresentIfRequiredFromViewController error: %@", _loadError);

                    [strongSelf2 completedConsent:_loadError];
                    _completion();

                    return;
                }

                IOS_LOGGER_MESSAGE(@"[UMP] loadAndPresentIfRequiredFromViewController completed");

                [strongSelf2 completedConsent:nil];
                _completion();
            }];
        }];
    }];

}

- (BOOL)isComplete {
    return self.m_completed;
}

- (iOSUserMessagingPlatformConsentState)getConsentState {
    return self.m_consentState;
}

- (void)retryConsent {
    if (self.m_consentState != iOSUserMessagingPlatformConsentStateFailed) {
        return;
    }

    IOS_LOGGER_MESSAGE(@"[UMP] retry consent info update");

    self.m_completed = NO;
    self.m_consentState = iOSUserMessagingPlatformConsentStatePending;

    [AppleDetail addMainQueueOperation:^{
        [self requestConsentInfoUpdate];
    }];
}

@end
