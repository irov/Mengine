#pragma once

#import "Environment/Apple/AppleIncluder.h"

@interface iOSStoreKitEntitlements : NSObject

+ (instancetype _Nonnull)sharedInstance;

- (void)add:(NSString * _Nonnull)_productIdentifier;
- (void)remove:(NSString * _Nonnull)_productIdentifier;
- (BOOL)isPurchased:(NSString * _Nonnull)_productIdentifier;

@end
