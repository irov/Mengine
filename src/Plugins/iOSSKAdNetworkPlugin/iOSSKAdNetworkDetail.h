#pragma once

#import "Environment/Apple/AppleIncluder.h"

@interface iOSSKAdNetworkDetail : NSObject

+ (void)registerAppForAdNetworkAttribution:(NSString *)_coarseValue
                         completionHandler:(void (^)(NSError *_error))_completion;

+ (void)updatePostbackConversionValue:(NSInteger)_fineValue
                          coarseValue:(NSString *)_coarseValue
                           lockWindow:(BOOL)_lockWindow
                    completionHandler:(void (^)(NSError *_error))_completion;

+ (BOOL)isPostbackConversionUnknownError:(NSError *)_error;
@end
