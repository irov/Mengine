#pragma once

#import "Environment/Apple/AppleLogRecordParam.h"

@class SentryOptions;

@interface AppleSentry : NSObject

+ (void)configureOptions:(SentryOptions * _Nonnull)_options dsn:(NSString * _Nonnull)_dsn;
+ (void)captureRecord:(AppleLogRecordParam * _Nonnull)_record;

@end
