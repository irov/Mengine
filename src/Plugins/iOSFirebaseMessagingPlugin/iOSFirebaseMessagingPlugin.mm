#import "iOSFirebaseMessagingPlugin.h"

#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSLog.h"

@implementation iOSFirebaseMessagingPlugin

+ (instancetype)sharedInstance {
    static iOSFirebaseMessagingPlugin * sharedInstance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        sharedInstance = [iOSDetail getPluginDelegateOfClass:[iOSFirebaseMessagingPlugin class]];
    });
    return sharedInstance;
}

#pragma mark - UIApplicationDelegate Protocol

- (BOOL)application:(UIApplication *)_application didFinishLaunchingWithOptions:(NSDictionary *)_launchOptions {
    MENGINE_UNUSED(_application);
    MENGINE_UNUSED(_launchOptions);

    [[FIRMessaging messaging] setDelegate:self];

    return YES;
}

#pragma mark - FIRMessagingDelegate Protocol

- (void)messaging:(FIRMessaging *)_messaging didReceiveRegistrationToken:(NSString *)_fcmToken {
    MENGINE_UNUSED(_messaging);

    if (_fcmToken == nil) {
        IOS_LOGGER_WARNING(@"iOS Firebase Messaging received an empty registration token");

        self.m_pushToken = nil;

        return;
    }

    self.m_pushToken = _fcmToken;

    NSDictionary *dataDict = [NSDictionary dictionaryWithObject:_fcmToken forKey:@"token"];
    [[NSNotificationCenter defaultCenter] postNotificationName:@"FCMToken" object:nil userInfo:dataDict];
}

#pragma mark - UISceneSession lifecycle

- (void)application:(UIApplication *)_application didRegisterForRemoteNotificationsWithDeviceToken:(NSData *)_deviceToken {
    MENGINE_UNUSED(_application);

    [FIRMessaging messaging].APNSToken = _deviceToken;
}

- (void)application:(UIApplication *)_application didReceiveRemoteNotification:(NSDictionary *)_userInfo fetchCompletionHandler:(nonnull void (^)(UIBackgroundFetchResult))_completionHandler {
    MENGINE_UNUSED(_application);

    [[FIRMessaging messaging] appDidReceiveMessage:_userInfo];

    _completionHandler(UIBackgroundFetchResultNoData);
}

#pragma mark - iOSFirebaseMessagingInterface

- (NSString *)getPushToken {
    return self.m_pushToken;
}

@end
