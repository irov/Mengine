#import "AppleSentry.h"

#include "Kernel/BuildMode.h"

@import Sentry;

@implementation AppleSentry

+ (void)configureOptions:(SentryOptions *)_options dsn:(NSString *)_dsn {
    const Mengine::Char * buildVersion = Mengine::Helper::getBuildVersion();
    const Mengine::Char * buildNumber = Mengine::Helper::getBuildNumberString();
    const Mengine::Char * environment = MENGINE_BUILD_PUBLISH_VALUE( "production", "debug" );

    _options.dsn = _dsn;
    _options.debug = NO;
    _options.releaseName = @(buildVersion);
    _options.dist = @(buildNumber);
    _options.environment = @(environment);
}

+ (void)captureIssue:(AppleLogRecordParam *)_record level:(SentryLevel)_level {
    SentryException * exception = [[SentryException alloc] initWithValue:_record.LOG_DATA type:_record.LOG_CATEGORY];

    SentryEvent * event = [[SentryEvent alloc] initWithLevel:_level];
    event.exceptions = @[exception];

    [SentrySDK captureEvent:event];
}

+ (void)captureRecord:(AppleLogRecordParam *)_record {
    if ([SentrySDK isEnabled] == NO) {
        return;
    }

    if ((_record.LOG_FILTER & Mengine::LFILTER_PROTECTED) != 0) {
        return;
    }

    NSMutableDictionary * attributes = [NSMutableDictionary dictionary];

    [attributes setObject:_record.LOG_CATEGORY forKey:@"log.category"];
    [attributes setObject:_record.LOG_THREAD forKey:@"log.thread"];

    NSString * file = _record.LOG_FILE;

    if ([file length] != 0) {
        [attributes setObject:file forKey:@"log.file"];
        [attributes setObject:@(_record.LOG_LINE) forKey:@"log.line"];
    }

    NSString * function = _record.LOG_FUNCTION;

    if ([function length] != 0) {
        [attributes setObject:function forKey:@"log.function"];
    }

    SentryLogger * logger = [SentrySDK logger];

    switch (_record.LOG_LEVEL) {
        case Mengine::LM_FATAL: {
            [logger fatal:_record.LOG_DATA attributes:attributes];
            [AppleSentry captureIssue:_record level:kSentryLevelFatal];
        }break;
        case Mengine::LM_ERROR: {
            [logger error:_record.LOG_DATA attributes:attributes];

            if ((_record.LOG_FILTER & Mengine::LFILTER_EXCEPTION) != 0) {
                [AppleSentry captureIssue:_record level:kSentryLevelError];
            }
        }break;
        case Mengine::LM_WARNING: {
            [logger warn:_record.LOG_DATA attributes:attributes];
        }break;
#if defined(MENGINE_DEBUG)
        case Mengine::LM_MESSAGE_RELEASE:
        case Mengine::LM_MESSAGE: {
            [logger info:_record.LOG_DATA attributes:attributes];
        }break;
#endif
        default: {
            //Empty
        }break;
    }
}

@end
