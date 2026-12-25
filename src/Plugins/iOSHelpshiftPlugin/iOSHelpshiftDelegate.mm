#import "iOSHelpshiftDelegate.h"

#import "Environment/Apple/AppleDetail.h"

#import "Environment/iOS/iOSLog.h"

@implementation iOSHelpshiftDelegate

#pragma mark -

@synthesize m_helpshift;

- (instancetype _Nonnull)initWithHelpshift:(id<iOSHelpshiftInterface> _Nonnull)_helpshift {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_helpshift = _helpshift;

    return self;
}

- (void) handleHelpshiftEvent:(nonnull NSString *)_eventName withData:(nullable NSDictionary *)_data {
    id<iOSHelpshiftProviderInterface> provider = [self.m_helpshift getProvider];

    if (provider == nil) {
        return;
    }

    if ([_eventName isEqualToString:HelpshiftEventNameSessionStarted]) {
        IOS_LOGGER_MESSAGE(@"session started.");

        [AppleDetail addMainQueueOperation:^{
            [provider sessionStarted];
        }];
    } else if ([_eventName isEqualToString:HelpshiftEventNameSessionEnded]) {
        IOS_LOGGER_MESSAGE(@"session ended.");

        [AppleDetail addMainQueueOperation:^{
            [provider sessionEnded];
        }];
    } else if ([_eventName isEqualToString:HelpshiftEventNameReceivedUnreadMessageCount]) {
        NSInteger count = [_data[HelpshiftEventDataUnreadMessageCount] integerValue];
        NSInteger countInCache = [_data[HelpshiftEventDataUnreadMessageCountIsFromCache] integerValue];

        IOS_LOGGER_MESSAGE(@"unread count: %ld unreadCount from cache %ld", (long)count, (long)countInCache);

        [AppleDetail addMainQueueOperation:^{
            [provider receivedUnreadMessage:count countInCache:countInCache];
        }];
    } else if ([_eventName isEqualToString:HelpshiftEventNameConversationStatus]) {
        NSString * issueId = [self convertToString:[_data objectForKey:HelpshiftEventDataLatestIssueId]];
        NSString * publishId = [self convertToString:[_data objectForKey:HelpshiftEventDataLatestIssuePublishId]];
        bool issueOpen = [_data[HelpshiftEventDataIsIssueOpen] boolValue];

        IOS_LOGGER_MESSAGE(@"issue id: %@, publish id: %@, is issue open: %d", issueId, publishId, issueOpen );

        [AppleDetail addMainQueueOperation:^{
            [provider conversationStatus:issueId publishId:publishId issueOpen:issueOpen];
        }];
    } else if ([_eventName isEqualToString:HelpshiftEventNameWidgetToggle]) {
        bool visible = [_data[HelpshiftEventDataVisible] boolValue];

        IOS_LOGGER_MESSAGE(@"is chat screen visible: %d", visible);

        [AppleDetail addMainQueueOperation:^{
            [provider eventWidgetToggle:visible];
        }];
    } else if ([_eventName isEqualToString:HelpshiftEventNameMessageAdd]) {
        NSString * body = [self convertToString:[_data objectForKey:HelpshiftEventDataMessageBody]];
        NSString * type = [self convertToString:[_data objectForKey:HelpshiftEventDataMessageType]];

        IOS_LOGGER_MESSAGE(@"new message added with body: %@, with type: %@", body, type);

        [AppleDetail addMainQueueOperation:^{
            [provider eventMessageAdd:body type:type];
        }];
    } else if ([_eventName isEqualToString:HelpshiftEventNameConversationStart]) {
        NSString * text = [self convertToString:[_data objectForKey:HelpshiftEventDataMessage]];
        IOS_LOGGER_MESSAGE(@"conversation started with text: %@", text);

        [AppleDetail addMainQueueOperation:^{
            [provider converstationStart:text];
        }];
    } else if ([_eventName isEqualToString:HelpshiftEventNameCSATSubmit]) {
        NSString * rating = [self convertToString:[_data objectForKey:HelpshiftEventDataRating]];
        NSString * feedback = [self convertToString:[_data objectForKey:HelpshiftEventDataAdditionalFeedback]];

        IOS_LOGGER_MESSAGE(@"CSAT Submitted with rating: %@, with feedback: %@", rating, feedback);

        [AppleDetail addMainQueueOperation:^{
            [provider eventCSATSubmit:rating feedback:feedback];
        }];
    } else if ([_eventName isEqualToString:HelpshiftEventNameConversationEnd]) {
        IOS_LOGGER_MESSAGE(@"conversation ended.");

        [AppleDetail addMainQueueOperation:^{
            [provider converstationEnded];
        }];
    } else if ([_eventName isEqualToString:HelpshiftEventNameConversationRejected]) {
        IOS_LOGGER_MESSAGE(@"conversation rejected.");

        [AppleDetail addMainQueueOperation:^{
            [provider converstationRejected];
        }];
    } else if ([_eventName isEqualToString:HelpshiftEventNameConversationResolved]) {
        IOS_LOGGER_MESSAGE(@"conversation resolved.");

        [AppleDetail addMainQueueOperation:^{
            [provider converstationResolved];
        }];
    } else if ([_eventName isEqualToString:HelpshiftEventNameConversationReopened]) {
        IOS_LOGGER_MESSAGE(@"conversation reopened.");

        [AppleDetail addMainQueueOperation:^{
            [provider converstationReopen];
        }];
    }
}


- (void) authenticationFailedForUserWithReason:(HelpshiftAuthenticationFailureReason)_reason {
    id<iOSHelpshiftProviderInterface> provider = [self.m_helpshift getProvider];

    if (provider == nil) {
        return;
    }

    switch (_reason) {
        case HelpshiftAuthenticationFailureReasonInvalidAuthToken: {
            IOS_LOGGER_MESSAGE(@"authentication Failed - InvalidAuthToken");

            [AppleDetail addMainQueueOperation:^{
                [provider authenticationInvalidAuthToken];
            }];
        }break;
        case HelpshiftAuthenticationFailureReasonAuthTokenNotProvided: {
            IOS_LOGGER_MESSAGE(@"authentication Failed - AuthTokenNotProvided");

            [AppleDetail addMainQueueOperation:^{
                [provider authenticationTokenNotProvided];
            }];
        }break;
        default: {
            IOS_LOGGER_MESSAGE(@"authentication Failed - UNKNOWN");

            [AppleDetail addMainQueueOperation:^{
                [provider authenticationUnknownError];
            }];
        }break;
    }
}

- (NSString * _Nonnull) convertToString:(nullable NSObject*)_object {
    if (_object == nil) {
        return @"empty";
    }

    NSString * value = [NSString stringWithFormat:@"%@", _object];

    return value;
}

@end
