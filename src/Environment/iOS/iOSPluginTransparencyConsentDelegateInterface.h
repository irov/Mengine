#pragma once

#include "Config/Config.h"

#import "Environment/iOS/iOSTransparencyConsentParam.h"

@protocol iOSPluginTransparencyConsentDelegateInterface <NSObject>

- (void)onTransparencyConsent:(iOSTransparencyConsentParam *)_consent;

@end
