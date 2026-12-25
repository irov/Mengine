#pragma once

#include "Kernel/Factorable.h"
#include "Kernel/Observable.h"
#include "Kernel/AssertionLevel.h"
#include "Kernel/ErrorLevel.h"

#include "Config/Char.h"
#include "Config/StdInt.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    class AppleSentryNotificationObserver
        : public Factorable
        , public Observable
    {
    public:
        AppleSentryNotificationObserver();
        ~AppleSentryNotificationObserver() override;

    public:
        void initialize();
        void finalize();

    protected:
        void notifyCreateApplication_();
        void notifyAssertion_( const Char * _category, EAssertionLevel _level, const Char * _test, const Char * _file, int32_t _line, const Char * _function, const Char * _message );
        void notifyError_( const Char * _category, EErrorLevel _level, const Char * _file, int32_t _line, const Char * _function, const Char * _message );
        void notifyEngineStop_();
    };
    //////////////////////////////////////////////////////////////////////////
    typedef IntrusivePtr<AppleSentryNotificationObserver> AppleSentryNotificationObserverPtr;
    //////////////////////////////////////////////////////////////////////////
}
