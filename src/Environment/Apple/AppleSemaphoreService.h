#pragma once

#import "Environment/Apple/AppleIncluder.h"
#import "Environment/Apple/AppleSemaphore.h"

@interface AppleSemaphoreService : NSObject

+ (instancetype _Nonnull) sharedInstance;

- (void)activateSemaphore:(NSString* _Nonnull)_name withValue:(id _Nullable)_value;
- (void)deactivateSemaphore:(NSString* _Nonnull)_name;
- (void)waitSemaphore:(NSString* _Nonnull)_name withListener:(AppleSemaphoreListenerNSProxy * _Nonnull)_listener;
- (void)clearSemaphores;

@property (nonatomic, strong) NSMutableDictionary<NSString *, AppleSemaphore *> * _Nonnull m_semaphores;

@end
