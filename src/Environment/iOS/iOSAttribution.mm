#import "iOSAttribution.h"

#import "Environment/Apple/AppleDetail.h"
#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSUIMainApplicationDelegateInterface.h"

@implementation iOSAttribution

+ (void)setAttribution:(NSString *)_name value:(id)_value {
    id attributionValue = _value ?: NSNull.null;

    [AppleDetail addMainQueueOperation:^{
        NSObject<iOSUIMainApplicationDelegateInterface> * delegate = [iOSDetail getUIMainApplicationDelegate];

        [delegate eventAttribution:_name value:attributionValue];
    }];
}

@end
