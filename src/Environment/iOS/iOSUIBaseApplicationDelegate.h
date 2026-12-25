#pragma once

#import "Environment/iOS/iOSUIMainApplicationDelegateInterface.h"

#import <UIKit/UIKit.h>

@interface iOSUIBaseApplicationDelegate : NSObject<UIApplicationDelegate, iOSUIMainApplicationDelegateInterface>

- (instancetype _Nullable)initWithPluginDelegates:(NSArray<NSString *> * _Nonnull)_pluginDelegates;

- (void)handleApplicationDidBecomeActive:(UIApplication * _Nonnull)_application;
- (void)handleApplicationWillEnterForeground:(UIApplication * _Nonnull)_application;
- (void)handleApplicationDidEnterBackground:(UIApplication * _Nonnull)_application;
- (void)handleApplicationWillResignActive:(UIApplication * _Nonnull)_application;
- (void)handleApplicationWillTerminate:(UIApplication * _Nonnull)_application;

- (void)forEachPluginWithSelector:(SEL _Nonnull)_selector block:(void (^ _Nonnull)(id<iOSPluginInterface> _Nonnull _plugin))_block;

- (void)onApplicationDidFinishLaunching;
- (void)onApplicationDidBecomeActive;
- (void)onApplicationWillEnterForeground;
- (void)onApplicationDidEnterBackground;
- (void)onApplicationWillResignActive;
- (void)onApplicationWillTerminate;

- (void)reportFatalLaunchFailure:(NSString * _Nonnull)_format, ... NS_FORMAT_FUNCTION(1, 2);

@end
