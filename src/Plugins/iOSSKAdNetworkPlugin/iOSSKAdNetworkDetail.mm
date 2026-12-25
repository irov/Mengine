#import "iOSSKAdNetworkDetail.h"

#import <StoreKit/SKAdNetwork.h>
#import <StoreKit/SKANError.h>

@implementation iOSSKAdNetworkDetail

+ (NSString *)getSKAdNetworkCoarseConversionValue:(NSString *)_coarseValue {
    if (@available(iOS 16.1, *)) {
        if ([_coarseValue isEqualToString:@"low"]) {
            return SKAdNetworkCoarseConversionValueLow;
        } else if ([_coarseValue isEqualToString:@"medium"]) {
            return SKAdNetworkCoarseConversionValueMedium;
        } else if ([_coarseValue isEqualToString:@"high"]) {
            return SKAdNetworkCoarseConversionValueHigh;
        } else {
            return nil;
        }
    } else {
        return nil;
    }
}

+ (void)registerAppForAdNetworkAttribution:(NSString *)_coarseValue
                         completionHandler:(void (^)(NSError *_error))_completion {
    if (@available(iOS 16.1, *)) {
        NSString *coarseConversionValue = [iOSSKAdNetworkDetail getSKAdNetworkCoarseConversionValue:_coarseValue];
        [SKAdNetwork updatePostbackConversionValue:0
                                       coarseValue:coarseConversionValue
                                        lockWindow:NO
                                 completionHandler:_completion];
    } else {
        [SKAdNetwork updatePostbackConversionValue:0
                                 completionHandler:_completion];
    }
}

+ (void)updatePostbackConversionValue:(NSInteger)_fineValue
                          coarseValue:(NSString *)_coarseValue
                           lockWindow:(BOOL)_lockWindow
                    completionHandler:(void (^)(NSError *_error))_completion {
    if (@available(iOS 16.1, *)) {
        NSString *coarseConversionValue = [iOSSKAdNetworkDetail getSKAdNetworkCoarseConversionValue:_coarseValue];
        [SKAdNetwork updatePostbackConversionValue:_fineValue
                                       coarseValue:coarseConversionValue
                                        lockWindow:_lockWindow
                                 completionHandler:_completion];
    } else {
        [SKAdNetwork updatePostbackConversionValue:_fineValue
                                 completionHandler:_completion];
    }
}

+ (BOOL)isPostbackConversionUnknownError:(NSError *)_error {
    if (_error.code == SKANErrorUnknown) {
        return YES;
    }

    return NO;
}

@end
