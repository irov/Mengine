#pragma once

#import "Environment/Apple/AppleIncluder.h"

@class iOSGameCenterSavedGameOperation;

@protocol iOSGameCenterConnectCallbackInterface <NSObject>
- (void)oniOSGameCenterAuthenticate:(BOOL)_successful;
- (void)oniOSGameCenterSynchronize:(BOOL)_successful;
@end

@protocol iOSGameCenterInterface <NSObject>

+ (instancetype)sharedInstance;

- (void)connect:(id<iOSGameCenterConnectCallbackInterface>)_callback;
- (BOOL)isConnect;
- (BOOL)isSynchronized;

- (void)requestSavedGame:(iOSGameCenterSavedGameOperation *)_request interactive:(BOOL)_interactive;

- (BOOL)requestIdentityVerificationSignature:(void(^)(NSError *, NSString *, NSURL *, NSData *, NSData *, uint64_t))_handler;

- (BOOL)reportAchievement:(NSString *)_identifier percent:(double)_percent response:(void(^)(BOOL))_handler;
- (BOOL)checkAchievement:(NSString *)_identifier;

- (BOOL)login:(void(^)(NSError *))_handler;
- (BOOL)loadCompletedAchievements:(void(^)(NSError *, NSArray*))_handler;
- (BOOL)resetAchievements:(void(^)(NSError * _error))_handler;

- (BOOL)reportScore:(NSString *)_identifier score:(int64_t)_score response:(void(^)(NSError *))_handler;
- (BOOL)reportAchievementIdentifier:(NSString *)_identifier percentComplete:(double)_percent withBanner:(BOOL)_banner response:(void(^)(NSError *))_handler;

@end
