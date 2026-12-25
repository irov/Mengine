#import "iOSDetail.h"
#import "iOSToastView.h"

#import "Environment/Apple/AppleLog.h"
#import "Environment/Apple/AppleDetail.h"

#import <AdSupport/ASIdentifierManager.h>
#import <AppTrackingTransparency/AppTrackingTransparency.h>

@implementation iOSDetail

+ (NSString * _Nonnull)getBuildNumber {
    NSString * number = [[NSBundle mainBundle] objectForInfoDictionaryKey:@"CFBundleVersion"];

    return number;
}

+ (NSString * _Nonnull)getBuildVersion {
    NSString * version = [[NSBundle mainBundle] objectForInfoDictionaryKey:@"CFBundleShortVersionString"];

    return version;
}

+ (NSString *) getDeviceId {
    NSString * deviceId = [[[UIDevice currentDevice] identifierForVendor] UUIDString];

    return deviceId;
}

+ (NSString *) getDeviceName {
    NSString * deviceName = [[UIDevice currentDevice] name];

    return deviceName;
}

+ (NSString *) getDeviceModel {
    NSString * deviceModel = [[UIDevice currentDevice] model];

    return deviceModel;
}

+ (NSString * _Nonnull)getSystemVersion {
    NSString * systemVersion = [[UIDevice currentDevice] systemVersion];

    return systemVersion;
}

+ (BOOL) isAppTrackingTransparencyAllowed {
    return ATTrackingManager.trackingAuthorizationStatus == ATTrackingManagerAuthorizationStatusAuthorized;
}

+ (NSString *) getIDFA {
    NSUUID * idfa_uuid = [iOSDetail getAdIdentifier];

    if (idfa_uuid == nil) {
        return nil;
    }

    NSString * idfa = [idfa_uuid UUIDString];

    return idfa;
}
//////////////////////////////////////////////////////////////////////////
+ (BOOL) isValidIDFA {
    NSUUID * idfa_uuid = [iOSDetail getAdIdentifier];

    if (idfa_uuid == nil) {
        return NO;
    }

    NSString * idfa = [idfa_uuid UUIDString];

    if ([idfa isEqualToString:@"00000000-0000-0000-0000-000000000000"] == YES) {
        return NO;
    }

    return YES;
}

+ (UIWindow *) getRootWindow {
    UIApplication * application = [UIApplication sharedApplication];
    UIWindow * window = nil;

    NSSet<UIScene *> * connectedScenes = application.connectedScenes;

    for (UIScene * scene in connectedScenes) {
        if ([scene isKindOfClass:[UIWindowScene class]] == NO) {
            continue;
        }

        UIWindowScene * windowScene = (UIWindowScene *)scene;

        if (windowScene.activationState != UISceneActivationStateForegroundActive) {
            continue;
        }

        for (UIWindow * candidateWindow in windowScene.windows) {
            if (candidateWindow.isKeyWindow == YES) {
                return candidateWindow;
            }

            if (window == nil && candidateWindow.hidden == NO) {
                window = candidateWindow;
            }
        }
    }

    if (window != nil) {
        return window;
    }

    for (UIScene * scene in connectedScenes) {
        if ([scene isKindOfClass:[UIWindowScene class]] == NO) {
            continue;
        }

        UIWindowScene * windowScene = (UIWindowScene *)scene;

        if (windowScene.activationState != UISceneActivationStateForegroundInactive) {
            continue;
        }

        for (UIWindow * candidateWindow in windowScene.windows) {
            if (candidateWindow.isKeyWindow == YES) {
                return candidateWindow;
            }

            if (window == nil && candidateWindow.hidden == NO) {
                window = candidateWindow;
            }
        }
    }

    if (window != nil) {
        return window;
    }

    id<UIApplicationDelegate> delegate = application.delegate;
    window = delegate.window;

    return window;
}

+ (UIView *) getRootView {
    UIWindow * window = [iOSDetail getRootWindow];

    if (window == nil || window.subviews.count == 0) {
        return nil;
    }

    UIView * view = window.subviews.firstObject;

    return view;
}

+ (UIViewController *) getRootViewController {
    UIWindow * window = [iOSDetail getRootWindow];
    UIViewController *viewController = window.rootViewController;

    return viewController;
}

+ (NSUUID *) getAdIdentifier {
    NSUUID * idfa_uuid = [[ASIdentifierManager sharedManager] advertisingIdentifier];

    return idfa_uuid;
}

+ (NSObject<iOSUIMainApplicationDelegateInterface> *) getUIMainApplicationDelegate {
    NSObject<iOSUIMainApplicationDelegateInterface> *delegate = (NSObject<iOSUIMainApplicationDelegateInterface> *)[[UIApplication sharedApplication] delegate];

    return delegate;
}

+ (id _Nullable) getPluginDelegateOfClass:(Class)delegateClass {
    NSObject<iOSUIMainApplicationDelegateInterface> * mainDelegate = [iOSDetail getUIMainApplicationDelegate];
    id pluginDelegate = [mainDelegate getPluginDelegateOfClass:delegateClass];

    return pluginDelegate;
}

+ (id _Nullable) getPluginDelegateOfProtocol:(Protocol *)protocol {
    NSObject<iOSUIMainApplicationDelegateInterface> * mainDelegate = [iOSDetail getUIMainApplicationDelegate];
    id pluginDelegate = [mainDelegate getPluginDelegateOfProtocol:protocol];

    return pluginDelegate;
}

+ (void) setUserId:(iOSUserParam *)userId {
    [AppleDetail addMainQueueOperation:^{
        NSObject<iOSUIMainApplicationDelegateInterface> *delegate = [iOSDetail getUIMainApplicationDelegate];

        [delegate eventSetUserId:userId];
    }];
}

+ (void) removeUserData {
    [AppleDetail addMainQueueOperation:^{
        NSObject<iOSUIMainApplicationDelegateInterface> *delegate = [iOSDetail getUIMainApplicationDelegate];

        [delegate eventRemoveUserData];
    }];
}

+ (void) adRevenue:(iOSAdRevenueParam *)revenue {
    [AppleDetail addMainQueueOperation:^{
        NSObject<iOSUIMainApplicationDelegateInterface> *delegate = [iOSDetail getUIMainApplicationDelegate];

        [delegate eventAdRevenue:revenue];
    }];
}

+ (void) appTrackingTransparency:(iOSAppTrackingTransparencyParam * _Nonnull)tracking {
    [AppleDetail addMainQueueOperation:^{
        NSObject<iOSUIMainApplicationDelegateInterface> * delegate = [iOSDetail getUIMainApplicationDelegate];

        [delegate eventAppTrackingTransparency:tracking];
    }];
}

+ (void) log:(AppleLogRecordParam *)record {
    [AppleLog withRecord:record];

    if (record.LOG_LEVEL == Mengine::LM_FATAL && [NSThread isMainThread] == YES) {
        NSObject<iOSUIMainApplicationDelegateInterface> * delegate = [iOSDetail getUIMainApplicationDelegate];
        [delegate eventLog:record];

        return;
    }

    [AppleDetail addMainQueueOperation:^{
        NSObject<iOSUIMainApplicationDelegateInterface> *delegate = [iOSDetail getUIMainApplicationDelegate];

        [delegate eventLog:record];
    }];
}

+ (void) config:(NSDictionary * _Nonnull)config ids:(NSDictionary * _Nonnull)ids {
    [AppleDetail addMainQueueOperation:^{
        NSObject<iOSUIMainApplicationDelegateInterface> *delegate = [iOSDetail getUIMainApplicationDelegate];

        [delegate eventConfig:config ids:ids];
    }];
}

+ (void) addDidBecomeActiveOperationWithCompletion:(void (^ _Nonnull)(void (^ _Nonnull completion)(void)))block {
    NSObject<iOSUIMainApplicationDelegateInterface> *delegate = [iOSDetail getUIMainApplicationDelegate];

    [delegate addDidBecomeActiveOperationWithCompletion:block];
}

+ (BOOL)hasSystemWindows {
    UIApplication * application = [UIApplication sharedApplication];

    NSMutableArray<UIWindow *> * all_windows = [NSMutableArray array];

    for (UIScene * scene in application.connectedScenes) {
        if (scene.activationState != UISceneActivationStateForegroundActive) {
            continue;
        }

        if ([scene isKindOfClass:[UIWindowScene class]] == NO) {
            continue;
        }

        UIWindowScene * window_scene = (UIWindowScene *)scene;

        for (UIWindow *window in window_scene.windows) {
            if (window.isHidden) {
                continue;
            }

            [all_windows addObject:window];
        }
    }

    if (all_windows.count > 1) {
        return YES;
    }

    UIViewController * view = [iOSDetail getRootViewController];

    if (view == nil) {
        return NO;
    }

    if (view.presentedViewController == nil) {
        return NO;
    }

    return YES;
}

+ (NSString *) pathForTemporaryFileWithPrefix:(NSString *)prefix ext:(NSString *)ext {
    NSString * result;
    CFUUIDRef uuid = CFUUIDCreate(NULL);
    CFStringRef uuidStr = CFUUIDCreateString(NULL, uuid);

    result = [NSTemporaryDirectory() stringByAppendingPathComponent:[NSString stringWithFormat:@"%@%@.%@", prefix, uuidStr, ext]];

    CFRelease(uuidStr);
    CFRelease(uuid);

    return result;
}

+ (void)showToast:(NSString *)message {
    if (message.length == 0) {
        return;
    }

    [AppleDetail addMainQueueOperation:^{
        UIApplication * application = [UIApplication sharedApplication];
        if (application.applicationState != UIApplicationStateActive) {
            return;
        }

        UIView * view = [iOSDetail getRootView];
        if (view.window == nil) {
            return;
        }

        [iOSToastView showInView:view message:message];
    }];
}

+ (void)showFatalAlertWithMessage:(NSString *)_message {
    NSSet<UIScene *> * connectedScenes = UIApplication.sharedApplication.connectedScenes;

    for (UIScene * scene in connectedScenes) {
        if ([iOSDetail showFatalAlertInScene:scene message:_message] == YES) {
            return;
        }
    }

    // The application can fail to launch before the system connects its scene.
    __block id observer = nil;
    observer = [NSNotificationCenter.defaultCenter addObserverForName:UISceneWillConnectNotification object:nil queue:nil usingBlock:^(NSNotification * notification) {
        UIScene * scene = notification.object;

        if ([iOSDetail showFatalAlertInScene:scene message:_message] == NO) {
            return;
        }

        [NSNotificationCenter.defaultCenter removeObserver:observer];
        observer = nil;
    }];
}

+ (BOOL)showFatalAlertInScene:(UIScene *)_scene message:(NSString *)_message {
    if ([_scene.session.role isEqualToString:UIWindowSceneSessionRoleApplication] == NO) {
        return NO;
    }

    UIViewController * viewController = [[UIViewController alloc] init];

    UIWindowScene * windowScene = (UIWindowScene *)_scene;
    UIWindow * window = [[UIWindow alloc] initWithWindowScene:windowScene];
    window.windowLevel = UIWindowLevelAlert;
    window.rootViewController = viewController;
    [window makeKeyAndVisible];

    [iOSDetail showOkAlertWithViewController:viewController
                                       title:@"Mengine fatal error"
                                     message:_message
                                          ok:^{
        window.hidden = YES;

        [AppleDetail cancelAllQueueOperations];

        ::exit( EXIT_FAILURE );
    }];

    return YES;
}

+ (void) showOkAlertWithTitle:(NSString *)title message:(NSString *)message ok:(void (^)(void) _Nonnull)ok {
    UIViewController * viewController = [iOSDetail getRootViewController];

    [iOSDetail showOkAlertWithViewController:viewController
                                 title:title
                               message:message
                                    ok:ok];
}

+ (void) showOkAlertWithViewController:(UIViewController *)viewController
                          title:(NSString *)title
                        message:(NSString *)message
                             ok:(void (^)(void) _Nonnull)ok {
    if (viewController == nil) {
        return;
    }

    UIAlertController * alertController = [UIAlertController alertControllerWithTitle:title message:message preferredStyle:UIAlertControllerStyleAlert];

    UIAlertAction * okAction = [UIAlertAction actionWithTitle:@"OK" style:UIAlertActionStyleDefault handler:^(UIAlertAction *action) {
        [AppleDetail addMainQueueOperation:^{
            ok();
        }];
    }];

    [alertController addAction:okAction];

    [AppleDetail addMainQueueOperation:^{
        [viewController presentViewController:alertController animated:YES completion:nil];
    }];
}

+ (void) showAreYouSureAlertDialogWithTitle:(NSString *)title
                                   message:(NSString *)message
                                     delay:(NSTimeInterval)delayMillis
                                       yes:(void (^)(void) _Nonnull)yes
                                    cancel:(void (^)(void) _Nonnull)cancel {
    UIViewController * viewController = [iOSDetail getRootViewController];

    [iOSDetail showAreYouSureAlertDialogWithContext:viewController
                                              title:title
                                            message:message
                                              delay:delayMillis
                                                yes:yes
                                             cancel:cancel];
}

+ (void) showAreYouSureAlertDialogWithContext:(UIViewController *)viewController
                                       title:(NSString *)title
                                     message:(NSString *)message
                                        delay:(NSTimeInterval)delayMillis
                                          yes:(void (^)(void) _Nonnull)yes
                                      cancel:(void (^)(void) _Nonnull)cancel {
    NSString * areYouSureText = @"\n\nAre you sure?";
    NSString * fullMessage = [message stringByAppendingString:areYouSureText];

    UIAlertController * alert = [UIAlertController alertControllerWithTitle:title
                                                                   message:fullMessage
                                                            preferredStyle:UIAlertControllerStyleAlert];

    UIAlertAction * yesAction = [UIAlertAction actionWithTitle:@"YES"
                                                        style:UIAlertActionStyleDefault
                                                      handler:^(UIAlertAction * _Nonnull action) {
        [AppleDetail addMainQueueOperation:^{
            yes();
        }];
    }];

    UIAlertAction * cancelAction = [UIAlertAction actionWithTitle:@"CANCEL"
                                                           style:UIAlertActionStyleCancel
                                                         handler:^(UIAlertAction * _Nonnull action) {
        [AppleDetail addMainQueueOperation:^{
            cancel();
        }];
    }];

    [alert addAction:cancelAction];
    [alert addAction:yesAction];

    if (delayMillis > 0) {
        yesAction.enabled = NO;
        yesAction.accessibilityHint = @"Disabled temporarily";

        dispatch_after(dispatch_time(DISPATCH_TIME_NOW, (int64_t)(delayMillis * NSEC_PER_MSEC)), dispatch_get_main_queue(), ^{
            yesAction.enabled = YES;
            yesAction.accessibilityHint = nil;
        });
    }

    [AppleDetail addMainQueueOperation:^{
        [viewController presentViewController:alert animated:YES completion:nil];
    }];
}

@end
