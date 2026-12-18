#pragma once

#import "Environment/iOS/iOSPluginInterface.h"
#import "Environment/iOS/iOSPluginConfigDelegateInterface.h"

#import "iOSStoreReviewInterface.h"

@interface iOSStoreReviewPlugin : NSObject<iOSPluginInterface, iOSPluginConfigDelegateInterface, iOSStoreReviewInterface>

@end
