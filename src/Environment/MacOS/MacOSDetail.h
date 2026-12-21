#pragma once

#import "Environment/Apple/AppleLogRecordParam.h"
#import "Environment/MacOS/MacOSMainApplicationDelegateInterface.h"

@interface MacOSDetail : NSObject

+ (id<MacOSMainApplicationDelegateInterface> _Nullable)getMainApplicationDelegate;

+ (void)log:(AppleLogRecordParam * _Nonnull)_record;
+ (void)forwardLogToEngine:(AppleLogRecordParam * _Nonnull)_record;

@end
