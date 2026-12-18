#include "iOSNativePythonSemaphoreListener.h"

#include "iOSNativePythonTypeCast.h"

#include "Kernel/ThreadHelper.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    iOSNativePythonSemaphoreListener::iOSNativePythonSemaphoreListener( const pybind::callable & _cb, const pybind::args & _args )
        : PythonCallbackProvider( _cb, _args )
    {
    }
    //////////////////////////////////////////////////////////////////////////
    iOSNativePythonSemaphoreListener::~iOSNativePythonSemaphoreListener()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    void iOSNativePythonSemaphoreListener::invoke( id _value )
    {
        iOSNativePythonSemaphoreListenerPtr keep = iOSNativePythonSemaphoreListenerPtr::from( this );

        Helper::dispatchMainThreadEvent( [keep, _value]() {
            keep->call_cb( _value );
        } );
    }
    //////////////////////////////////////////////////////////////////////////
}
