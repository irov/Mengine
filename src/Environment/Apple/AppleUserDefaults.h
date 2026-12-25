#pragma once

#import "Environment/Apple/AppleIncluder.h"

@interface AppleUserDefaults : NSObject

+ (BOOL)setStringForKey:(NSString *)_key value:(NSString *)_value;
+ (NSString *)getStringForKey:(NSString *)_key defaultValue:(NSString *)_defaultValue;

+ (BOOL)setBooleanForKey:(NSString *)_key value:(BOOL)_value;
+ (BOOL)getBooleanForKey:(NSString *)_key defaultValue:(BOOL)_defaultValue;

+ (BOOL)setIntegerForKey:(NSString *)_key value:(NSInteger)_value;
+ (NSInteger)getIntegerForKey:(NSString *)_key defaultValue:(NSInteger)_defaultValue;
+ (BOOL)addIntegerForKey:(NSString *)_key value:(NSInteger)_value;

+ (BOOL)hasKey:(NSString *)_key;
+ (BOOL)removeKey:(NSString *)_key;

+ (BOOL)clear;

@end
