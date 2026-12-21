#pragma once

#import "Environment/Apple/AppleIncluder.h"

@class AppleLogRecordParam;

@protocol MacOSMainApplicationDelegateInterface <NSObject>

- (void)eventLog:(AppleLogRecordParam * _Nonnull)_record;

@end
