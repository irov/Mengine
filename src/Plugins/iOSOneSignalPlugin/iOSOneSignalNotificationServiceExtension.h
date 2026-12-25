#import <OneSignalExtension/OneSignalExtension.h>

#import <UserNotifications/UserNotifications.h>

#include "Config/Config.h"

@interface iOSOneSignalNotificationServiceExtension : UNNotificationServiceExtension

@property (nonatomic, strong) void (^contentHandler)(UNNotificationContent *_contentToDeliver);
@property (nonatomic, strong) UNNotificationRequest *receivedRequest;
@property (nonatomic, strong) UNMutableNotificationContent *bestAttemptContent;

@end
