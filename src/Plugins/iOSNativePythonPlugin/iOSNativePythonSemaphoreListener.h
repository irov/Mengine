#pragma once

#import "Environment/Apple/AppleSemaphoreListenerInterface.h"

#include "Environment/Python/PythonCallbackProvider.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    class iOSNativePythonSemaphoreListener
        : public AppleSemaphoreListenerInterface
        , public PythonCallbackProvider
    {
        DECLARE_FACTORABLE( iOSNativePythonSemaphoreListener );

    public:
        iOSNativePythonSemaphoreListener( const pybind::callable & _cb, const pybind::args & _args );
        ~iOSNativePythonSemaphoreListener() override;

    protected:
        void invoke( id _value ) override;
    };
    //////////////////////////////////////////////////////////////////////////
    typedef IntrusivePtr<iOSNativePythonSemaphoreListener, AppleSemaphoreListenerInterface> iOSNativePythonSemaphoreListenerPtr;
    //////////////////////////////////////////////////////////////////////////
}
