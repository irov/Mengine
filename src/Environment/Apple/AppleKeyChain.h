#pragma once

#import "Environment/Apple/AppleIncluder.h"

@interface AppleKeyChain : NSObject

+ (BOOL)setDataForKey:(NSString *)_key data:(NSData *)_data;
+ (NSData *)getDataForKey:(NSString *)_key;

+ (BOOL)setStringForKey:(NSString *)_key value:(NSString *)_value;
+ (NSString *)getStringForKey:(NSString *)_key defaultValue:(NSString *)_defaultValue;

+ (BOOL)setBooleanForKey:(NSString *)_key value:(BOOL)_value;
+ (BOOL)getBooleanForKey:(NSString *)_key defaultValue:(BOOL)_defaultValue;

+ (BOOL)setIntegerForKey:(NSString *)_key value:(NSInteger)_value;
+ (NSInteger)getIntegerForKey:(NSString *)_key defaultValue:(NSInteger)_defaultValue;

+ (BOOL)setDoubleForKey:(NSString *)_key value:(double)_value;
+ (double)getDoubleForKey:(NSString *)_key defaultValue:(double)_defaultValue;

+ (BOOL)setTimeIntervalForKey:(NSString *)_key value:(NSTimeInterval)_value;
+ (NSTimeInterval)getTimeIntervalForKey:(NSString *)_key defaultValue:(NSTimeInterval)_defaultValue;

+ (BOOL)setSetForKey:(NSString *)_key value:(NSSet *)_value;
+ (NSSet *)getSetForKey:(NSString *)_key;

+ (BOOL)hasKey:(NSString *)_key;
+ (BOOL)removeKey:(NSString *)_key;

+ (BOOL)clear;

@end
