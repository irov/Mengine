#pragma once

#include "Kernel/LoggerBase.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    class MacOSSentryLogger
        : public LoggerBase
    {
    public:
        MacOSSentryLogger();
        ~MacOSSentryLogger() override;

    protected:
        void _log( const LoggerRecordInterfacePtr & _record ) override;
    };
    //////////////////////////////////////////////////////////////////////////
    typedef IntrusivePtr<MacOSSentryLogger, LoggerInterface> MacOSSentryLoggerPtr;
    //////////////////////////////////////////////////////////////////////////
}
