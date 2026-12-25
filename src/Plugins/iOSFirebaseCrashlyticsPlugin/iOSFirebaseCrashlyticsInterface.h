#pragma once

#import "Environment/Apple/AppleIncluder.h"

@protocol iOSFirebaseCrashlyticsInterface <NSObject>

+ (instancetype)sharedInstance;

- (void)log:(NSString *)_message;
- (void)setCustomValue:(NSString *)_value forKey:(NSString *)_key;
- (void)setCustomKeysAndValues:(NSDictionary *)_keysAndValues;
- (void)recordError:(NSString *)_name errorCode:(NSInteger)_code;
- (void)recordError:(NSError *)_error;

@end
