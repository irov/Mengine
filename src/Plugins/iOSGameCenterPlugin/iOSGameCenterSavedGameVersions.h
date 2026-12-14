#pragma once

#import "Environment/Apple/AppleIncluder.h"

@class GKSavedGame;

@interface iOSGameCenterSavedGameVersions : NSObject

+ (NSArray<GKSavedGame *> *)gamesForSlot:(NSString *)_name games:(NSArray<GKSavedGame *> *)_games;
+ (NSString *)hashData:(NSData *)_data;

- (instancetype)initWithSlot:(NSString *)_name games:(NSArray<GKSavedGame *> *)_games contents:(NSArray<NSData *> *)_contents;

- (NSString *)getFingerprint;
- (NSArray<NSString *> *)getSaves;
- (NSString *)makeVersionName;
- (NSArray<NSString *> *)getVersionNames;

@end
