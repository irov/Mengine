#import "MacOSMetalView.h"

#if defined(MENGINE_ENVIRONMENT_RENDER_METAL)

@interface MacOSMetalView ()

- (void)updateDrawableSize;

@end

@implementation MacOSMetalView {
    NSTrackingArea * _trackingArea;
    id<MTLDevice> _device;
}

- (instancetype)initWithFrame:(NSRect)_frameRect device:(id<MTLDevice>)_metalDevice {
    self = [super initWithFrame:_frameRect];

    if (self == nil) {
        return nil;
    }

    _trackingArea = nil;
    _device = _metalDevice;

    CAMetalLayer * metalLayer = [CAMetalLayer layer];
    metalLayer.device = _device;
    metalLayer.pixelFormat = MTLPixelFormatBGRA8Unorm;
    metalLayer.framebufferOnly = YES;
    metalLayer.opaque = YES;
    metalLayer.presentsWithTransaction = NO;

    self.wantsLayer = YES;
    self.layer = metalLayer;

    [self updateDrawableSize];

    return self;
}

- (BOOL)acceptsFirstResponder {
    return YES;
}

- (BOOL)canBecomeKeyView {
    return YES;
}

- (void)updateTrackingAreas {
    [super updateTrackingAreas];

    if (_trackingArea != nil) {
        [self removeTrackingArea:_trackingArea];
        _trackingArea = nil;
    }

    NSTrackingAreaOptions options = NSTrackingMouseEnteredAndExited |
        NSTrackingMouseMoved |
        NSTrackingActiveInKeyWindow |
        NSTrackingInVisibleRect;

    _trackingArea = [[NSTrackingArea alloc] initWithRect:self.bounds
                                                 options:options
                                                   owner:self
                                                userInfo:nil];

    [self addTrackingArea:_trackingArea];
}

- (void)setFrameSize:(NSSize)_newSize {
    [super setFrameSize:_newSize];
    [self updateDrawableSize];
}

- (void)setBoundsSize:(NSSize)_newSize {
    [super setBoundsSize:_newSize];
    [self updateDrawableSize];
}

- (void)viewDidChangeBackingProperties {
    [super viewDidChangeBackingProperties];
    [self updateDrawableSize];
}

- (void)updateDrawableSize {
    CAMetalLayer * metalLayer = (CAMetalLayer *)self.layer;

    if (metalLayer == nil) {
        return;
    }

    NSRect backingBounds = [self convertRectToBacking:self.bounds];
    CGFloat backingWidth = backingBounds.size.width;
    CGFloat backingHeight = backingBounds.size.height;

    if (backingWidth < 1.0) {
        backingWidth = 1.0;
    }

    if (backingHeight < 1.0) {
        backingHeight = 1.0;
    }

    metalLayer.drawableSize = CGSizeMake( backingWidth, backingHeight );
    metalLayer.contentsScale = [self.window backingScaleFactor] > 0.0 ? [self.window backingScaleFactor] : [NSScreen mainScreen].backingScaleFactor;
}

- (void)updateVSync:(BOOL)_vsync {
    CAMetalLayer * metalLayer = (CAMetalLayer *)self.layer;
    metalLayer.displaySyncEnabled = _vsync;
}

- (NSInteger)drawableWidth {
    CAMetalLayer * metalLayer = (CAMetalLayer *)self.layer;

    return (NSInteger)metalLayer.drawableSize.width;
}

- (NSInteger)drawableHeight {
    CAMetalLayer * metalLayer = (CAMetalLayer *)self.layer;

    return (NSInteger)metalLayer.drawableSize.height;
}

- (id<MTLDevice>)metalDevice {
    return _device;
}

@end

#endif
