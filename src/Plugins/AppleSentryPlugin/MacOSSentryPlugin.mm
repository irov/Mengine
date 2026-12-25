#import "MacOSSentryPlugin.h"

#include "Interface/LoggerServiceInterface.h"

#import "AppleSentry.h"
#import "AppleSentryNotificationObserver.h"
#import "MacOSSentryLogger.h"

#import "Environment/Apple/AppleBundle.h"

#include "Kernel/FactorableUnique.h"
#include "Kernel/OptionHelper.h"

@import Sentry;

@implementation MacOSSentryPlugin {
    Mengine::AppleSentryNotificationObserverPtr m_notificationObserver;
    Mengine::MacOSSentryLoggerPtr m_logger;
}

- (BOOL)isAvailable {
    if (HAS_OPTION( "sentry" ) == true) {
        return YES;
    }

    if (HAS_OPTION( "nosentry" ) == true) {
        return NO;
    }

    if ([AppleBundle getPluginConfigBoolean:@"MengineMacOSSentryPlugin" withKey:@"Available" withDefault:YES] == NO) {
        return NO;
    }

    return YES;
}

- (instancetype _Nonnull)init {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    m_notificationObserver = nullptr;
    m_logger = nullptr;

    return self;
}

- (void)dealloc {
    if (m_logger != nullptr) {
        LOGGER_SERVICE()
            ->unregisterLogger( m_logger );

        m_logger = nullptr;
    }

    if (m_notificationObserver != nullptr) {
        m_notificationObserver->finalize();
        m_notificationObserver = nullptr;
    }
}

#pragma mark - MacOSProxyApplicationDelegateInterface

- (BOOL)application {
    if ([self isAvailable] == NO) {
        return YES;
    }

    NSString * dsn = [AppleBundle getPluginConfigString:@"MengineMacOSSentryPlugin" withKey:@"DSN" withDefault:nil];

    if (dsn == nil) {
        return YES;
    }

    [SentrySDK startWithConfigureOptions:^(SentryOptions * _options) {
        [AppleSentry configureOptions:_options dsn:dsn];
    }];

    if (m_notificationObserver == nullptr) {
        m_notificationObserver = Mengine::Helper::makeFactorableUnique<Mengine::AppleSentryNotificationObserver>( MENGINE_DOCUMENT_FUNCTION );
        m_notificationObserver->initialize();
    }

    Mengine::MacOSSentryLoggerPtr logger = Mengine::Helper::makeFactorableUnique<Mengine::MacOSSentryLogger>( MENGINE_DOCUMENT_FUNCTION );

    uint32_t loggerFilter = MAKE_LOGGER_FILTER( Mengine::LFILTER_PROTECTED );
    logger->setVerboseFilter( loggerFilter );
    logger->setVerboseLevel( MENGINE_DEBUG_VALUE( Mengine::LM_MESSAGE, Mengine::LM_WARNING ) );
    logger->setWriteHistory( true );

    if (LOGGER_SERVICE()
        ->registerLogger( logger ) == false) {
        m_notificationObserver->finalize();
        m_notificationObserver = nullptr;

        return NO;
    }

    m_logger = logger;

    return YES;
}

@end
