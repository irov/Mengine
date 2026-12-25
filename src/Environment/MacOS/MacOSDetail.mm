#import "MacOSDetail.h"

#import "Environment/Apple/AppleDetail.h"
#import "Environment/Apple/AppleLog.h"

#import <AppKit/AppKit.h>

@implementation MacOSDetail

+ (id<MacOSMainApplicationDelegateInterface>)getMainApplicationDelegate {
    id<MacOSMainApplicationDelegateInterface> delegate = (id<MacOSMainApplicationDelegateInterface>)NSApp.delegate;

    return delegate;
}

+ (BOOL)createProxyDelegates:(NSMutableArray<id<MacOSProxyApplicationDelegateInterface>> *)_delegates classNames:(NSArray<NSString *> *)_classNames error:(NSString **)_error {
    for (NSString * className in _classNames) {
        Class clazz = NSClassFromString( className );

        if (clazz == nil) {
            *_error = [NSString stringWithFormat:@"Invalid found application delegate: %@", className];

            return NO;
        }

        id<MacOSProxyApplicationDelegateInterface> delegate = [[clazz alloc] init];

        if (delegate == nil) {
            *_error = [NSString stringWithFormat:@"Invalid create application delegate: %@", className];

            return NO;
        }

        if ([delegate application] == NO) {
            *_error = [NSString stringWithFormat:@"Invalid initialize application delegate: %@", className];

            return NO;
        }

        [_delegates addObject:delegate];
    }

    return YES;
}

+ (void)log:(AppleLogRecordParam *)_record {
    [AppleLog withRecord:_record];

    [AppleDetail addMainQueueOperation:^{
        id<MacOSMainApplicationDelegateInterface> delegate = [MacOSDetail getMainApplicationDelegate];

        if ([delegate respondsToSelector:@selector(eventLog:)] == NO) {
            return;
        }

        [delegate eventLog:_record];
    }];
}

@end
