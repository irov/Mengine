#pragma once

#import "Environment/Apple/AppleIncluder.h"

@protocol iOSFirebaseRemoteConfigInterface <NSObject>

+ (instancetype)sharedInstance;

- (BOOL)hasRemoteConfig:(NSString *)_key;
- (NSDictionary *)getRemoteConfigValue:(NSString *)_key;

@end
