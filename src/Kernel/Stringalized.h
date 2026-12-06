#pragma once

#include "Kernel/ConstString.h"
#include "Kernel/FilePath.h"
#include "Kernel/Tags.h"
#include "Kernel/Resolution.h"
#include "Kernel/Color.h"
#include "Kernel/AspectRatioViewport.h"
#include "Kernel/PathString.h"
#include "Kernel/PathWString.h"
#include "Kernel/URLString.h"
#include "Kernel/String.h"
#include "Kernel/WString.h"

#include "Config/Char.h"
#include "Config/Limits.h"
#include "Config/StdInt.h"
#include "Config/StdDef.h"

#include "math/vec2.h"
#include "math/vec3.h"
#include "math/vec4.h"
#include "math/uv4.h"

//////////////////////////////////////////////////////////////////////////
// Decimal text lengths exclude the terminating null character.
#define MENGINE_STRINGALIZED_INT8_MAX_LENGTH 4
#define MENGINE_STRINGALIZED_UINT8_MAX_LENGTH 3
#define MENGINE_STRINGALIZED_INT16_MAX_LENGTH 6
#define MENGINE_STRINGALIZED_UINT16_MAX_LENGTH 5
#define MENGINE_STRINGALIZED_INT32_MAX_LENGTH 11
#define MENGINE_STRINGALIZED_UINT32_MAX_LENGTH 10
#define MENGINE_STRINGALIZED_INT64_MAX_LENGTH 20
#define MENGINE_STRINGALIZED_UINT64_MAX_LENGTH 20

// Reserve space for a multibyte radix character, the sign, and a signed three-digit %g exponent.
#define MENGINE_STRINGALIZED_FLOAT_MAX_LENGTH (MENGINE_FLT_DECIMAL_DIG + MENGINE_MB_LEN_MAX + 6)
#define MENGINE_STRINGALIZED_DOUBLE_MAX_LENGTH (MENGINE_DBL_DECIMAL_DIG + MENGINE_MB_LEN_MAX + 6)

#define MENGINE_STRINGALIZED_VEC2F_MAX_LENGTH (MENGINE_STRINGALIZED_FLOAT_MAX_LENGTH * 2 + 1)
#define MENGINE_STRINGALIZED_VEC3F_MAX_LENGTH (MENGINE_STRINGALIZED_FLOAT_MAX_LENGTH * 3 + 2)
#define MENGINE_STRINGALIZED_UV4F_MAX_LENGTH (MENGINE_STRINGALIZED_FLOAT_MAX_LENGTH * 8 + 7)
#define MENGINE_STRINGALIZED_COLOR_MAX_LENGTH (MENGINE_STRINGALIZED_FLOAT_MAX_LENGTH * 4 + 3)
//////////////////////////////////////////////////////////////////////////

namespace Mengine
{
    namespace Helper
    {
        //////////////////////////////////////////////////////////////////////////
        bool stringalized( const Char * _string, bool * const _value );
        bool stringalized( const Char * _string, int8_t * const _value );
        bool stringalized( const Char * _string, uint8_t * const _value );
        bool stringalized( const Char * _string, int16_t * const _value );
        bool stringalized( const Char * _string, uint16_t * const _value );
        bool stringalized( const Char * _string, int32_t * const _value );
        bool stringalized( const Char * _string, uint32_t * const _value );
        bool stringalized( const Char * _string, int64_t * const _value );
        bool stringalized( const Char * _string, uint64_t * const _value );
#if defined(MENGINE_STRINGALIZED_SIZE_T)
        bool stringalized( const Char * _string, size_t * const _value );
#endif
        bool stringalized( const Char * _string, float * const _value );
        bool stringalized( const Char * _string, double * const _value );
        bool stringalized( const Char * _string, mt::vec2f * const _value );
        bool stringalized( const Char * _string, mt::vec3f * const _value );
        bool stringalized( const Char * _string, mt::vec4f * const _value );
        bool stringalized( const Char * _string, mt::uv4f * const _value );
        bool stringalized( const Char * _string, const Char ** const _value );
        bool stringalized( const Char * _string, String * const _value );
        bool stringalized( const Char * _string, PathString * const _value );
        bool stringalized( const Char * _string, URLString * const _value );
        bool stringalized( const Char * _string, ConstString * const _value );
        bool stringalized( const Char * _string, FilePath * const _value );
        bool stringalized( const Char * _string, Tags * const _value );
        bool stringalized( const Char * _string, Resolution * const _value );
        bool stringalized( const Char * _string, Color * const _value );
        bool stringalized( const Char * _string, AspectRatioViewport * const _value );
        //////////////////////////////////////////////////////////////////////////
        bool stringalized( bool _value, Char * const _string, size_t _capacity );
        bool stringalized( int8_t _value, Char * const _string, size_t _capacity );
        bool stringalized( uint8_t _value, Char * const _string, size_t _capacity );
        bool stringalized( int16_t _value, Char * const _string, size_t _capacity );
        bool stringalized( uint16_t _value, Char * const _string, size_t _capacity );
        bool stringalized( int32_t _value, Char * const _string, size_t _capacity );
        bool stringalized( uint32_t _value, Char * const _string, size_t _capacity );
        bool stringalized( int64_t _value, Char * const _string, size_t _capacity );
        bool stringalized( uint64_t _value, Char * const _string, size_t _capacity );
#if defined(MENGINE_STRINGALIZED_SIZE_T)
        bool stringalized( size_t _value, Char * const _string, size_t _capacity );
#endif
        bool stringalized( float _value, Char * const _string, size_t _capacity );
        bool stringalized( double _value, Char * const _string, size_t _capacity );
        bool stringalized( const mt::vec2f & _value, Char * const _string, size_t _capacity );
        bool stringalized( const mt::vec3f & _value, Char * const _string, size_t _capacity );
        bool stringalized( const mt::vec4f & _value, Char * const _string, size_t _capacity );
        bool stringalized( const mt::uv4f & _value, Char * const _string, size_t _capacity );
        bool stringalized( const Char * _value, Char * const _string, size_t _capacity );
        bool stringalized( const String & _value, Char * const _string, size_t _capacity );
        bool stringalized( const PathString & _value, Char * const _string, size_t _capacity );
        bool stringalized( const URLString & _value, Char * const _string, size_t _capacity );
        bool stringalized( const ConstString & _value, Char * const _string, size_t _capacity );
        bool stringalized( const FilePath & _value, Char * const _string, size_t _capacity );
        bool stringalized( const Tags & _value, Char * const _string, size_t _capacity );
        bool stringalized( const Resolution & _value, Char * const _string, size_t _capacity );
        bool stringalized( const Color & _value, Char * const _string, size_t _capacity );
        bool stringalized( const AspectRatioViewport & _value, Char * const _string, size_t _capacity );
        //////////////////////////////////////////////////////////////////////////
        bool stringalized( bool _value, WChar * const _string, size_t _capacity );
        bool stringalized( int8_t _value, WChar * const _string, size_t _capacity );
        bool stringalized( uint8_t _value, WChar * const _string, size_t _capacity );
        bool stringalized( int16_t _value, WChar * const _string, size_t _capacity );
        bool stringalized( uint16_t _value, WChar * const _string, size_t _capacity );
        bool stringalized( int32_t _value, WChar * const _string, size_t _capacity );
        bool stringalized( uint32_t _value, WChar * const _string, size_t _capacity );
        bool stringalized( int64_t _value, WChar * const _string, size_t _capacity );
        bool stringalized( uint64_t _value, WChar * const _string, size_t _capacity );
#if defined(MENGINE_STRINGALIZED_SIZE_T)
        bool stringalized( size_t _value, WChar * const _string, size_t _capacity );
#endif
        bool stringalized( float _value, WChar * const _string, size_t _capacity );
        bool stringalized( double _value, WChar * const _string, size_t _capacity );
        bool stringalized( const mt::vec2f & _value, WChar * const _string, size_t _capacity );
        bool stringalized( const mt::vec3f & _value, WChar * const _string, size_t _capacity );
        bool stringalized( const mt::vec4f & _value, WChar * const _string, size_t _capacity );
        bool stringalized( const mt::uv4f & _value, WChar * const _string, size_t _capacity );
        bool stringalized( const WChar * _value, WChar * const _string, size_t _capacity );
        bool stringalized( const PathWString * _value, WChar * const _string, size_t _capacity );
        bool stringalized( const WString & _value, WChar * const _string, size_t _capacity );
        bool stringalized( const Resolution & _value, WChar * const _string, size_t _capacity );
        bool stringalized( const Color & _value, WChar * const _string, size_t _capacity );
        bool stringalized( const AspectRatioViewport & _value, WChar * const _string, size_t _capacity );
        //////////////////////////////////////////////////////////////////////////
        template<class T, size_t Capacity>
        bool stringalized( const T & _value, Char( &_string )[Capacity] )
        {
            if( Helper::stringalized( _value, _string, Capacity ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        template<class T, size_t Capacity>
        bool stringalized( const T & _value, WChar( &_string )[Capacity] )
        {
            if( Helper::stringalized( _value, _string, Capacity ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
    }
}