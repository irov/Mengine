#pragma once

#import "Environment/Apple/AppleIncluder.h"

@protocol iOSPluginConfigDelegateInterface <NSObject>

- (void)onConfig:(NSDictionary * _Nonnull)_config ids:(NSDictionary * _Nonnull)_ids;

@end
