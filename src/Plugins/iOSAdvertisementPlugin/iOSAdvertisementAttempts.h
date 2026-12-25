#pragma once

#import "Environment/Apple/AppleIncluder.h"

@interface iOSAdvertisementAttempts : NSObject

- (instancetype)initWithPreferenceKey:(NSString *)_preferenceKey;

- (NSInteger)getAttempts;
- (NSInteger)incrementAttempts;
- (void)save;

@end
