#import "AppleSemaphore.h"

@implementation AppleSemaphore

- (instancetype)initWithActivated:(BOOL)_activated value:(id)_value {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_activated = _activated;
    self.m_value = _value;
    self.m_listeners = [NSMutableArray array];

    return self;
}

- (BOOL)isActivated {
    return self.m_activated;
}

- (id)getValue {
    return self.m_value;
}

- (NSMutableArray<AppleSemaphoreListenerNSProxy *> *)activate:(id)_value {
    self.m_value = _value;
    self.m_activated = YES;
    
    NSMutableArray<AppleSemaphoreListenerNSProxy*> * listeners = self.m_listeners;
    
    self.m_listeners = nil;
    
    return listeners;
}

- (void)addListener:(AppleSemaphoreListenerNSProxy *)_listener {
    [self.m_listeners addObject:_listener];
}

@end
