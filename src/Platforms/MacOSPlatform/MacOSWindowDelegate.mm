#import "MacOSWindowDelegate.h"

@implementation MacOSWindowDelegate {
    Mengine::MacOSPlatformService * _service;
}

- (instancetype)initWithPlatformService:(Mengine::MacOSPlatformService *)_platformService {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    _service = _platformService;

    return self;
}

- (void)windowDidResize:(NSNotification *)_notification {
    MENGINE_UNUSED( _notification );

    _service->handleWindowDidResize();
}

- (void)windowDidBecomeKey:(NSNotification *)_notification {
    MENGINE_UNUSED( _notification );

    _service->handleWindowDidBecomeKey();
}

- (void)windowDidResignKey:(NSNotification *)_notification {
    MENGINE_UNUSED( _notification );

    _service->handleWindowDidResignKey();
}

- (void)windowDidMiniaturize:(NSNotification *)_notification {
    MENGINE_UNUSED( _notification );

    _service->handleWindowDidMiniaturize();
}

- (void)windowDidDeminiaturize:(NSNotification *)_notification {
    MENGINE_UNUSED( _notification );

    _service->handleWindowDidDeminiaturize();
}

- (void)windowWillClose:(NSNotification *)_notification {
    MENGINE_UNUSED( _notification );

    _service->handleWindowWillClose();
}

@end
