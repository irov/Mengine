#include "iOSLogger.h"

#import "Environment/Apple/AppleLog.h"
#import "Environment/iOS/iOSDetail.h"

#include "Kernel/LoggerHelper.h"

#include "Config/StdString.h"
#include "Config/Path.h"

#define MENGINE_APPLE_LOG_MAX_MESSAGE 1024

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    iOSLogger::iOSLogger()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    iOSLogger::~iOSLogger()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    void iOSLogger::_log( const LoggerRecordInterfacePtr & _record )
    {
        LoggerMessage message;
        _record->getMessage( &message );

        AppleLogRecordParam * record = [AppleLog getRecordFromMessage:message];

        [iOSDetail log:record];
    }
    //////////////////////////////////////////////////////////////////////////
}
