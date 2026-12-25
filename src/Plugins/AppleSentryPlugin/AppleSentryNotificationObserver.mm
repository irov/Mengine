#import "AppleSentryNotificationObserver.h"

#include "Interface/EnvironmentServiceInterface.h"
#include "Interface/ApplicationInterface.h"
#include "Interface/ServiceInterface.h"

#import "Environment/Apple/AppleBundle.h"

#include "Kernel/BuildMode.h"
#include "Kernel/Logger.h"
#include "Kernel/LoggerHelper.h"
#include "Kernel/NotificationHelper.h"
#include "Kernel/TimestampHelper.h"

@import Sentry;

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    AppleSentryNotificationObserver::AppleSentryNotificationObserver()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    AppleSentryNotificationObserver::~AppleSentryNotificationObserver()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    void AppleSentryNotificationObserver::initialize()
    {
        NOTIFICATION_ADDOBSERVERMETHOD_THIS( NOTIFICATOR_BOOTSTRAPPER_CREATE_APPLICATION, &AppleSentryNotificationObserver::notifyCreateApplication_, MENGINE_DOCUMENT_FACTORABLE );
        NOTIFICATION_ADDOBSERVERMETHOD_THIS( NOTIFICATOR_ASSERTION, &AppleSentryNotificationObserver::notifyAssertion_, MENGINE_DOCUMENT_FACTORABLE );
        NOTIFICATION_ADDOBSERVERMETHOD_THIS( NOTIFICATOR_ERROR, &AppleSentryNotificationObserver::notifyError_, MENGINE_DOCUMENT_FACTORABLE );
        NOTIFICATION_ADDOBSERVERMETHOD_THIS( NOTIFICATOR_ENGINE_STOP, &AppleSentryNotificationObserver::notifyEngineStop_, MENGINE_DOCUMENT_FACTORABLE );

        this->notifyCreateApplication_();
    }
    //////////////////////////////////////////////////////////////////////////
    void AppleSentryNotificationObserver::finalize()
    {
        if( SERVICE_IS_INITIALIZE( NotificationServiceInterface ) == true )
        {
            NOTIFICATION_REMOVEOBSERVER_THIS( NOTIFICATOR_BOOTSTRAPPER_CREATE_APPLICATION );
            NOTIFICATION_REMOVEOBSERVER_THIS( NOTIFICATOR_ASSERTION );
            NOTIFICATION_REMOVEOBSERVER_THIS( NOTIFICATOR_ERROR );
            NOTIFICATION_REMOVEOBSERVER_THIS( NOTIFICATOR_ENGINE_STOP );
        }

        [SentrySDK close];
    }
    //////////////////////////////////////////////////////////////////////////
    void AppleSentryNotificationObserver::notifyCreateApplication_()
    {
        [SentrySDK configureScope:^(SentryScope * _Nonnull _scope) {
            NSString * bundleIdentifier = [AppleBundle getIdentifier];

            LOGGER_INFO_PROTECTED( "sentry", "sentry set extra [Application: %s]"
                , [bundleIdentifier UTF8String]
            );

            [_scope setExtraValue:bundleIdentifier forKey:@"Application"];

            if( SERVICE_IS_INITIALIZE( ApplicationInterface ) == true )
            {
                Char companyName[MENGINE_APPLICATION_COMPANY_MAXNAME + 1] = {'\0'};
                APPLICATION_SERVICE()
                    ->getCompanyName( companyName );

                LOGGER_INFO_PROTECTED( "sentry", "sentry set extra [Company: %s]"
                    , companyName
                );

                [_scope setExtraValue:@(companyName) forKey:@"Company"];

                Char projectName[MENGINE_APPLICATION_PROJECT_MAXNAME + 1] = {'\0'};
                APPLICATION_SERVICE()
                    ->getProjectName( projectName );

                LOGGER_INFO_PROTECTED( "sentry", "sentry set extra [Project: %s]"
                    , projectName
                );

                [_scope setExtraValue:@(projectName) forKey:@"Project"];

                uint32_t projectVersion = APPLICATION_SERVICE()
                    ->getProjectVersion();

                LOGGER_INFO_PROTECTED( "sentry", "sentry set extra [Version: %u]"
                    , projectVersion
                );

                [_scope setExtraValue:@(projectVersion) forKey:@"Version"];
            }

#ifdef MENGINE_DEBUG
            if( SERVICE_IS_INITIALIZE( EnvironmentServiceInterface ) == true )
            {
                Char userName[MENGINE_ENVIRONMENT_USER_MAXNAME + 1] = {'\0'};
                ENVIRONMENT_SERVICE()
                    ->getUserName( userName );

                LOGGER_INFO_PROTECTED( "sentry", "sentry set extra [User: %s]"
                    , userName
                );

                [_scope setExtraValue:@(userName) forKey:@"User"];
            }
#endif

            bool debugMode = Helper::isDebugMode();

            LOGGER_INFO_PROTECTED( "sentry", "sentry set extra [Debug: %u]"
                , debugMode
            );

            [_scope setExtraValue:@(debugMode) forKey:@"Debug"];

            bool developmentMode = Helper::isDevelopmentMode();

            LOGGER_INFO_PROTECTED( "sentry", "sentry set extra [Development: %u]"
                , developmentMode
            );

            [_scope setExtraValue:@(developmentMode) forKey:@"Development"];

            bool masterMode = Helper::isMasterRelease();

            LOGGER_INFO_PROTECTED( "sentry", "sentry set extra [Master: %u]"
                , masterMode
            );

            [_scope setExtraValue:@(masterMode) forKey:@"Master"];

            bool publishMode = Helper::isBuildPublish();

            LOGGER_INFO_PROTECTED( "sentry", "sentry set extra [Publish: %u]"
                , publishMode
            );

            [_scope setExtraValue:@(publishMode) forKey:@"Publish"];

            const Char * engineGitSHA1 = Helper::getEngineGitSHA1();

            LOGGER_INFO_PROTECTED( "sentry", "sentry set extra [Engine Commit: %s]"
                , engineGitSHA1
            );

            [_scope setExtraValue:@(engineGitSHA1) forKey:@"Engine Commit"];

            const Char * buildDate = Helper::getBuildDate();

            LOGGER_INFO_PROTECTED( "sentry", "sentry set extra [Build Date: %s]"
                , buildDate
            );

            [_scope setExtraValue:@(buildDate) forKey:@"Build Date"];

            const Char * buildUsername = Helper::getBuildUsername();

            LOGGER_INFO_PROTECTED( "sentry", "sentry set extra [Build Username: %s]"
                , buildUsername
            );

            [_scope setExtraValue:@(buildUsername) forKey:@"Build Username"];

            Timestamp timestamp = Helper::getSystemTimestamp();

            constexpr size_t logDateCapacity = 256;
            Char logDate[logDateCapacity + 1] = {'\0'};
            Helper::makeLoggerShortDate( timestamp, "%02u:%02u:%02u:%04u", logDate, 0, logDateCapacity );

            [_scope setExtraValue:@(logDate) forKey:@"Log Date"];

            [_scope setExtraValue:@NO forKey:@"Engine Stop"];
        }];
    }
    //////////////////////////////////////////////////////////////////////////
    void AppleSentryNotificationObserver::notifyAssertion_( const Char * _category, EAssertionLevel _level, const Char * _test, const Char * _file, int32_t _line, const Char * _function, const Char * _message )
    {
        MENGINE_UNUSED( _category );

        if( _level < ASSERTION_LEVEL_FATAL )
        {
            return;
        }

        [SentrySDK configureScope:^(SentryScope * _Nonnull _scope) {
            [_scope setExtraValue:@(_test) forKey:@"Assertion Test"];
            [_scope setExtraValue:@(_file) forKey:@"Assertion File"];
            [_scope setExtraValue:@(_line) forKey:@"Assertion Line"];
            [_scope setExtraValue:@(_function) forKey:@"Assertion Function"];
        }];

        NSError * error = [NSError errorWithDomain:@(_message) code:0 userInfo:nil];
        [SentrySDK captureError:error];
    }
    //////////////////////////////////////////////////////////////////////////
    void AppleSentryNotificationObserver::notifyError_( const Char * _category, EErrorLevel _level, const Char * _file, int32_t _line, const Char * _function, const Char * _message )
    {
        MENGINE_UNUSED( _category );

        [SentrySDK configureScope:^(SentryScope * _Nonnull _scope) {
            [_scope setExtraValue:@(_level) forKey:@"Error Level"];
            [_scope setExtraValue:@(_file) forKey:@"Error File"];
            [_scope setExtraValue:@(_line) forKey:@"Error Line"];
            [_scope setExtraValue:@(_function) forKey:@"Error Function"];
        }];

        NSError * error = [NSError errorWithDomain:@(_message) code:0 userInfo:nil];
        [SentrySDK captureError:error];
    }
    //////////////////////////////////////////////////////////////////////////
    void AppleSentryNotificationObserver::notifyEngineStop_()
    {
        [SentrySDK configureScope:^(SentryScope * _Nonnull _scope) {
            [_scope setExtraValue:@YES forKey:@"Engine Stop"];
        }];
    }
    //////////////////////////////////////////////////////////////////////////
}
