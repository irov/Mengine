#import "MacOSDetail.h"

#include "Interface/LoggerServiceInterface.h"

#import "Environment/Apple/AppleDetail.h"
#import "Environment/Apple/AppleLog.h"
#import "Environment/Apple/AppleString.h"

#include "Config/StdString.h"

#import <AppKit/AppKit.h>

@implementation MacOSDetail

+ (id<MacOSMainApplicationDelegateInterface>)getMainApplicationDelegate {
    id<MacOSMainApplicationDelegateInterface> delegate = (id<MacOSMainApplicationDelegateInterface>)NSApp.delegate;

    return delegate;
}

+ (void)log:(AppleLogRecordParam *)_record {
    [AppleLog withRecord:_record];

    [AppleDetail addMainQueueOperation:^{
        id<MacOSMainApplicationDelegateInterface> delegate = [MacOSDetail getMainApplicationDelegate];

        [delegate eventLog:_record];
    }];
}

+ (void)forwardLogToEngine:(AppleLogRecordParam *)_record {
    if (SERVICE_PROVIDER_EXIST() == false) {
        return;
    }

    if (SERVICE_IS_INITIALIZE( Mengine::LoggerServiceInterface ) == false) {
        return;
    }

    NSString * threadName = _record.LOG_THREAD ?: @"Unknown";
    Mengine::ConstString thread = [AppleString NSStringToConstString:threadName];

    Mengine::LoggerMessage message;
    message.timestamp = _record.LOG_TIMESTAMP;
    message.category = _record.LOG_CATEGORY.UTF8String;
    message.thread = thread;
    message.level = _record.LOG_LEVEL;
    message.flag = _record.LOG_FLAG;
    message.filter = _record.LOG_FILTER;
    message.color = _record.LOG_COLOR;
    message.file = _record.LOG_FILE.UTF8String;
    message.line = _record.LOG_LINE;
    message.function = _record.LOG_FUNCTION.UTF8String;
    message.data = _record.LOG_DATA.UTF8String;
    message.size = Mengine::StdString::strlen( message.data );

    LOGGER_SERVICE()
        ->logMessage( message );
}

@end
