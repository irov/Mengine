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

+ (id _Nullable) getPluginDelegateOfClass:(Class)_delegateClass {
    NSObject<iOSUIMainApplicationDelegateInterface> * mainDelegate = [iOSDetail getUIMainApplicationDelegate];
    id pluginDelegate = [mainDelegate getPluginDelegateOfClass:_delegateClass];

    return pluginDelegate;
}

+ (id _Nullable) getPluginDelegateOfProtocol:(Protocol *)_protocol {
    NSObject<iOSUIMainApplicationDelegateInterface> * mainDelegate = [iOSDetail getUIMainApplicationDelegate];
    id pluginDelegate = [mainDelegate getPluginDelegateOfProtocol:_protocol];

    return pluginDelegate;
}

+ (void) setUserId:(iOSUserParam *)_userId {
    [AppleDetail addMainQueueOperation:^{
        NSObject<iOSUIMainApplicationDelegateInterface> *delegate = [iOSDetail getUIMainApplicationDelegate];

        [delegate eventSetUserId:_userId];
    }];
}

+ (void) removeUserData {
    [AppleDetail addMainQueueOperation:^{
        NSObject<iOSUIMainApplicationDelegateInterface> *delegate = [iOSDetail getUIMainApplicationDelegate];

        [delegate eventRemoveUserData];
    }];
}

+ (void) adRevenue:(iOSAdRevenueParam *)_revenue {
    [AppleDetail addMainQueueOperation:^{
        NSObject<iOSUIMainApplicationDelegateInterface> *delegate = [iOSDetail getUIMainApplicationDelegate];

        [delegate eventAdRevenue:_revenue];
    }];
}

+ (void) appTrackingTransparency:(iOSAppTrackingTransparencyParam * _Nonnull)_tracking {
    [AppleDetail addMainQueueOperation:^{
        NSObject<iOSUIMainApplicationDelegateInterface> * delegate = [iOSDetail getUIMainApplicationDelegate];

        [delegate eventAppTrackingTransparency:_tracking];
    }];
}

+ (void) log:(AppleLogRecordParam *)_record {
    [AppleLog withRecord:_record];

    if (_record.LOG_LEVEL == Mengine::LM_FATAL && [NSThread isMainThread] == YES) {
        NSObject<iOSUIMainApplicationDelegateInterface> * delegate = [iOSDetail getUIMainApplicationDelegate];
        [delegate eventLog:_record];

        return;
    }

    [AppleDetail addMainQueueOperation:^{
        NSObject<iOSUIMainApplicationDelegateInterface> *delegate = [iOSDetail getUIMainApplicationDelegate];

        [delegate eventLog:_record];
    }];
}

+ (void) config:(NSDictionary * _Nonnull)_config ids:(NSDictionary * _Nonnull)_ids {
    [AppleDetail addMainQueueOperation:^{
        NSObject<iOSUIMainApplicationDelegateInterface> *delegate = [iOSDetail getUIMainApplicationDelegate];

        [delegate eventConfig:_config ids:_ids];
    }];
}

+ (void) addDidBecomeActiveOperationWithCompletion:(void (^ _Nonnull)(void (^ _Nonnull _completion)(void)))_block {
    NSObject<iOSUIMainApplicationDelegateInterface> *delegate = [iOSDetail getUIMainApplicationDelegate];

    [delegate addDidBecomeActiveOperationWithCompletion:_block];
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

+ (NSString *) pathForTemporaryFileWithPrefix:(NSString *)_prefix ext:(NSString *)_ext {
    NSString * result;
    CFUUIDRef uuid = CFUUIDCreate(NULL);
    CFStringRef uuidStr = CFUUIDCreateString(NULL, uuid);

    result = [NSTemporaryDirectory() stringByAppendingPathComponent:[NSString stringWithFormat:@"%@%@.%@", _prefix, uuidStr, _ext]];

    CFRelease(uuidStr);
    CFRelease(uuid);

    return result;
}

+ (void)showToast:(NSString *)_message {
    if (_message.length == 0) {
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

        [iOSToastView showInView:view message:_message];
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
    observer = [NSNotificationCenter.defaultCenter addObserverForName:UISceneWillConnectNotification object:nil queue:nil usingBlock:^(NSNotification * _notification) {
        UIScene * scene = _notification.object;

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

+ (void) showOkAlertWithTitle:(NSString *)_title message:(NSString *)_message ok:(void (^)(void) _Nonnull)_ok {
    UIViewController * viewController = [iOSDetail getRootViewController];

    [iOSDetail showOkAlertWithViewController:viewController
                                 title:_title
                               message:_message
                                    ok:_ok];
}

+ (void) showOkAlertWithViewController:(UIViewController *)_viewController
                          title:(NSString *)_title
                        message:(NSString *)_message
                             ok:(void (^)(void) _Nonnull)_ok {
    if (_viewController == nil) {
        return;
    }

    UIAlertController * alertController = [UIAlertController alertControllerWithTitle:_title message:_message preferredStyle:UIAlertControllerStyleAlert];

    UIAlertAction * okAction = [UIAlertAction actionWithTitle:@"OK" style:UIAlertActionStyleDefault handler:^(UIAlertAction *_action) {
        [AppleDetail addMainQueueOperation:^{
            _ok();
        }];
    }];

    [alertController addAction:okAction];

    [AppleDetail addMainQueueOperation:^{
        [_viewController presentViewController:alertController animated:YES completion:nil];
    }];
}

+ (void) showAreYouSureAlertDialogWithTitle:(NSString *)_title
                                   message:(NSString *)_message
                                     delay:(NSTimeInterval)_delayMillis
                                       yes:(void (^)(void) _Nonnull)_yes
                                    cancel:(void (^)(void) _Nonnull)_cancel {
    UIViewController * viewController = [iOSDetail getRootViewController];

    [iOSDetail showAreYouSureAlertDialogWithContext:viewController
                                              title:_title
                                            message:_message
                                              delay:_delayMillis
                                                yes:_yes
                                             cancel:_cancel];
}

+ (void) showAreYouSureAlertDialogWithContext:(UIViewController *)_viewController
                                       title:(NSString *)_title
                                     message:(NSString *)_message
                                        delay:(NSTimeInterval)_delayMillis
                                          yes:(void (^)(void) _Nonnull)_yes
                                      cancel:(void (^)(void) _Nonnull)_cancel {
    NSString * areYouSureText = @"\n\nAre you sure?";
    NSString * fullMessage = [_message stringByAppendingString:areYouSureText];

    UIAlertController * alert = [UIAlertController alertControllerWithTitle:_title
                                                                   message:fullMessage
                                                            preferredStyle:UIAlertControllerStyleAlert];

    UIAlertAction * yesAction = [UIAlertAction actionWithTitle:@"YES"
                                                        style:UIAlertActionStyleDefault
                                                      handler:^(UIAlertAction * _Nonnull _action) {
        [AppleDetail addMainQueueOperation:^{
            _yes();
        }];
    }];

    UIAlertAction * cancelAction = [UIAlertAction actionWithTitle:@"CANCEL"
                                                           style:UIAlertActionStyleCancel
                                                         handler:^(UIAlertAction * _Nonnull _action) {
        [AppleDetail addMainQueueOperation:^{
            _cancel();
        }];
    }];

    [alert addAction:cancelAction];
    [alert addAction:yesAction];

    if (_delayMillis > 0) {
        yesAction.enabled = NO;
        yesAction.accessibilityHint = @"Disabled temporarily";

        dispatch_after(dispatch_time(DISPATCH_TIME_NOW, (int64_t)(_delayMillis * NSEC_PER_MSEC)), dispatch_get_main_queue(), ^{
            yesAction.enabled = YES;
            yesAction.accessibilityHint = nil;
        });
    }

    [AppleDetail addMainQueueOperation:^{
        [_viewController presentViewController:alert animated:YES completion:nil];
    }];
}

@end
