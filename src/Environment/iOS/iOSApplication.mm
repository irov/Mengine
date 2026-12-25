#import "iOSApplication.h"

#import "Environment/Apple/AppleKeyChain.h"
#import "Environment/Apple/AppleUserDefaults.h"
#import "Environment/Apple/AppleDetail.h"

#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSPluginTransparencyConsentProviderInterface.h"

static NSString * const kMengineAccountDeletionRestartKey = @"mengine.app.account_deletion_restart";
static NSString * const kMenginePlayTimeKey = @"mengine.app.play_time";

@interface iOSApplication ()
@property (atomic, strong) iOSTransparencyConsentParam * m_transparencyConsent;
@end

@implementation iOSApplication {
    NSInteger m_playTime;
    NSInteger m_playTimeStarted;
}

+ (instancetype)sharedInstance {
    static iOSApplication * sharedInstance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        sharedInstance = [[iOSApplication alloc] init];
        sharedInstance->m_playTime = [AppleUserDefaults getIntegerForKey:kMenginePlayTimeKey defaultValue:0];
        sharedInstance->m_playTimeStarted = -1;
    });
    return sharedInstance;
}

- (BOOL)didFinishLaunchingWithOptions:(nullable NSDictionary<UIApplicationLaunchOptionsKey, id> *)_launchOptions {
    iOSTransparencyConsentState consentState = [self hasTransparencyConsentProvider] == YES
        ? iOSTransparencyConsentStatePending
        : iOSTransparencyConsentStateNoProvider;
    [self updateTransparencyConsent:consentState];

    NSInteger session_timestamp = [AppleDetail getTimestamp];
    //ToDo remove install_key
    NSString * old_install_id = [AppleKeyChain getStringForKey:@"mengine.app.install_key" defaultValue:nil];
    NSString * install_id = [AppleKeyChain getStringForKey:@"mengine.app.install_id" defaultValue:old_install_id];
    NSInteger install_timestamp = [AppleKeyChain getIntegerForKey:@"mengine.app.install_timestamp" defaultValue:-1];
    NSString * install_version = [AppleKeyChain getStringForKey:@"mengine.app.install_version" defaultValue:nil];
    NSInteger install_rnd = [AppleKeyChain getIntegerForKey:@"mengine.app.install_rnd" defaultValue:-1];
    NSInteger session_index = [AppleKeyChain getIntegerForKey:@"mengine.app.session_index" defaultValue:0];
    NSInteger previous_session_timestamp = [AppleKeyChain getIntegerForKey:@"mengine.app.session_timestamp" defaultValue:0];
    //ToDo remove session_id
    NSString * session_id = [AppleKeyChain getStringForKey:@"mengine.session_id" defaultValue:nil];
    NSString * user_id = [AppleKeyChain getStringForKey:@"mengine.app.user_id" defaultValue:session_id];
    
    if (install_id == nil) {
        NSString * randomHex = [AppleDetail getRandomHexString:32];
        
#if defined(MENGINE_DEBUG)
        install_id = [@"MDIK" stringByAppendingString:randomHex];
#else
        install_id = [@"MRIK" stringByAppendingString:randomHex];
#endif
        
        install_timestamp = [AppleDetail getTimestamp];
        install_version = [iOSDetail getBuildVersion];
        install_rnd = [AppleDetail getSecureRandomInteger];
                
        [AppleKeyChain setStringForKey:@"mengine.app.install_id" value:install_id];
        [AppleKeyChain setIntegerForKey:@"mengine.app.install_timestamp" value:install_timestamp];
        [AppleKeyChain setStringForKey:@"mengine.app.install_version" value:install_version];
        [AppleKeyChain setIntegerForKey:@"mengine.app.install_rnd" value:install_rnd];
    }
    
    if (user_id == nil) {
        user_id = install_id;
        
        [AppleKeyChain setStringForKey:@"mengine.app.user_id" value:user_id];
    }
    
    NSInteger next_session_index = session_index + 1;
    
    [AppleKeyChain setIntegerForKey:@"mengine.app.session_index" value:next_session_index];
    [AppleKeyChain setIntegerForKey:@"mengine.app.session_timestamp" value:session_timestamp];
    
    self.m_installId = install_id;
    self.m_installTimestamp = install_timestamp;
    self.m_installVersion = install_version;
    self.m_installRND = install_rnd;
    self.m_sessionIndex = session_index;
    self.m_sessionId = [AppleDetail getRandomHexString:32];
    self.m_sessionTimestamp = session_timestamp;
    self.m_sessionRND = [AppleDetail getSecureRandomInteger];

    NSInteger sessionGap = 0;
    if (previous_session_timestamp > 0) {
        sessionGap = [AppleDetail getTimestampOffsetSeconds:session_timestamp baseTimestamp:previous_session_timestamp];
    }

    NSCalendar * sessionCalendar = [[NSCalendar alloc] initWithCalendarIdentifier:NSCalendarIdentifierGregorian];
    sessionCalendar.timeZone = [NSTimeZone timeZoneForSecondsFromGMT:0];
    NSDate * sessionDate = [NSDate dateWithTimeIntervalSince1970:(NSTimeInterval)session_timestamp / 1000.0];
    NSDateComponents * components = [sessionCalendar components:NSCalendarUnitYear | NSCalendarUnitMonth | NSCalendarUnitDay | NSCalendarUnitHour | NSCalendarUnitWeekday fromDate:sessionDate];

    self.m_sessionDate = components;
    self.m_sessionGap = sessionGap;
    
    self.m_userId = user_id;
    
    return YES;
}

- (iOSTransparencyConsentParam *)getTransparencyConsent {
    return self.m_transparencyConsent;
}

- (BOOL)hasTransparencyConsentProvider {
    NSObject<iOSUIMainApplicationDelegateInterface> * delegate = [iOSDetail getUIMainApplicationDelegate];

    if ([delegate conformsToProtocol:@protocol(iOSPluginTransparencyConsentProviderInterface)] == YES) {
        return YES;
    }

    id<iOSPluginTransparencyConsentProviderInterface> provider = [iOSDetail getPluginDelegateOfProtocol:@protocol(iOSPluginTransparencyConsentProviderInterface)];

    return provider != nil;
}

- (void)updateCachedTransparencyConsent:(iOSTransparencyConsentState)_state {
    iOSTransparencyConsentParam * current = self.m_transparencyConsent;

    if ([current isPending] == NO) {
        return;
    }

    if (_state == iOSTransparencyConsentStateNotRequired && [current isEEA] == YES) {
        _state = iOSTransparencyConsentStateAdsOnly;
    }

    [self updateTransparencyConsent:_state];
}

- (void)updateTransparencyConsent:(iOSTransparencyConsentState)_state {
    iOSConsentFlowUserGeography previous = (iOSConsentFlowUserGeography)[AppleKeyChain getIntegerForKey:@"mengine.consent.user_geography" defaultValue:iOSConsentFlowUserGeographyUnknown];
    iOSTransparencyConsentParam * consent = [[iOSTransparencyConsentParam alloc] initWithState:_state previousGeography:previous];
    iOSConsentFlowUserGeography geography = [consent getConsentFlowUserGeography];

    if (geography != previous) {
        [AppleKeyChain setIntegerForKey:@"mengine.consent.user_geography" value:geography];
    }

    self.m_transparencyConsent = consent;

    [AppleDetail addMainQueueOperation:^{
        if (self.m_transparencyConsent != consent) {
            return;
        }

        NSObject<iOSUIMainApplicationDelegateInterface> * delegate = [iOSDetail getUIMainApplicationDelegate];
        [delegate eventTransparencyConsent:consent];
    }];
}

- (void)setUserId:(NSString * _Nonnull)_userId {
    if ([self.m_userId isEqualToString:_userId] == YES) {
        return;
    }
    
    self.m_userId = _userId;
    
    [AppleKeyChain setStringForKey:@"mengine.app.user_id" value:self.m_userId];
    
    iOSUserParam * param = [[iOSUserParam alloc] init];
    param.USER_ID = self.m_userId;
    
    [iOSDetail setUserId:param];
}

- (void)removeUserData {
    m_playTime = 0;
    m_playTimeStarted = -1;

    [AppleKeyChain clear];
    [AppleUserDefaults clear];
    
    [iOSDetail removeUserData];
}

- (BOOL)removeUserDataForAccountDeletion {
    [self removeUserData];

    return [AppleUserDefaults setBooleanForKey:kMengineAccountDeletionRestartKey value:YES];
}

- (BOOL)hasAccountDeletionRestart {
    return [AppleUserDefaults getBooleanForKey:kMengineAccountDeletionRestartKey defaultValue:NO];
}

- (BOOL)clearAccountDeletionRestart {
    return [AppleUserDefaults removeKey:kMengineAccountDeletionRestartKey];
}

- (NSString * _Nonnull)getInstallId {
    return self.m_installId;
}

- (NSInteger)getInstallTimestamp {
    return self.m_installTimestamp;
}

- (NSString * _Nonnull)getInstallVersion {
    return self.m_installVersion;
}

- (NSInteger)getInstallRND {
    return self.m_installRND;
}

- (NSInteger)getSessionIndex {
    return self.m_sessionIndex;
}

- (NSString * _Nonnull)getSessionId {
    return self.m_sessionId;
}

- (NSInteger)getSessionTimestamp {
    return self.m_sessionTimestamp;
}

- (NSInteger)getSessionRND {
    return self.m_sessionRND;
}

- (NSInteger)getSessionDateYear {
    return self.m_sessionDate.year;
}

- (NSInteger)getSessionDateMonth {
    return self.m_sessionDate.month;
}

- (NSInteger)getSessionDateDay {
    return self.m_sessionDate.day;
}

- (NSInteger)getSessionDateHour {
    return self.m_sessionDate.hour;
}

- (NSInteger)getSessionDateWeekday {
    return (self.m_sessionDate.weekday + 5) % 7 + 1;
}

- (NSInteger)getSessionGap {
    return self.m_sessionGap;
}

- (NSInteger)getPlayTime {
    if (m_playTimeStarted == -1) {
        return m_playTime;
    }

    NSInteger now = [AppleDetail getUptimeTimestamp];
    NSInteger elapsedTime = now - m_playTimeStarted;
    NSInteger playTime = m_playTime + elapsedTime;

    return playTime;
}

- (void)startPlayTime {
    if (m_playTimeStarted != -1) {
        return;
    }

    m_playTimeStarted = [AppleDetail getUptimeTimestamp];
}

- (void)stopPlayTime {
    if (m_playTimeStarted == -1) {
        return;
    }

    NSInteger now = [AppleDetail getUptimeTimestamp];
    NSInteger elapsedTime = now - m_playTimeStarted;
    m_playTimeStarted = -1;
    m_playTime += elapsedTime;

    [AppleUserDefaults addIntegerForKey:kMenginePlayTimeKey value:elapsedTime];
}

- (NSString * _Nonnull)getUserId {
    return self.m_userId;
}

@end
