#import "iOSUserNotificationCenterPlugin.h"

#import "Environment/Apple/AppleBundle.h"
#import "Environment/Apple/AppleDetail.h"

#import "Environment/iOS/iOSApplication.h"
#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSLog.h"

#include "Kernel/AssertionMath.h"
#include "Kernel/ScriptEmbeddingHelper.h"

#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
#   include "iOSUserNotificationCenterScriptEmbedding.h"
#endif

#include "Config/StdLimits.h"

#import <UserNotifications/UserNotifications.h>

#define PLUGIN_BUNDLE_NAME "MengineiOSUserNotificationCenterPlugin"

static NSString * const MENGINE_LOCAL_NOTIFICATION_PREFIX = @"mengine.local.";

@implementation iOSUserNotificationCenterPlugin {
    NSArray<NSDictionary *> * m_notifications;
    NSMutableDictionary<NSString *, NSDate *> * m_delayDates;
    NSUInteger m_scheduleGeneration;
    BOOL m_authorizationLaunchQueued;

    NSInteger m_requestLaunch;
    NSInteger m_requestTime;
}

+ (instancetype)sharedInstance {
    static iOSUserNotificationCenterPlugin *sharedInstance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        sharedInstance = [iOSDetail getPluginDelegateOfClass:[iOSUserNotificationCenterPlugin class]];
    });
    return sharedInstance;
}

- (instancetype)init {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    m_requestLaunch = [AppleBundle getPluginConfigInteger:@PLUGIN_BUNDLE_NAME withKey:@"RequestAuthorizationLaunch" withDefault:0];
    m_requestTime = [AppleBundle getPluginConfigInteger:@PLUGIN_BUNDLE_NAME withKey:@"RequestAuthorizationTime" withDefault:0];

    m_notifications = @[];
    m_delayDates = [NSMutableDictionary dictionary];
    m_scheduleGeneration = 0;

    return self;
}

- (void)requestAuthorization:(void (^ _Nonnull)(BOOL _granted))_completion {
    __weak iOSUserNotificationCenterPlugin * weakSelf = self;

    [iOSDetail addDidBecomeActiveOperationWithCompletion:^(void (^ _Nonnull _operationCompletion)(void)) {
        iOSUserNotificationCenterPlugin * strongSelf = weakSelf;

        if (strongSelf == nil) {
            _completion(NO);
            _operationCompletion();
            return;
        }

        UNUserNotificationCenter * center = [UNUserNotificationCenter currentNotificationCenter];

        [center requestAuthorizationWithOptions:(UNAuthorizationOptionAlert | UNAuthorizationOptionSound | UNAuthorizationOptionBadge)
                              completionHandler:^(BOOL _granted, NSError * _Nullable _error) {
            [AppleDetail addMainQueueOperation:^{
                if (_error != nil) {
                    IOS_LOGGER_MESSAGE(@"Notification permission request failed: %@"
                       , [AppleDetail getMessageFromNSError:_error]
                    );

                    strongSelf.m_notificationPermissionGranted = NO;
                    _completion(NO);
                    _operationCompletion();
                    return;
                }

                strongSelf.m_notificationPermissionGranted = _granted;
                _completion(_granted);
                _operationCompletion();
            }];
        }];
    }];
}

- (void)setNotificationDelay:(NSString *)_identifier delay:(NSTimeInterval)_delay {
    MENGINE_ASSERTION_ISINFINITE( _delay, "invalid local notification '%s' delay %f"
        , [_identifier UTF8String]
        , _delay
    );

    @synchronized (m_delayDates) {
        if (_delay <= 0.0) {
            [m_delayDates removeObjectForKey:_identifier];

            return;
        }

        m_delayDates[_identifier] = [NSDate dateWithTimeIntervalSinceNow:_delay];
    }
}

#pragma mark - Local notifications

+ (NSString *)requestIdentifier:(NSDictionary *)_desc {
    NSNumber * identifier = _desc[@"id"];
    NSString * requestIdentifier = [NSString stringWithFormat:@"%@%@", MENGINE_LOCAL_NOTIFICATION_PREFIX, identifier];

    return requestIdentifier;
}

+ (BOOL)isAuthorized:(UNAuthorizationStatus)_status {
    switch (_status) {
        case UNAuthorizationStatusAuthorized:
        case UNAuthorizationStatusProvisional:
        case UNAuthorizationStatusEphemeral:
            return YES;
        default:
            return NO;
    }
}

+ (NSString *)notificationLanguage {
    NSArray<NSString *> * localizations = [NSLocale preferredLanguages];
    NSString * localization = [localizations firstObject];

    if (localization == nil) {
        return @"";
    }

    NSArray<NSString *> * components = [localization componentsSeparatedByString:@"-"];
    NSString * language = [components firstObject];
    NSString * normalizedLanguage = [language lowercaseString];

    return normalizedLanguage;
}

+ (NSString *)localizedString:(NSString *)_key {
    NSString * value = [[NSBundle mainBundle] localizedStringForKey:_key value:nil table:nil];

    if ([value isEqualToString:_key] == YES) {
        NSString * missingValue = [_key stringByAppendingString:@".missing"];
        value = [[NSBundle mainBundle] localizedStringForKey:_key value:missingValue table:nil];

        if ([value isEqualToString:missingValue] == YES) {
            value = nil;
        }
    }

    if (value == nil) {
        IOS_LOGGER_WARNING(@"local notification text not found: %@", _key);

        return nil;
    }

    return value;
}

+ (BOOL)isValidNotification:(NSDictionary *)_desc {
    if ([_desc isKindOfClass:[NSDictionary class]] == NO) {
        return NO;
    }

    NSArray<NSString *> * stringKeys = @[@"title", @"content"];

    for (NSString * key in stringKeys) {
        NSString * value = _desc[key];

        if ([value isKindOfClass:[NSString class]] == NO) {
            return NO;
        }

        if (value.length == 0) {
            return NO;
        }
    }

    NSArray<NSString *> * numberKeys = @[@"id", @"delay", @"month", @"day", @"hour", @"minute", @"script"];

    for (NSString * key in numberKeys) {
        NSNumber * number = _desc[key];

        if (number == nil) {
            continue;
        }

        if ([number isKindOfClass:[NSNumber class]] == NO) {
            return NO;
        }

        double value = [number doubleValue];

        MENGINE_ASSERTION_ISINFINITE( value, "invalid local notification field '%s': %f"
            , [key UTF8String]
            , value
        );

        long long integerValue = [number longLongValue];

        if (value != integerValue) {
            return NO;
        }
    }

    long long identifier = [_desc[@"id"] longLongValue];
    long long maximumIdentifier = Mengine::StdLimits::numeric_limits<int32_t>::max();

    if (identifier <= 0) {
        return NO;
    }

    if (identifier > maximumIdentifier) {
        return NO;
    }

    long long delay = [_desc[@"delay"] longLongValue];
    long long maximumDelay = Mengine::StdLimits::numeric_limits<int64_t>::max() / 1000;

    if (delay < 0) {
        return NO;
    }

    if (delay > maximumDelay) {
        return NO;
    }

    NSString * languages = _desc[@"languages"];

    if (languages != nil) {
        if ([languages isKindOfClass:NSString.class] == NO) {
            return NO;
        }
    }

    NSString * repeat = _desc[@"repeat"];

    if (repeat != nil) {
        if ([repeat isKindOfClass:NSString.class] == NO) {
            return NO;
        }

        if ([repeat isEqualToString:@"once"] == NO) {
            if ([repeat isEqualToString:@"yearly"] == NO) {
                return NO;
            }
        }
    }

    BOOL yearly = [repeat isEqualToString:@"yearly"];

    if (yearly == YES) {
        if ([_desc[@"month"] integerValue] <= 0) {
            return NO;
        }
    }

    long long script = [_desc[@"script"] longLongValue];

    if (script < 0) {
        return NO;
    }

    if (script > 1) {
        return NO;
    }

    if (script == 1) {
        NSString * name = _desc[@"name"];

        if ([name isKindOfClass:NSString.class] == NO) {
            return NO;
        }

        if (name.length == 0) {
            return NO;
        }
    }

    if ([_desc[@"month"] integerValue] > 0) {
        NSInteger leapYear = 2000;
        NSDateComponents * components = [[NSDateComponents alloc] init];
        components.year = leapYear;
        components.month = [_desc[@"month"] integerValue];
        components.day = [_desc[@"day"] integerValue];
        components.hour = [_desc[@"hour"] integerValue];
        components.minute = [_desc[@"minute"] integerValue];

        NSCalendar * calendar = [[NSCalendar alloc] initWithCalendarIdentifier:NSCalendarIdentifierGregorian];
        calendar.timeZone = [NSTimeZone timeZoneForSecondsFromGMT:0];

        if ([components isValidDateInCalendar:calendar] == NO) {
            return NO;
        }
    }

    NSUInteger triggers = 0;

    if (delay > 0) {
        ++triggers;
    }

    if ([_desc[@"month"] integerValue] > 0) {
        ++triggers;
    }

    if (script == 1) {
        ++triggers;
    }

    if (triggers != 1) {
        return NO;
    }

    return YES;
}

- (NSArray<NSDictionary *> *)loadNotifications {
    NSURL * url = [[NSBundle mainBundle] URLForResource:@"local_notifications" withExtension:@"plist"];

    if (url == nil) {
        return @[];
    }

    NSError * error = nil;
    NSArray * notifications = [NSArray arrayWithContentsOfURL:url error:&error];

    if (notifications == nil) {
        IOS_LOGGER_WARNING(@"invalid local_notifications.plist: %@", [AppleDetail getMessageFromNSError:error]);

        return @[];
    }

    NSMutableArray<NSDictionary *> * valid = [NSMutableArray array];
    NSMutableSet<NSNumber *> * identifiers = [NSMutableSet set];

    for (NSDictionary * desc in notifications) {
        if ([iOSUserNotificationCenterPlugin isValidNotification:desc] == NO) {
            IOS_LOGGER_WARNING(@"invalid local notification config (needs id, title, content and exactly one of delay, month/day or script): %@", desc);

            continue;
        }

        NSNumber * identifier = desc[@"id"];

        if ([identifiers containsObject:identifier] == YES) {
            IOS_LOGGER_WARNING(@"local notification duplicate id: %@", identifier);

            continue;
        }

        [valid addObject:desc];
        [identifiers addObject:identifier];
    }

    return valid;
}

- (NSArray<NSString *> *)notificationIdentifiers {
    NSMutableArray<NSString *> * identifiers = [NSMutableArray array];

    for (NSDictionary * desc in m_notifications) {
        NSString * identifier = [iOSUserNotificationCenterPlugin requestIdentifier:desc];

        [identifiers addObject:identifier];
    }

    return identifiers;
}

- (void)removeNotifications {
    ++m_scheduleGeneration;

    NSArray<NSString *> * identifiers = [self notificationIdentifiers];

    UNUserNotificationCenter * center = [UNUserNotificationCenter currentNotificationCenter];

    [center removePendingNotificationRequestsWithIdentifiers:identifiers];
    [center removeDeliveredNotificationsWithIdentifiers:identifiers];

    [center getPendingNotificationRequestsWithCompletionHandler:^(NSArray<UNNotificationRequest *> * _requests) {
        NSMutableArray<NSString *> * staleIdentifiers = [NSMutableArray array];

        for (UNNotificationRequest * request in _requests) {
            NSString * identifier = request.identifier;

            if ([identifier hasPrefix:MENGINE_LOCAL_NOTIFICATION_PREFIX] == NO) {
                continue;
            }

            if ([identifiers containsObject:identifier] == YES) {
                continue;
            }

            [staleIdentifiers addObject:identifier];
        }

        [center removePendingNotificationRequestsWithIdentifiers:staleIdentifiers];
    }];

    [center getDeliveredNotificationsWithCompletionHandler:^(NSArray<UNNotification *> * _notifications) {
        NSMutableArray<NSString *> * staleIdentifiers = [NSMutableArray array];

        for (UNNotification * notification in _notifications) {
            UNNotificationRequest * request = notification.request;
            NSString * identifier = request.identifier;

            if ([identifier hasPrefix:MENGINE_LOCAL_NOTIFICATION_PREFIX] == NO) {
                continue;
            }

            if ([identifiers containsObject:identifier] == YES) {
                continue;
            }

            [staleIdentifiers addObject:identifier];
        }

        [center removeDeliveredNotificationsWithIdentifiers:staleIdentifiers];
    }];
}

+ (UNNotificationRequest *)makeRequest:(NSDictionary *)_desc language:(NSString *)_language delayDates:(NSDictionary<NSString *, NSDate *> *)_delayDates now:(NSDate *)_now {
    NSString * languages = _desc[@"languages"];

    if (languages != nil) {
        NSArray<NSString *> * values = [languages componentsSeparatedByString:@","];
        NSCharacterSet * whitespace = [NSCharacterSet whitespaceAndNewlineCharacterSet];
        BOOL matches = NO;

        for (NSString * value in values) {
            NSString * trimmed = [value stringByTrimmingCharactersInSet:whitespace];

            if ([trimmed isEqualToString:_language] == YES) {
                matches = YES;
                break;
            }
        }

        if (matches == NO) {
            return nil;
        }
    }

    UNNotificationTrigger * trigger = nil;

    NSString * name = _desc[@"name"];
    NSDate * date = _delayDates[name];
    NSTimeInterval interval = 0.0;

    if (date != nil) {
        interval = [date timeIntervalSinceDate:_now];
    }

    if (interval > 0.0) {
        trigger = [UNTimeIntervalNotificationTrigger triggerWithTimeInterval:interval repeats:NO];
    } else if ([_desc[@"script"] boolValue] == YES) {
        return nil;
    } else if ([_desc[@"month"] integerValue] > 0) {
        NSCalendar * calendar = [[NSCalendar alloc] initWithCalendarIdentifier:NSCalendarIdentifierGregorian];

        NSTimeZone * timeZone = [NSTimeZone localTimeZone];
        calendar.timeZone = timeZone;

        NSDateComponents * components = [[NSDateComponents alloc] init];
        components.calendar = calendar;
        components.month = [_desc[@"month"] integerValue];
        components.day = [_desc[@"day"] integerValue];
        components.hour = [_desc[@"hour"] integerValue];
        components.minute = [_desc[@"minute"] integerValue];

        NSInteger february = 2;
        NSInteger leapDay = 29;

        if (components.month == february) {
            if (components.day == leapDay) {
                NSInteger fifthWeekday = 5;
                components.weekdayOrdinal = fifthWeekday;
            }
        }

        BOOL yearly = [_desc[@"repeat"] isEqualToString:@"yearly"];
        trigger = [UNCalendarNotificationTrigger triggerWithDateMatchingComponents:components repeats:yearly];
    } else {
        NSTimeInterval delay = [_desc[@"delay"] doubleValue];

        trigger = [UNTimeIntervalNotificationTrigger triggerWithTimeInterval:delay repeats:NO];
    }

    NSString * titleKey = _desc[@"title"];
    NSString * bodyKey = _desc[@"content"];
    NSString * title = [iOSUserNotificationCenterPlugin localizedString:titleKey];
    NSString * body = [iOSUserNotificationCenterPlugin localizedString:bodyKey];

    if (title == nil) {
        return nil;
    }

    if (body == nil) {
        return nil;
    }

    UNMutableNotificationContent * content = [[UNMutableNotificationContent alloc] init];
    content.title = title;
    content.body = body;
    content.sound = [UNNotificationSound defaultSound];

    NSString * requestIdentifier = [iOSUserNotificationCenterPlugin requestIdentifier:_desc];

    UNNotificationRequest * request = [UNNotificationRequest requestWithIdentifier:requestIdentifier content:content trigger:trigger];

    return request;
}

- (NSArray<NSString *> *)getNotificationNames {
    NSDictionary<NSString *, NSDate *> * delayDates = nil;

    @synchronized (m_delayDates) {
        delayDates = [m_delayDates copy];
    }

    NSString * language = [iOSUserNotificationCenterPlugin notificationLanguage];
    NSDate * now = [NSDate date];
    NSArray<UNNotificationRequest *> * requests = [iOSUserNotificationCenterPlugin makeRequests:m_notifications language:language delayDates:delayDates now:now];
    NSMutableDictionary<NSString *, NSString *> * names = [NSMutableDictionary dictionary];

    for (NSDictionary * desc in m_notifications) {
        NSString * identifier = [iOSUserNotificationCenterPlugin requestIdentifier:desc];
        names[identifier] = desc[@"name"];
    }

    NSMutableArray<NSString *> * result = [NSMutableArray array];

    for (UNNotificationRequest * request in requests) {
        NSString * name = names[request.identifier];
        [result addObject:name];
    }

    return result;
}

- (void)queueNotificationsWithInterval:(NSTimeInterval)_interval {
    MENGINE_ASSERTION_ISINFINITE( _interval, "invalid local notification interval %f"
        , _interval
    );

    if ((_interval > 0.0) == false) {
        return;
    }

    NSArray<NSString *> * names = [self getNotificationNames];
    NSTimeInterval maximumInterval = Mengine::StdLimits::numeric_limits<NSTimeInterval>::max() / MAX(names.count, 1);

    if (_interval > maximumInterval) {
        return;
    }

    NSUInteger index = 0;

    for (NSString * name in names) {
        ++index;
        NSTimeInterval delay = index * _interval;
        [self setNotificationDelay:name delay:delay];
    }

    UIApplication * application = [UIApplication sharedApplication];
    [self scheduleNotifications:application];
}

+ (NSArray<UNNotificationRequest *> *)makeRequests:(NSArray<NSDictionary *> *)_notifications language:(NSString *)_language delayDates:(NSDictionary<NSString *, NSDate *> *)_delayDates now:(NSDate *)_now {
    NSMutableArray<UNNotificationRequest *> * requests = [NSMutableArray array];
    NSMutableDictionary<NSString *, NSDate *> * fireDates = [NSMutableDictionary dictionary];

    for (NSDictionary * desc in _notifications) {
        UNNotificationRequest * request = [iOSUserNotificationCenterPlugin makeRequest:desc language:_language delayDates:_delayDates now:_now];

        if (request == nil) {
            continue;
        }

        NSDate * fireDate = nil;

        if ([request.trigger isKindOfClass:UNCalendarNotificationTrigger.class] == YES) {
            UNCalendarNotificationTrigger * trigger = (UNCalendarNotificationTrigger *)request.trigger;
            fireDate = trigger.nextTriggerDate;
        } else {
            UNTimeIntervalNotificationTrigger * trigger = (UNTimeIntervalNotificationTrigger *)request.trigger;
            fireDate = [_now dateByAddingTimeInterval:trigger.timeInterval];
        }

        if (fireDate == nil) {
            continue;
        }

        fireDates[request.identifier] = fireDate;
        [requests addObject:request];
    }

    [requests sortUsingComparator:^NSComparisonResult(UNNotificationRequest * _left, UNNotificationRequest * _right) {
        NSDate * leftDate = fireDates[_left.identifier];
        NSDate * rightDate = fireDates[_right.identifier];
        NSComparisonResult order = [leftDate compare:rightDate];

        if (order != NSOrderedSame) {
            return order;
        }

        NSComparisonResult identifierOrder = [_left.identifier compare:_right.identifier options:NSNumericSearch];

        return identifierOrder;
    }];

    return requests;
}

- (void)scheduleNotifications:(UIApplication *)_application {
    if (m_notifications.count == 0) {
        return;
    }

    NSUInteger generation = ++m_scheduleGeneration;

    NSArray<NSDictionary *> * notifications = m_notifications;
    NSArray<NSString *> * identifiers = [self notificationIdentifiers];
    NSString * language = [iOSUserNotificationCenterPlugin notificationLanguage];

    NSDictionary<NSString *, NSDate *> * delayDates = nil;

    @synchronized (m_delayDates) {
        delayDates = [m_delayDates copy];
    }

    __weak iOSUserNotificationCenterPlugin * weakSelf = self;

    __block UIBackgroundTaskIdentifier backgroundTask = [_application beginBackgroundTaskWithName:@"MengineLocalNotifications" expirationHandler:^{
        if (backgroundTask != UIBackgroundTaskInvalid) {
            [_application endBackgroundTask:backgroundTask];
            backgroundTask = UIBackgroundTaskInvalid;
        }
    }];

    dispatch_block_t finishBackgroundTask = ^{
        if (backgroundTask == UIBackgroundTaskInvalid) {
            return;
        }

        [_application endBackgroundTask:backgroundTask];
        backgroundTask = UIBackgroundTaskInvalid;
    };

    UNUserNotificationCenter * center = [UNUserNotificationCenter currentNotificationCenter];

    [center getNotificationSettingsWithCompletionHandler:^(UNNotificationSettings * _Nonnull _settings) {
        [AppleDetail addMainQueueOperation:^{
            iOSUserNotificationCenterPlugin * strongSelf = weakSelf;

            if (strongSelf == nil) {
                finishBackgroundTask();
                return;
            }

            if (strongSelf->m_scheduleGeneration != generation) {
                finishBackgroundTask();
                return;
            }

            UNAuthorizationStatus authorizationStatus = _settings.authorizationStatus;
            BOOL authorized = [iOSUserNotificationCenterPlugin isAuthorized:authorizationStatus];
            strongSelf.m_notificationPermissionGranted = authorized;

            if (authorized == NO) {
                finishBackgroundTask();
                return;
            }

            [center removePendingNotificationRequestsWithIdentifiers:identifiers];

            dispatch_group_t group = dispatch_group_create();
            NSDate * now = [NSDate date];
            NSArray<UNNotificationRequest *> * requests = [iOSUserNotificationCenterPlugin makeRequests:notifications language:language delayDates:delayDates now:now];

            for (UNNotificationRequest * request in requests) {
                dispatch_group_enter(group);

                [center addNotificationRequest:request withCompletionHandler:^(NSError * _Nullable _error) {
                    if (_error != nil) {
                        IOS_LOGGER_WARNING(@"local notification %@ schedule failed: %@"
                            , request.identifier
                            , [AppleDetail getMessageFromNSError:_error]
                        );
                    } else {
                        IOS_LOGGER_MESSAGE(@"local notification %@ scheduled", request.identifier);
                    }

                    dispatch_group_leave(group);
                }];
            }

            dispatch_group_notify(group, dispatch_get_main_queue(), finishBackgroundTask);
        }];
    }];
}

- (void)requestAuthorizationOnLaunch {
    if (m_authorizationLaunchQueued == YES) {
        return;
    }

    m_authorizationLaunchQueued = YES;

    __weak iOSUserNotificationCenterPlugin * weakSelf = self;

    [iOSDetail addDidBecomeActiveOperationWithCompletion:^(void (^ _Nonnull _operationCompletion)(void)) {
        iOSUserNotificationCenterPlugin * strongSelf = weakSelf;

        if (strongSelf == nil) {
            _operationCompletion();

            return;
        }

        _operationCompletion();

        NSInteger requestLaunch = strongSelf->m_requestLaunch;
        NSInteger requestTime = strongSelf->m_requestTime;

        if (requestLaunch <= 0) {
            return;
        }

        NSInteger launchCount = [iOSApplication.sharedInstance getSessionIndex] + 1;

        if (launchCount < requestLaunch) {
            return;
        }

        if (requestTime > 0) {
            NSInteger playTime = [iOSApplication.sharedInstance getPlayTime];
            NSInteger playedSeconds = playTime / 1000;

            if (playedSeconds < requestTime) {
                IOS_LOGGER_MESSAGE(@"notification authorization requires %ld seconds of play time, got %ld"
                    , (long)requestTime
                    , (long)playedSeconds
                );

                return;
            }
        }

        [[UNUserNotificationCenter currentNotificationCenter] getNotificationSettingsWithCompletionHandler:^(UNNotificationSettings * _Nonnull _settings) {
            if (_settings.authorizationStatus != UNAuthorizationStatusNotDetermined) {
                return;
            }

            [AppleDetail addMainQueueOperation:^{
                iOSUserNotificationCenterPlugin * strongSelf = weakSelf;

                if (strongSelf == nil) {
                    return;
                }

                [strongSelf requestAuthorization:^(BOOL _granted) {
                    IOS_LOGGER_MESSAGE(@"local notifications authorization on launch %ld: %@"
                        , (long)launchCount
                        , _granted == YES ? @"granted" : @"denied"
                    );
                }];
            }];
        }];
    }];
}

#pragma mark - iOSPluginConfigDelegateInterface

- (void)onConfig:(NSDictionary *)_config ids:(NSDictionary *)_ids {
    MENGINE_UNUSED( _ids );

    NSDictionary * notificationConfig = [_config objectForKey:@"local_notifications"];

    if (notificationConfig == nil) {
        return;
    }

    id requestLaunch = [notificationConfig objectForKey:@"offset_session"];
    id requestTime = [notificationConfig objectForKey:@"offset_time"];

    m_requestLaunch = [requestLaunch isKindOfClass:NSNumber.class] == YES ? [requestLaunch integerValue] : 0;
    m_requestTime = [requestTime isKindOfClass:NSNumber.class] == YES ? [requestTime integerValue] : 0;
}

#pragma mark - UIApplicationDelegate

- (BOOL)application:(UIApplication*)_application didFinishLaunchingWithOptions:(NSDictionary *)_launchOptions {
    UNUserNotificationCenter * center = [UNUserNotificationCenter currentNotificationCenter];

    center.delegate = self;

    m_notifications = [self loadNotifications];

    return YES;
}

- (void)applicationDidEnterBackground:(UIApplication *)_application {
    [self scheduleNotifications:_application];
}

- (void)applicationWillEnterForeground:(UIApplication *)_application {
    [self removeNotifications];
}

- (void)onRunBegin {
#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    Mengine::Helper::addScriptEmbedding<Mengine::iOSUserNotificationCenterScriptEmbedding>( MENGINE_DOCUMENT_FUNCTION );
#endif
}

- (void)onRunEnd {
    [self requestAuthorizationOnLaunch];
}

- (void)onStopEnd {
#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    Mengine::Helper::removeScriptEmbedding<Mengine::iOSUserNotificationCenterScriptEmbedding>();
#endif
}

#pragma mark - UNUserNotificationCenterDelegate Protocol

- (void)dispatchRemoteNotification:(UNNotification *)_notification opened:(BOOL)_opened {
    UNNotificationRequest * request = _notification.request;
    UNNotificationTrigger * trigger = request.trigger;
    if ([trigger isKindOfClass:UNPushNotificationTrigger.class] == NO) {
        return;
    }

    UNNotificationContent * content = request.content;
    NSDictionary * userInfo = content.userInfo;

    NSObject<iOSUIMainApplicationDelegateInterface> * delegate = [iOSDetail getUIMainApplicationDelegate];
    NSArray * plugins = [delegate getPlugins];
    for (id<iOSPluginInterface> plugin in plugins) {
        if ([plugin respondsToSelector:@selector(handleRemoteNotification:opened:)] == NO) {
            continue;
        }

        [plugin handleRemoteNotification:userInfo opened:_opened];
    }
}

- (void)userNotificationCenter:(UNUserNotificationCenter *)_center willPresentNotification:(UNNotification *)_notification withCompletionHandler:(void (^)(UNNotificationPresentationOptions _options))_completionHandler API_AVAILABLE(macos(10.14), ios(10.0), watchos(3.0), tvos(10.0)) {

    NSLog(@"userNotificationCenter willPresentNotification identifier: %@ title: %@ body: %@"
        , _notification.request.identifier
        , _notification.request.content.title
        , _notification.request.content.body
    );

    [self dispatchRemoteNotification:_notification opened:NO];

    _completionHandler(UNNotificationPresentationOptionBanner | UNNotificationPresentationOptionList | UNNotificationPresentationOptionSound | UNNotificationPresentationOptionBadge);
}

- (void)userNotificationCenter:(UNUserNotificationCenter *)_center didReceiveNotificationResponse:(UNNotificationResponse *)_response withCompletionHandler:(void(^)(void))_completionHandler API_AVAILABLE(macos(10.14), ios(10.0), watchos(3.0)) API_UNAVAILABLE(tvos) {

    NSLog(@"userNotificationCenter didReceiveNotificationResponse identifier: %@ title: %@ body: %@"
        , _response.notification.request.identifier
        , _response.notification.request.content.title
        , _response.notification.request.content.body
    );

    NSString * actionIdentifier = _response.actionIdentifier;
    if ([actionIdentifier isEqualToString:UNNotificationDefaultActionIdentifier] == NO) {
        _completionHandler();

        return;
    }

    UNNotification * notification = _response.notification;
    [self dispatchRemoteNotification:notification opened:YES];

    _completionHandler();
}

- (void)userNotificationCenter:(UNUserNotificationCenter *)_center openSettingsForNotification:(nullable UNNotification *)_notification API_AVAILABLE(macos(10.14), ios(12.0)) API_UNAVAILABLE(watchos, tvos) {

    NSLog(@"userNotificationCenter openSettingsForNotification");
}

@end
