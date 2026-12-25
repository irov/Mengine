#pragma once

#import "Environment/Apple/AppleIncluder.h"
#import "Environment/iOS/iOSTransparencyConsentParam.h"

#import <UIKit/UIKit.h>

@interface iOSApplication : NSObject

+ (instancetype _Nonnull)sharedInstance;

- (BOOL)didFinishLaunchingWithOptions:(nullable NSDictionary<UIApplicationLaunchOptionsKey, id> *)_launchOptions;

- (iOSTransparencyConsentParam * _Nonnull)getTransparencyConsent;
- (BOOL)hasTransparencyConsentProvider;
- (void)updateCachedTransparencyConsent:(iOSTransparencyConsentState)_state;
- (void)updateTransparencyConsent:(iOSTransparencyConsentState)_state;

- (void)setUserId:(NSString * _Nonnull)_userId;
- (void)removeUserData;
- (BOOL)removeUserDataForAccountDeletion;
- (BOOL)hasAccountDeletionRestart;
- (BOOL)clearAccountDeletionRestart;

- (NSString * _Nonnull)getInstallId;
- (NSInteger)getInstallTimestamp;
- (NSString * _Nonnull)getInstallVersion;
- (NSInteger)getInstallRND;
- (NSInteger)getSessionIndex;
- (NSString * _Nonnull)getSessionId;
- (NSInteger)getSessionTimestamp;
- (NSInteger)getSessionRND;
- (NSInteger)getSessionDateYear;
- (NSInteger)getSessionDateMonth;
- (NSInteger)getSessionDateDay;
- (NSInteger)getSessionDateHour;
- (NSInteger)getSessionDateWeekday;
- (NSInteger)getSessionGap;

- (NSInteger)getPlayTime;
- (void)startPlayTime;
- (void)stopPlayTime;

- (NSString * _Nonnull)getUserId;

@property (nonatomic, strong) NSString * _Nonnull m_installId;
@property (nonatomic) NSInteger m_installTimestamp;
@property (nonatomic, strong) NSString * _Nonnull m_installVersion;
@property (nonatomic) NSInteger m_installRND;
@property (nonatomic) NSInteger m_sessionIndex;
@property (nonatomic, strong) NSString * _Nonnull m_sessionId;
@property (nonatomic) NSInteger m_sessionTimestamp;
@property (nonatomic) NSInteger m_sessionRND;
@property (nonatomic, copy) NSDateComponents * _Nonnull m_sessionDate;
@property (nonatomic) NSInteger m_sessionGap;

@property (nonatomic, strong) NSString * _Nonnull m_userId;

@end
