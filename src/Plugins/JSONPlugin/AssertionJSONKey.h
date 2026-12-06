#pragma once

#include "Kernel/Assertion.h"

#if defined(MENGINE_ASSERTION_DEBUG_ENABLE)
#   include "Config/Char.h"
#   include "Config/StdDef.h"

namespace Mengine
{
    namespace Helper
    {
        bool assertionHasJSONKeyNullByte( const Char * _key, size_t _size );
    }
}

#   define MENGINE_ASSERTION_JSON_KEY_NO_NUL( Key, Size ) MENGINE_ASSERTION_FATAL( Mengine::Helper::assertionHasJSONKeyNullByte( Key, Size ) == false, "JSON object keys must not contain NUL bytes" )
#else
#   define MENGINE_ASSERTION_JSON_KEY_NO_NUL( Key, Size )
#endif
