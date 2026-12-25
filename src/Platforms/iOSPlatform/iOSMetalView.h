#pragma once

#include "Config/Config.h"

#if defined(MENGINE_ENVIRONMENT_RENDER_METAL)

#import <UIKit/UIKit.h>
#import <Metal/Metal.h>
#import <QuartzCore/CAMetalLayer.h>

@interface iOSMetalView : UIView

- (instancetype)initWithFrame:(CGRect)_frame device:(id<MTLDevice>)_metalDevice;


- (NSInteger)drawableWidth;
- (NSInteger)drawableHeight;

- (id<MTLDevice>)metalDevice;

@end

#endif
