#include "AssertionJSONCircularReference.h"

#if defined(MENGINE_DEBUG) && defined(MENGINE_ASSERTION_DEBUG_ENABLE)
#   include "Environment/Python/PythonIncluder.h"

namespace Mengine
{
    namespace Helper
    {
        //////////////////////////////////////////////////////////////////////////
        namespace Detail
        {
            //////////////////////////////////////////////////////////////////////////
            struct JSONAncestorDesc
            {
                PyObject * value;
                const JSONAncestorDesc * parent;
            };
            //////////////////////////////////////////////////////////////////////////
            static bool hasJSONCircularReference( pybind::kernel_interface * _kernel, PyObject * _value, const JSONAncestorDesc * _parent )
            {
                for( const JSONAncestorDesc * ancestor = _parent; ancestor != nullptr; ancestor = ancestor->parent )
                {
                    if( ancestor->value == _value )
                    {
                        return true;
                    }
                }

                JSONAncestorDesc ancestor;
                ancestor.value = _value;
                ancestor.parent = _parent;

                if( _kernel->list_check( _value ) == true )
                {
                    size_t count = _kernel->list_size( _value );

                    for( size_t index = 0; index != count; ++index )
                    {
                        PyObject * item = _kernel->list_getitem( _value, index );

                        if( hasJSONCircularReference( _kernel, item, &ancestor ) == true )
                        {
                            return true;
                        }
                    }

                    return false;
                }

                if( _kernel->tuple_check( _value ) == true )
                {
                    size_t count = _kernel->tuple_size( _value );

                    for( size_t index = 0; index != count; ++index )
                    {
                        PyObject * item = _kernel->tuple_getitem( _value, index );

                        if( hasJSONCircularReference( _kernel, item, &ancestor ) == true )
                        {
                            return true;
                        }
                    }

                    return false;
                }

                if( _kernel->dict_check( _value ) == true )
                {
                    size_t position = 0;
                    PyObject * key;
                    PyObject * item;
                    while( _kernel->dict_next( _value, &position, &key, &item ) == true )
                    {
                        if( hasJSONCircularReference( _kernel, item, &ancestor ) == true )
                        {
                            return true;
                        }
                    }
                }

                return false;
            }
            //////////////////////////////////////////////////////////////////////////
        }
        //////////////////////////////////////////////////////////////////////////
        bool assertionHasJSONCircularReference( pybind::kernel_interface * _kernel, PyObject * _value )
        {
            if( Detail::hasJSONCircularReference( _kernel, _value, nullptr ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
    }
}
#endif
