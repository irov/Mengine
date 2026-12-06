#include "AssertionJSONKey.h"

#if defined(MENGINE_ASSERTION_DEBUG_ENABLE)
#   include "Config/StdAlgorithm.h"

namespace Mengine
{
    namespace Helper
    {
        //////////////////////////////////////////////////////////////////////////
        bool assertionHasJSONKeyNullByte( const Char * _key, size_t _size )
        {
            const Char * keyEnd = _key + _size;
            const Char * nullByte = StdAlgorithm::find( _key, keyEnd, '\0' );

            return nullByte != keyEnd;
        }
        //////////////////////////////////////////////////////////////////////////
    }
}
#endif
