#pragma once

#import "Environment/Apple/AppleIncluder.h"
#import "Environment/iOS/iOSAnalyticsEventCategory.h"

@protocol iOSPluginAnalyticDelegateInterface <NSObject>

- (void)onAnalyticEvent:(NSString * _Nonnull)_event category:(iOSAnalyticsEventCategory)_category params:(NSDictionary * _Nonnull)_params;
- (void)onAnalyticScreen:(NSString * _Nonnull)_screen type:(NSString * _Nonnull)_type;
- (void)onAnalyticFlush;

@end
