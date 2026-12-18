#include "PythonBox2DContactListener.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    PythonBox2DContactListener::PythonBox2DContactListener( const pybind::callable & _callback, const pybind::args & _args )
        : PythonCallbackProvider( _callback, _args )
    {
    }
    //////////////////////////////////////////////////////////////////////////
    PythonBox2DContactListener::~PythonBox2DContactListener()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    void PythonBox2DContactListener::onBox2DContactEvent( EBox2DContactEventType _type, const Box2DBodyInterfacePtr & _bodyA, const Box2DBodyInterfacePtr & _bodyB, const mt::vec2f & _point, const mt::vec2f & _normal, float _value )
    {
        this->call_cb( _type, _bodyA, _bodyB, _point, _normal, _value );
    }
    //////////////////////////////////////////////////////////////////////////
}
