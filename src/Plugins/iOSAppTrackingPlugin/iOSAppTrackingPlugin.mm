#import "iOSAppTrackingPlugin.h"

#import "Environment/Apple/AppleDetail.h"
#import "Environment/iOS/iOSApplication.h"
#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSLog.h"
#import "Environment/iOS/iOSAppTrackingTransparencyParam.h"

#include "Kernel/ScriptEmbeddingHelper.h"

#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
#   include "iOSAppTrackingScriptEmbedding.h"
#endif

#import <AppTrackingTransparency/AppTrackingTransparency.h>
#import <AdSupport/AdSupport.h>

#define IDFA_NOT_DETERMINED @"00000000-0000-0000-0000-000000000000"

@implementation iOSAppTrackingPlugin

- (instancetype)init {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_status = EAATA_NOT_DETERMINED;
    self.m_authorizationState = iOSAppTrackingAuthorizationStatePending;
    self.m_requestInProgress = NO;
    self.m_idfa = IDFA_NOT_DETERMINED;

    return self;
}

- (BOOL)isAttributionAllowed {
    iOSTransparencyConsentParam * consent = [iOSApplication.sharedInstance getTransparencyConsent];

    if ([consent getConsentAttribution] == NO) {
        return NO;
    }

    return YES;
}

- (void)updateTrackingStatus:(ATTrackingManagerAuthorizationStatus)_status state:(iOSAppTrackingAuthorizationState)_state {
    switch (_status) {
        case ATTrackingManagerAuthorizationStatusAuthorized: {
            self.m_status = EAATA_AUTHORIZED;

            self.m_idfa = [self isAttributionAllowed] == YES ? [iOSAppTrackingPlugin makeIDFA] : IDFA_NOT_DETERMINED;
        }break;
        case ATTrackingManagerAuthorizationStatusDenied: {
            self.m_status = EAATA_DENIED;
            self.m_idfa = IDFA_NOT_DETERMINED;
        }break;
        case ATTrackingManagerAuthorizationStatusNotDetermined: {
            self.m_status = EAATA_NOT_DETERMINED;
            self.m_idfa = IDFA_NOT_DETERMINED;
        }break;
        case ATTrackingManagerAuthorizationStatusRestricted: {
            self.m_status = EAATA_RESTRICTED;
            self.m_idfa = IDFA_NOT_DETERMINED;
        }break;
    }

    self.m_authorizationState = _state;

    iOSAppTrackingTransparencyParam * tracking = [[iOSAppTrackingTransparencyParam alloc] init];
    tracking.APPTRACKINGTRANSPARENCY_AUTHORIZATION = self.m_status;
    tracking.APPTRACKINGTRANSPARENCY_IDFA = self.m_idfa;

    [iOSDetail appTrackingTransparency:tracking];
}

#pragma mark - iOSAppTrackingInterface

+ (instancetype)sharedInstance {
    static iOSAppTrackingPlugin * sharedInstance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        sharedInstance = [iOSDetail getPluginDelegateOfClass:[iOSAppTrackingPlugin class]];
    });
    return sharedInstance;
}

+ (NSString *)makeIDFA {
    NSUUID * idfa_uuid = [iOSDetail getAdIdentifier];

    if (idfa_uuid == nil) {
        return IDFA_NOT_DETERMINED;
    }

    NSString * idfa = [idfa_uuid UUIDString];

    return idfa;
}

- (void)authorization {
    if ([self isAttributionAllowed] == NO) {
        return;
    }

    if (self.m_requestInProgress == YES) {
        return;
    }

    self.m_authorizationState = iOSAppTrackingAuthorizationStatePending;
    IOS_LOGGER_MESSAGE( @"request app tracking authorization" );

    ATTrackingManagerAuthorizationStatus currentStatus = [ATTrackingManager trackingAuthorizationStatus];

    if (currentStatus != ATTrackingManagerAuthorizationStatusNotDetermined) {
        [self updateTrackingStatus:currentStatus state:iOSAppTrackingAuthorizationStateCompleted];

        return;
    }

    __weak iOSAppTrackingPlugin * weakSelf = self;
    self.m_requestInProgress = YES;

    [iOSDetail addDidBecomeActiveOperationWithCompletion:^(void (^ _Nonnull _completion)(void)) {
        iOSAppTrackingPlugin * strongSelf = weakSelf;

        if (strongSelf == nil) {
            _completion();
            return;
        }

        if ([strongSelf isAttributionAllowed] == NO) {
            strongSelf.m_requestInProgress = NO;
            _completion();

            return;
        }

        ATTrackingManagerAuthorizationStatus status = [ATTrackingManager trackingAuthorizationStatus];

        if (status != ATTrackingManagerAuthorizationStatusNotDetermined) {
            strongSelf.m_requestInProgress = NO;
            [strongSelf updateTrackingStatus:status state:iOSAppTrackingAuthorizationStateCompleted];
            _completion();
            return;
        }

        [strongSelf requestAuthorizationWithCompletion:_completion];
    }];
}

- (void)requestAuthorizationWithCompletion:(void (^ _Nonnull)(void))_completion {
    IOS_LOGGER_MESSAGE( @"requesting ATT authorization dialog" );

    [ATTrackingManager requestTrackingAuthorizationWithCompletionHandler:^(ATTrackingManagerAuthorizationStatus _status) {
        IOS_LOGGER_MESSAGE( @"app tracking authorization status: %lu", _status );

        [AppleDetail addMainQueueOperation:^{
            self.m_requestInProgress = NO;

            iOSAppTrackingAuthorizationState state = _status == ATTrackingManagerAuthorizationStatusNotDetermined
                ? iOSAppTrackingAuthorizationStateFailed
                : iOSAppTrackingAuthorizationStateCompleted;
            [self updateTrackingStatus:_status state:state];

            _completion();
        }];
    }];
}

- (EiOSAppTrackingAuthorization)getAuthorizationStatus {
    return self.m_status;
}

- (iOSAppTrackingAuthorizationState)getAuthorizationState {
    return self.m_authorizationState;
}

- (NSString *)getIDFA {
    if ([self isTrackingAllowed] == NO) {
        return IDFA_NOT_DETERMINED;
    }

    return self.m_idfa;
}

- (BOOL)isTrackingAllowed {
    if ([self isAttributionAllowed] == NO) {
        return NO;
    }

    if (ATTrackingManager.trackingAuthorizationStatus != ATTrackingManagerAuthorizationStatusAuthorized) {
        return NO;
    }

    return YES;
}

#pragma mark - iOSPluginTransparencyConsentDelegateInterface

- (void)onTransparencyConsent:(iOSTransparencyConsentParam *)_consent {
    if ([_consent getConsentAttribution] == NO) {
        self.m_idfa = IDFA_NOT_DETERMINED;

        if ([_consent canRequestAds] == NO) {
            return;
        }

        // AdMob also waits for the ATT callback when it can only request ads without tracking.
        ATTrackingManagerAuthorizationStatus status = [ATTrackingManager trackingAuthorizationStatus];
        [self updateTrackingStatus:status state:iOSAppTrackingAuthorizationStateCompleted];

        return;
    }

    [self authorization];
}

#pragma mark - iOSPluginInterface

- (void)onRunBegin {
#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    Mengine::Helper::addScriptEmbedding<Mengine::iOSAppTrackingScriptEmbedding>( MENGINE_DOCUMENT_FUNCTION );
#endif
}

- (void)onStopEnd {
#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    Mengine::Helper::removeScriptEmbedding<Mengine::iOSAppTrackingScriptEmbedding>();
#endif
}

- (BOOL)application:(UIApplication *)_application didFinishLaunchingWithOptions:(NSDictionary *)_launchOptions {

    return YES;
}

@end
