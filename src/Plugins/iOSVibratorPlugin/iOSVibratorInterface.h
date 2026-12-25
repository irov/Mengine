#pragma once

#import <Foundation/Foundation.h>

@protocol iOSVibratorInterface <NSObject>

+ (instancetype)sharedInstance;

- (void)prepare;
- (void)impact:(CGFloat)_intensity sharpness:(CGFloat)_sharpness;

- (void)mute:(BOOL)_mute;
- (BOOL)isMute;

@end
