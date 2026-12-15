#pragma once

#include "Interface/RenderScissorInterface.h"

#include "Kernel/BaseTransformation.h"
#include "Kernel/Node.h"
#include "Kernel/Viewport.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    class RenderScissor
        : public Node
        , public RenderScissorInterface
        , protected BaseTransformation
    {
        DECLARE_FACTORABLE( RenderScissor );
        DECLARE_VISITABLE( Node );
        DECLARE_TRANSFORMABLE();

    public:
        RenderScissor();
        ~RenderScissor() override;

    public:
        void setScissorViewport( const Viewport & _viewport );
        const Viewport & getScissorViewport() const;

        void setIntersectParent( bool _intersectParent );

    public:
        const Viewport & getScissorViewportWM() const override;

    protected:
        void _invalidateWorldMatrix() const override;

        const RenderScissorInterface * findParentScissor_() const;

    protected:
        Viewport m_viewport;

        bool m_intersectParent;
        mutable Viewport m_viewportWM;
        mutable Viewport m_clippedViewportWM;
        mutable bool m_invalidateViewport;
    };
    //////////////////////////////////////////////////////////////////////////
    typedef IntrusivePtr<RenderScissor, RenderScissorInterface> RenderScissorPtr;
    //////////////////////////////////////////////////////////////////////////
}
