#pragma once

#import "Environment/MacOS/MacOSMainApplicationDelegateInterface.h"

#import <AppKit/AppKit.h>

@interface MacOSApplicationDelegate : NSObject<NSApplicationDelegate, MacOSMainApplicationDelegateInterface>
@end
