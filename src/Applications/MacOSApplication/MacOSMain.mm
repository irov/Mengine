#import "Environment/Apple/AppleApplicationConfig.h"
#import "Environment/MacOS/MacOSApplication.h"
#import "Environment/MacOS/MacOSDetail.h"
#import "Environment/MacOS/MacOSUtils.h"

#import "MacOSApplicationDelegate.h"

#import "MacOSApplication.h"

#import "Kernel/Configuration.h"

#import "Config/StdString.h"

#import <AppKit/AppKit.h>

//////////////////////////////////////////////////////////////////////////
static bool hasCLILaunchArgument( int _argc, char * _argv[] )
{
    for( int index = 1; index != _argc; ++index )
    {
        if( Mengine::StdString::strcmp( _argv[index], "--cli" ) == 0 )
        {
            return true;
        }
    }

    return false;
}
//////////////////////////////////////////////////////////////////////////
int main(int _argc, char * _argv[]) {
    @autoreleasepool {
        Mengine::Configuration configuration;
        bool CLI = hasCLILaunchArgument( _argc, _argv );
        configuration.silentDialog = CLI;
        configuration.nopause = CLI;
        configuration.noAlreadyRunning = CLI;
        configuration.muteSound = CLI;

        [NSApplication sharedApplication];
        MacOSApplicationDelegate * applicationDelegate NS_VALID_UNTIL_END_OF_SCOPE = [[MacOSApplicationDelegate alloc] init];
        [NSApp setDelegate:applicationDelegate];

        [MacOSApplication.sharedInstance initialize];

        Mengine::MacOSApplication application;

        if (application.bootstrap( _argc, _argv, configuration ) == false) {
            if (configuration.silentDialog == false) {
                Mengine::Helper::MacOSShowFatalAlert( "Mengine initialize", "Mengine invalid bootstrap" );
            }

            application.finalize();

            return EXIT_FAILURE;
        }

        NSMutableArray<id<MacOSProxyApplicationDelegateInterface>> * proxyDelegates = [NSMutableArray array];
        NSArray<NSString *> * proxyClassNames = [AppleApplicationConfig getDelegateClassNames];
        NSString * proxyError = nil;

        if ([MacOSDetail createProxyDelegates:proxyDelegates classNames:proxyClassNames error:&proxyError] == NO) {
            NSLog( @"[ERROR] %@"
                , proxyError
            );

            if (configuration.silentDialog == false) {
                Mengine::Helper::MacOSShowFatalAlert( "Mengine initialize", [proxyError UTF8String] );
            }

            [proxyDelegates removeAllObjects];
            application.finalize();

            return EXIT_FAILURE;
        }

        if (application.initialize() == false) {
            if (configuration.silentDialog == false) {
                Mengine::Helper::MacOSShowFatalAlert( "Mengine initialize", "Mengine invalid initialize" );
            }

            [proxyDelegates removeAllObjects];
            application.finalize();

            return EXIT_FAILURE;
        }

        application.loop();
        [proxyDelegates removeAllObjects];
        application.finalize();

        return EXIT_SUCCESS;
    }
}
