#pragma once

#include "Box2DInterface.h"

#include "Environment/Python/PythonCallbackProvider.h"

#include "Kernel/Factorable.h"

namespace Mengine
{
    class PythonBox2DRayCast
        : public Box2DRayCastInterface
        , public PythonCallbackProvider
        , public Factorable
    {
        DECLARE_FACTORABLE( PythonBox2DRayCast );

    public:
        PythonBox2DRayCast( const pybind::callable & _callback, const pybind::args & _args );
        ~PythonBox2DRayCast() override;

    protected:
        float onBox2DRayCast( uint32_t _index, const Box2DBodyInterface * _body, const mt::vec2f & _point, const mt::vec2f & _normal, float _fraction ) override;
    };
}
