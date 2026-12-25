#pragma once

#import "Environment/Apple/AppleIncluder.h"
#import "Environment/Apple/AppleSemaphoreListenerInterface.h"
#include "Environment/Python/PythonIncluder.h"

@protocol iOSNativePythonInterface <NSObject>

+ (instancetype _Nonnull)sharedInstance;

- (pybind::object)addAppleCallback:(NSString * _Nullable)_plugin
                             method:(NSString * _Nullable)_method
                           callback:(const pybind::object &)_cb
                               args:(const pybind::args &)_args;
- (void)removeAppleCallback:(NSString * _Nullable)_plugin
                     method:(NSString * _Nullable)_method
                   callback:(const pybind::object &)_cb;

- (void)activateSemaphore:(NSString * _Nonnull)_name withValue:(id _Nullable)_value;
- (Mengine::AppleSemaphoreListenerInterfacePtr)waitSemaphore:(NSString * _Nonnull)_name
                                                    listener:(const Mengine::AppleSemaphoreListenerInterfacePtr &)_listener;

@end
