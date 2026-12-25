#pragma once

#include "Config/Config.h"

#import "Environment/iOS/iOSUserParam.h"

@protocol iOSPluginUserIdDelegateInterface <NSObject>

- (void)onUserId:(iOSUserParam *)_user;
- (void)onRemoveUserData;

@end
