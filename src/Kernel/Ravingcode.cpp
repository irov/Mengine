#include "Ravingcode.h"

#include "Config/StdAssert.h"
#include "Config/StdString.h"

#define MENGINE_RAVINGCODE_MAX_COMPLEXITY 64

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    namespace Helper
    {
        //////////////////////////////////////////////////////////////////////////
        void ravingcode( const uint8_t * _secureHash, uint32_t _complexity, const void * _in, size_t _size, void * const _out )
        {
            assert( _complexity != 0 );
            assert( _complexity <= MENGINE_RAVINGCODE_MAX_COMPLEXITY );

            const uint8_t * input = static_cast<const uint8_t *>(_in);
            uint8_t * output = static_cast<uint8_t *>(_out);

            size_t hashSize = sizeof( uint64_t ) * _complexity;
            uint64_t seed[MENGINE_RAVINGCODE_MAX_COMPLEXITY];
            StdString::memcpy( seed, _secureHash, hashSize );

            while( _size != 0 )
            {
                --_size;

                uint32_t index = _size % _complexity;

                seed[index] *= 1103515245U;
                seed[index] += 12345U;
                seed[index] ^= seed[index] << 13;
                seed[index] ^= seed[index] >> 17;
                seed[index] ^= seed[index] << 5;

                uint8_t mask = static_cast<uint8_t>(seed[index]);
                uint8_t value = *input++;
                *output++ = value ^ mask;
            }
        }
        //////////////////////////////////////////////////////////////////////////
    }
    //////////////////////////////////////////////////////////////////////////
}
