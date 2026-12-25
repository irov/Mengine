#pragma once

#import "Environment/Apple/AppleIncluder.h"
#import "Environment/Apple/AppleSemaphoreListenerNSProxy.h"

@interface AppleSemaphore : NSObject

- (instancetype _Nonnull) initWithActivated:(BOOL)_activated value:(id _Nullable)_value;

- (BOOL)isActivated;
- (id _Nullable)getValue;
- (NSMutableArray<AppleSemaphoreListenerNSProxy *> * _Nonnull)activate:(id _Nullable)_value;
- (void)addListener:(AppleSemaphoreListenerNSProxy * _Nonnull)_listener;

@property (nonatomic) BOOL m_activated;
@property (nonatomic, strong) id _Nullable m_value;
@property (nonatomic, strong) NSMutableArray<AppleSemaphoreListenerNSProxy *> * _Nullable m_listeners;

@end
