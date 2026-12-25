#import "AppleSemaphoreService.h"

@implementation AppleSemaphoreService

+ (instancetype)sharedInstance {
    static AppleSemaphoreService * sharedInstance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        sharedInstance = [[AppleSemaphoreService alloc] init];
    });
    return sharedInstance;
}

- (instancetype)init {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_semaphores = [[NSMutableDictionary alloc] init];

    return self;
}

- (void)activateSemaphore:(NSString * _Nonnull)_name withValue:(id _Nullable)_value {
    NSMutableArray<AppleSemaphoreListenerNSProxy *> * listeners;
    @synchronized (self) {
        AppleSemaphore * semaphore = self.m_semaphores[_name];

        if (semaphore == nil) {
            semaphore = [[AppleSemaphore alloc] initWithActivated:YES value:_value];

            self.m_semaphores[_name] = semaphore;

            return;
        }

        if ([semaphore isActivated] == YES) {
            return;
        }

        listeners = [semaphore activate:_value];
    }

    for (AppleSemaphoreListenerNSProxy * proxy in listeners) {
        [proxy invoke:_value];
    }
}

- (void)deactivateSemaphore:(NSString * _Nonnull)_name {
    @synchronized (self) {
        [self.m_semaphores removeObjectForKey:_name];
    }
}

- (void)waitSemaphore:(NSString * _Nonnull)_name withListener:(AppleSemaphoreListenerNSProxy * _Nonnull)_listener {
    id value;
    @synchronized (self) {
        AppleSemaphore * semaphore = self.m_semaphores[_name];

        if (semaphore == nil) {
            semaphore = [[AppleSemaphore alloc] initWithActivated:NO value:nil];
            [semaphore addListener:_listener];

            self.m_semaphores[_name] = semaphore;

            return;
        }

        if ([semaphore isActivated] == NO) {
            [semaphore addListener:_listener];

            return;
        }

        value = [semaphore getValue];
    }

    [_listener invoke:value];
}

- (void)clearSemaphores {
    @synchronized (self) {
        [self.m_semaphores removeAllObjects];
    }
}

@end
