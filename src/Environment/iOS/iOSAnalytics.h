#pragma once

#import "Environment/Apple/AppleIncluder.h"
#import "Environment/iOS/iOSAnalyticsEventCategory.h"

@interface iOSAnalytics : NSObject

+(void)event:(NSString * _Nonnull)_event category:(iOSAnalyticsEventCategory)_category params:(NSDictionary * _Nonnull)_params;
+(void)eventSystem:(NSString * _Nonnull)_event params:(NSDictionary * _Nonnull)_params;
+(void)eventCustom:(NSString * _Nonnull)_event params:(NSDictionary * _Nonnull)_params;
+(void)screen:(NSString * _Nonnull)_name type:(NSString * _Nonnull)_type;
+(void)flush;

@end
