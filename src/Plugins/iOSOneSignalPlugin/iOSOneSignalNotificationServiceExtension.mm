#import "iOSOneSignalNotificationServiceExtension.h"

@implementation iOSOneSignalNotificationServiceExtension

- (void)didReceiveNotificationRequest:(UNNotificationRequest *)_request withContentHandler:(void (^)(UNNotificationContent * _Nonnull))_notificationHandler {
    self.receivedRequest = _request;
    self.contentHandler = _notificationHandler;
    self.bestAttemptContent = [_request.content mutableCopy];

    /* DEBUGGING: Uncomment the 2 lines below and comment out the one above to ensure this extension is excuting
                  Note, this extension only runs when mutable-content is set
                  Setting an attachment or action buttons automatically adds this */
    // NSLog(@"Running NotificationServiceExtension");
    // self.bestAttemptContent.body = [@"[Modified] " stringByAppendingString:self.bestAttemptContent.body];

    [OneSignalExtension didReceiveNotificationExtensionRequest:self.receivedRequest
                                 withMutableNotificationContent:self.bestAttemptContent
                                             withContentHandler:self.contentHandler];
}

- (void)serviceExtensionTimeWillExpire {
    // Called just before the extension will be terminated by the system.
    // Use this as an opportunity to deliver your "best attempt" at modified content, otherwise the original push payload will be used.

    [OneSignalExtension serviceExtensionTimeWillExpireRequest:self.receivedRequest withMutableNotificationContent:self.bestAttemptContent];

    self.contentHandler(self.bestAttemptContent);
}

@end
