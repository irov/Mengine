#pragma once

#include "Kernel/Assertion.h"

#if defined(MENGINE_DEBUG) && defined(MENGINE_ASSERTION_DEBUG_ENABLE)
#   include "Environment/Python/PythonForwardDeclaration.h"

namespace Mengine
{
    namespace Helper
    {
        bool assertionHasJSONCircularReference( pybind::kernel_interface * _kernel, PyObject * _value );
    }
}

#   define MENGINE_ASSERTION_JSON_CIRCULAR_REFERENCE( Kernel, Value, ... ) MENGINE_ASSERTION_FATAL( Mengine::Helper::assertionHasJSONCircularReference( Kernel, Value ) == false, __VA_ARGS__ )
#else
#   define MENGINE_ASSERTION_JSON_CIRCULAR_REFERENCE( Kernel, Value, ... )
#endif
