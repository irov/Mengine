#pragma once

#import "Environment/Apple/AppleIncluder.h"
#import "Environment/iOS/iOSPluginInterface.h"
#import "Environment/iOS/iOSPluginLoggerDelegateInterface.h"
#import "Environment/iOS/iOSPluginConfigDelegateInterface.h"
#import "Environment/iOS/iOSPluginAnalyticDelegateInterface.h"
#import "Environment/iOS/iOSPluginAttributionDelegateInterface.h"
#import "Environment/iOS/iOSPluginUserIdDelegateInterface.h"
#import "Environment/iOS/iOSPluginAdRevenueDelegateInterface.h"
#import "Environment/iOS/iOSPluginAppTrackingTransparencyDelegateInterface.h"
#import "Environment/iOS/iOSPluginTransparencyConsentDelegateInterface.h"
#import "Environment/iOS/iOSAnalyticsEventCategory.h"

@protocol iOSUIMainApplicationDelegateInterface <NSObject>

- (NSArray<iOSPluginInterface> * _Nonnull)getPlugins;
- (NSArray<iOSPluginLoggerDelegateInterface> * _Nonnull)getPluginLoggerDelegates;
- (NSArray<iOSPluginConfigDelegateInterface> * _Nonnull)getPluginConfigDelegates;
- (NSArray<iOSPluginAnalyticDelegateInterface> * _Nonnull)getPluginAnalyticDelegates;
- (NSArray<iOSPluginAttributionDelegateInterface> * _Nonnull)getPluginAttributionDelegates;
- (NSArray<iOSPluginUserIdDelegateInterface> * _Nonnull)getPluginUserIdDelegates;
- (NSArray<iOSPluginAdRevenueDelegateInterface> * _Nonnull)getPluginAdRevenueDelegates;
- (NSArray<iOSPluginAppTrackingTransparencyDelegateInterface> *_Nonnull)getPluginAppTrackingTransparencyDelegates;
- (NSArray<iOSPluginTransparencyConsentDelegateInterface> * _Nonnull)getPluginTransparencyConsentDelegates;

- (id _Nullable)getPluginDelegateOfClass:(Class _Nonnull)_delegateClass;
- (id _Nullable)getPluginDelegateOfProtocol:(Protocol * _Nonnull)_protocol;

- (void)eventLog:(AppleLogRecordParam * _Nonnull)_record;

- (void)eventConfig:(NSDictionary * _Nonnull)_config ids:(NSDictionary * _Nonnull)_ids;

- (void)eventAnalytic:(NSString * _Nonnull)_event category:(iOSAnalyticsEventCategory)_category params:(NSDictionary * _Nonnull)_params;
- (void)eventAnalyticScreen:(NSString * _Nonnull)_name type:(NSString * _Nonnull)_type;
- (void)eventAnalyticFlush;

- (void)eventAttribution:(NSString * _Nonnull)_name value:(id _Nonnull)_value;

- (void)eventSetUserId:(iOSUserParam * _Nonnull)_userId;
- (void)eventRemoveUserData;

- (void)eventAdRevenue:(iOSAdRevenueParam * _Nonnull)_revenue;
- (void)eventAppTrackingTransparency:(iOSAppTrackingTransparencyParam * _Nonnull)_tracking;
- (void)eventTransparencyConsent:(iOSTransparencyConsentParam * _Nonnull)_consent;

- (void)addDidBecomeActiveOperationWithCompletion:(void (^ _Nonnull)(void (^ _Nonnull _completion)(void)))_block;

@end
