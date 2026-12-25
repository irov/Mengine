#import "MacOSApplicationDelegate.h"

#import "Interface/PlatformServiceInterface.h"
#import "Interface/ApplicationInterface.h"

#import "Environment/MacOS/MacOSPlatformServiceExtensionInterface.h"

#import "Environment/Apple/AppleGameControllerInput.h"

@interface MacOSApplicationDelegate ()

@property (nonatomic, strong) AppleGameControllerInput * m_gameControllerInput;

@end

@implementation MacOSApplicationDelegate

- (void)applicationDidFinishLaunching:(NSNotification *)_notification {
    MENGINE_UNUSED( _notification );

    self.m_gameControllerInput = [[AppleGameControllerInput alloc] init];
    [self.m_gameControllerInput start];
}

- (void)applicationDidBecomeActive:(NSNotification *)_notification {
    MENGINE_UNUSED( _notification );

    if (SERVICE_PROVIDER_EXIST() == false || SERVICE_IS_INITIALIZE( Mengine::PlatformServiceInterface ) == false) {
        return;
    }

    Mengine::MacOSPlatformServiceExtensionInterface * extension = PLATFORM_SERVICE()
        ->getDynamicUnknown();

    extension->handleApplicationDidBecomeActive();
}

- (void)applicationWillResignActive:(NSNotification *)_notification {
    MENGINE_UNUSED( _notification );

    if (SERVICE_PROVIDER_EXIST() == false || SERVICE_IS_INITIALIZE( Mengine::PlatformServiceInterface ) == false) {
        return;
    }

    Mengine::MacOSPlatformServiceExtensionInterface * extension = PLATFORM_SERVICE()
        ->getDynamicUnknown();

    extension->handleApplicationWillResignActive();
}

- (NSApplicationTerminateReply)applicationShouldTerminate:(NSApplication *)_sender {
    MENGINE_UNUSED( _sender );

    if (SERVICE_PROVIDER_EXIST() == true && SERVICE_IS_INITIALIZE( Mengine::ApplicationInterface ) == true) {
        APPLICATION_SERVICE()
            ->quit();
    }

    return NSTerminateNow;
}

- (void)applicationWillTerminate:(NSNotification *)_notification {
    MENGINE_UNUSED( _notification );

    [self.m_gameControllerInput stop];
    self.m_gameControllerInput = nil;

    if (SERVICE_PROVIDER_EXIST() == false || SERVICE_IS_INITIALIZE( Mengine::PlatformServiceInterface ) == false) {
        return;
    }

    Mengine::MacOSPlatformServiceExtensionInterface * extension = PLATFORM_SERVICE()
        ->getDynamicUnknown();

    extension->handleApplicationWillTerminate();
}

- (BOOL)applicationShouldTerminateAfterLastWindowClosed:(NSApplication *)_sender {
    MENGINE_UNUSED( _sender );

    return YES;
}

- (BOOL)applicationSupportsSecureRestorableState:(NSApplication *)_application {
    MENGINE_UNUSED( _application );

    return YES;
}

- (BOOL)applicationShouldSaveApplicationState:(NSApplication *)_application {
    MENGINE_UNUSED( _application );

    return NO;
}

- (BOOL)applicationShouldRestoreApplicationState:(NSApplication *)_application {
    MENGINE_UNUSED( _application );

    return NO;
}

@end
