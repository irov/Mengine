#import "iOSAnalytics.h"

#import "Environment/Apple/AppleDetail.h"

#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSAnalyticsEventCategory.h"

@implementation iOSAnalytics

+ (void)event:(NSString * _Nonnull)_event category:(iOSAnalyticsEventCategory)_category params:(NSDictionary * _Nonnull)_params {
    [AppleDetail addMainQueueOperation:^{
        NSObject<iOSUIMainApplicationDelegateInterface> * delegate = [iOSDetail getUIMainApplicationDelegate];
        
        [delegate eventAnalytic:_event category:_category params:_params];
    }];
}

+(void)eventSystem:(NSString * _Nonnull)_event params:(NSDictionary * _Nonnull)_params {
    [iOSAnalytics event:_event category:iOSAnalyticsEventCategory_System params:_params];
}

+(void)eventCustom:(NSString * _Nonnull)_event params:(NSDictionary * _Nonnull)_params {
    [iOSAnalytics event:_event category:iOSAnalyticsEventCategory_Custom params:_params];
}

+ (void)screen:(NSString * _Nonnull)_name type:(NSString * _Nonnull)_type {
    [AppleDetail addMainQueueOperation:^{
        NSObject<iOSUIMainApplicationDelegateInterface> * delegate = [iOSDetail getUIMainApplicationDelegate];
        
        [delegate eventAnalyticScreen:_name type:_type];
    }];
}

+ (void)flush {
    [AppleDetail addMainQueueOperation:^{
        NSObject<iOSUIMainApplicationDelegateInterface> * delegate = [iOSDetail getUIMainApplicationDelegate];
        
        [delegate eventAnalyticFlush];
    }];
}

@end
