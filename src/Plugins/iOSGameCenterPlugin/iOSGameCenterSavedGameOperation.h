#pragma once

#import "Environment/Apple/AppleIncluder.h"

typedef NS_ENUM( NSInteger, EiOSGameCenterSavedGameAction ) {
    EGCSGA_READ,
    EGCSGA_WRITE,
    EGCSGA_DELETE
};

typedef void (^iOSGameCenterSavedGameResult)(NSString * _status, NSString * _player, NSString * _fingerprint, NSArray<NSString *> * _saves);

@interface iOSGameCenterSavedGameOperation : NSObject

- (instancetype)initWithSlot:(NSString *)_slot owner:(NSString *)_owner action:(EiOSGameCenterSavedGameAction)_action result:(iOSGameCenterSavedGameResult)_result;
- (instancetype)initWithSlot:(NSString *)_slot owner:(NSString *)_owner payload:(NSString *)_payload expectedFingerprint:(NSString *)_expectedFingerprint result:(iOSGameCenterSavedGameResult)_result;

- (void)start;
- (void)fail:(NSString *)_status;

@end
