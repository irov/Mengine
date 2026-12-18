#include "PythonBox2DRayCast.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    PythonBox2DRayCast::PythonBox2DRayCast( const pybind::callable & _callback, const pybind::args & _args )
        : PythonCallbackProvider( _callback, _args )
    {
    }
    //////////////////////////////////////////////////////////////////////////
    PythonBox2DRayCast::~PythonBox2DRayCast()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    float PythonBox2DRayCast::onBox2DRayCast( uint32_t _index, const Box2DBodyInterface * _body, const mt::vec2f & _point, const mt::vec2f & _normal, float _fraction )
    {
        Box2DBodyInterfacePtr body = Box2DBodyInterfacePtr::from( _body );
        pybind::object result = this->call_cb( _index, body, _point, _normal, _fraction );

        if( result.is_none() == true )
        {
            return _fraction;
        }

        return result.extract();
    }
    //////////////////////////////////////////////////////////////////////////
}
