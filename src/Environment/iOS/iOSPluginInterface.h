#pragma once

#include "Config/Config.h"

#import <UIKit/UIKit.h>

@protocol iOSPluginInterface <NSObject>

#pragma mark - UIApplicationDelegate

- (BOOL)application:(UIApplication *)_application didFinishLaunchingWithOptions:(NSDictionary *)_launchOptions;

@optional
- (void)onBootstrapBegin:(NSArray<NSString *> *)_arguments;
- (void)onBootstrapEnd;
- (void)onRunBegin;
- (void)onRunEnd;
- (void)onLoopBegin;
- (void)onLoopEnd;
- (void)onStopBegin;
- (void)onStopEnd;
- (void)onFinalize;

#pragma mark - UISceneSession

@optional
- (BOOL)application:(UIApplication *)_application didPostLaunchingWithOptions:(NSDictionary *)_launchOptions;

- (void)applicationWillResignActive:(UIApplication *)_application;
- (void)applicationDidEnterBackground:(UIApplication *)_application;
- (void)applicationWillEnterForeground:(UIApplication *)_application;
- (void)applicationDidBecomeActive:(UIApplication *)_application;
- (void)applicationWillTerminate:(UIApplication *)_application;

- (void)application:(UIApplication *)_application didRegisterForRemoteNotificationsWithDeviceToken:(NSData *)_deviceToken;
- (void)application:(UIApplication *)_application didReceiveRemoteNotification:(NSDictionary *)_userInfo fetchCompletionHandler:(void (^)(UIBackgroundFetchResult))_completionHandler;

// opened is YES only for the default action on a remote notification.
- (BOOL)handleRemoteNotification:(NSDictionary *)_userInfo opened:(BOOL)_opened;

- (BOOL)application:(UIApplication *)_application openURL:(NSURL *)_url options:(NSDictionary *)_options;
- (BOOL)application:(UIApplication *)_application continueUserActivity:(NSUserActivity *)_userActivity restorationHandler:(void (^)(NSArray<id<UIUserActivityRestoring>> * _restorableObjects))_restorationHandler;

@end
