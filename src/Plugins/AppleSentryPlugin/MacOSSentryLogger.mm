#import "MacOSSentryLogger.h"

#import "AppleSentry.h"

#import "Environment/Apple/AppleLog.h"

#include "Kernel/LoggerMessage.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    MacOSSentryLogger::MacOSSentryLogger()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    MacOSSentryLogger::~MacOSSentryLogger()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    void MacOSSentryLogger::_log( const LoggerRecordInterfacePtr & _record )
    {
        LoggerMessage message;
        _record->getMessage( &message );

        @autoreleasepool {
            AppleLogRecordParam * record = [AppleLog getRecordFromMessage:message];

            [AppleSentry captureRecord:record];
        }
    }
    //////////////////////////////////////////////////////////////////////////
}
