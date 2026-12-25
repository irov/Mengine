#pragma once

#import "Environment/Apple/AppleIncluder.h"

@protocol iOSPluginAttributionDelegateInterface <NSObject>

- (void)onAttribution:(NSString * _Nonnull)_name value:(id _Nonnull)_value;

@end
