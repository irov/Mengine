#pragma once

#import <UIKit/UIKit.h>

typedef void (^iOSSafeAreaViewportChangedCallback)(void);

@protocol iOSSafeAreaProviderInterface <NSObject>

- (BOOL)getSafeAreaViewport:(CGRect * _Nonnull)_viewport;
- (void)setSafeAreaViewportChangedCallback:(iOSSafeAreaViewportChangedCallback _Nullable)_callback;

@end
