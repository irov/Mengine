#pragma once

#import "Environment/Apple/AppleLogRecordParam.h"
#import "Environment/MacOS/MacOSMainApplicationDelegateInterface.h"
#import "Environment/MacOS/MacOSProxyApplicationDelegateInterface.h"

@interface MacOSDetail : NSObject

+ (id<MacOSMainApplicationDelegateInterface> _Nullable)getMainApplicationDelegate;

+ (BOOL)createProxyDelegates:(NSMutableArray<id<MacOSProxyApplicationDelegateInterface>> * _Nonnull)_delegates classNames:(NSArray<NSString *> * _Nonnull)_classNames error:(NSString * _Nullable * _Nonnull)_error;

+ (void)log:(AppleLogRecordParam * _Nonnull)_record;

@end
