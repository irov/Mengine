#pragma once

#import "Environment/Apple/AppleIncluder.h"

@protocol iOSHelpshiftProviderInterface <NSObject>

- (void)sessionStarted;
- (void)sessionEnded;
- (void)receivedUnreadMessage:(NSInteger)_count countInCache:(NSInteger)_countInCache;
- (void)conversationStatus:(NSString *)_issueId publishId:(NSString *)_publishId issueOpen:(BOOL)_issueOpen;
- (void)eventWidgetToggle:(BOOL)_visible;
- (void)eventMessageAdd:(NSString *)_body type:(NSString *)_type;
- (void)converstationStart:(NSString *)_text;
- (void)eventCSATSubmit:(NSString *)_rating feedback:(NSString *)_feedback;
- (void)converstationEnded;
- (void)converstationRejected;
- (void)converstationResolved;
- (void)converstationReopen;

- (void)authenticationInvalidAuthToken;
- (void)authenticationTokenNotProvided;
- (void)authenticationUnknownError;

@end

@protocol iOSHelpshiftInterface <NSObject>

+ (instancetype)sharedInstance;

- (void)setProvider:(id<iOSHelpshiftProviderInterface>)_provider;
- (id<iOSHelpshiftProviderInterface>)getProvider;

- (void)showFAQs;
- (void)showConversation;
- (void)showFAQSection:(NSString *)_sectionId;
- (void)showSingleFAQ:(NSString *)_faqId;
- (void)setLanguage:(NSString *)_language;

@end
