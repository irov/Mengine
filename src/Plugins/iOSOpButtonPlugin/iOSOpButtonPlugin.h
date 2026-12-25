#pragma once

#import "Environment/iOS/iOSPluginInterface.h"
#import "Environment/iOS/iOSPluginLoggerDelegateInterface.h"
#import "Environment/iOS/iOSPluginAnalyticDelegateInterface.h"
#import "Environment/iOS/iOSPluginAdRevenueDelegateInterface.h"
#import "Environment/iOS/iOSPluginTransparencyConsentDelegateInterface.h"

@interface iOSOpButtonPlugin : NSObject<iOSPluginInterface, iOSPluginLoggerDelegateInterface, iOSPluginAnalyticDelegateInterface, iOSPluginAdRevenueDelegateInterface, iOSPluginTransparencyConsentDelegateInterface>

@property (atomic, assign) BOOL m_playerAllowed;

+ (instancetype)sharedInstance;

- (BOOL)addCommandButton:(NSString *)_tabName identifier:(NSString *)_identifier title:(NSString *)_title handler:(void (^)(void))_handler;
- (BOOL)setCommandTab:(NSString *)_tabName layout:(NSString *)_layout handler:(void (^)(NSString *, id))_handler;
- (void)removeCommandTab:(NSString *)_tabName;

@end
