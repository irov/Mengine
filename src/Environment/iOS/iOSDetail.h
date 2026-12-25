#pragma once

#import "Environment/Apple/AppleIncluder.h"
#import "Environment/Apple/AppleLogRecordParam.h"

#import "Environment/iOS/iOSAdRevenueParam.h"
#import "Environment/iOS/iOSAppTrackingTransparencyParam.h"
#import "Environment/iOS/iOSUIMainApplicationDelegateInterface.h"

#import <UIKit/UIKit.h>

@interface iOSDetail : NSObject

+ (NSString * _Nonnull)getBuildNumber;
+ (NSString * _Nonnull)getBuildVersion;

+ (NSString * _Nonnull)getDeviceId;
+ (NSString * _Nonnull)getDeviceName;
+ (NSString * _Nonnull)getDeviceModel;

+ (NSString * _Nonnull)getSystemVersion;

+ (BOOL)isAppTrackingTransparencyAllowed;
+ (NSString * _Nonnull)getIDFA;
+ (BOOL)isValidIDFA;

+ (UIWindow * _Nonnull)getRootWindow;
+ (UIView * _Nonnull)getRootView;
+ (UIViewController * _Nonnull)getRootViewController;
+ (NSUUID * _Nonnull)getAdIdentifier;

+ (NSObject<iOSUIMainApplicationDelegateInterface> * _Nonnull)getUIMainApplicationDelegate;

+ (id _Nullable)getPluginDelegateOfClass:(Class _Nonnull)_delegateClass;
+ (id _Nullable)getPluginDelegateOfProtocol:(Protocol * _Nonnull)_delegateProtocol;

+ (void)setUserId:(iOSUserParam * _Nonnull)_userId;
+ (void)removeUserData;
+ (void)adRevenue:(iOSAdRevenueParam * _Nonnull)_revenue;
+ (void)appTrackingTransparency:(iOSAppTrackingTransparencyParam * _Nonnull)_tracking;
+ (void)log:(AppleLogRecordParam * _Nonnull)_record;
+ (void)config:(NSDictionary * _Nonnull)_config ids:(NSDictionary * _Nonnull)_ids;

+ (void)addDidBecomeActiveOperationWithCompletion:(void (^ _Nonnull)(void (^ _Nonnull _completion)(void)))_block;

+ (BOOL)hasSystemWindows;

+ (NSString * _Nonnull)pathForTemporaryFileWithPrefix:(NSString * _Nonnull)_prefix ext:(NSString * _Nonnull)_ext;

+ (void)showToast:(NSString * _Nonnull)_message;

+ (void)showFatalAlertWithMessage:(NSString * _Nonnull)_message;

+ (void)showOkAlertWithTitle:(NSString * _Nonnull)_title
                    message:(NSString * _Nonnull)_message
                         ok:(void (^ _Nonnull)(void) _Nonnull)_ok;

+ (void)showOkAlertWithViewController:(UIViewController * _Nonnull)_viewController
                               title:(NSString * _Nonnull)_title
                             message:(NSString * _Nonnull)_message
                                  ok:(void (^ _Nonnull)(void) _Nonnull)_ok;

+ (void)showAreYouSureAlertDialogWithTitle:(NSString * _Nonnull)_title
                                  message:(NSString * _Nonnull)_message
                                    delay:(NSTimeInterval)_delayMillis
                                      yes:(void (^ _Nonnull)(void) _Nonnull)_yes
                                   cancel:(void (^ _Nonnull)(void) _Nonnull)_cancel;

+ (void)showAreYouSureAlertDialogWithContext:(UIViewController * _Nonnull)_viewController
                                      title:(NSString * _Nonnull)_title
                                    message:(NSString * _Nonnull)_message
                                      delay:(NSTimeInterval)_delayMillis
                                        yes:(void (^ _Nonnull)(void) _Nonnull)_yes
                                     cancel:(void (^ _Nonnull)(void) _Nonnull)_cancel;

@end
