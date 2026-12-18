#pragma once

#include "Box2DInterface.h"

#include "Environment/Python/PythonCallbackProvider.h"

namespace Mengine
{
    class PythonBox2DContactListener
        : public Box2DContactListenerInterface
        , public PythonCallbackProvider
    {
        DECLARE_FACTORABLE( PythonBox2DContactListener );

    public:
        PythonBox2DContactListener( const pybind::callable & _callback, const pybind::args & _args );
        ~PythonBox2DContactListener() override;

    protected:
        void onBox2DContactEvent( EBox2DContactEventType _type, const Box2DBodyInterfacePtr & _bodyA, const Box2DBodyInterfacePtr & _bodyB, const mt::vec2f & _point, const mt::vec2f & _normal, float _value ) override;
    };
}
