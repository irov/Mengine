#import "iOSUIApplicationDelegate.h"

#import <UIKit/UIKit.h>

int main(int _argc, char * _argv[]) {
    NSLog(@"🟢 Launch Mengine application");

    int result;
    
    @autoreleasepool {
        @try {
            result = UIApplicationMain(_argc, _argv, nil, NSStringFromClass([iOSUIApplicationDelegate class]));
        } @catch (NSException * ex) {
            result = EXIT_FAILURE;
            
            NSLog(@"🔴 [ERROR] Exception Mengine application: %@ [%@]", ex.description, ex.reason);
        }
    }
    
    NSLog(@"🟢 Finish Mengine application: %d", result);
    
    return result;
}
