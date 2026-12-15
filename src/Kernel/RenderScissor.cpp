#include "RenderScissor.h"

#include "Interface/RenderInterface.h"

#include "Kernel/ViewportHelper.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    RenderScissor::RenderScissor()
        : m_intersectParent( false )
        , m_invalidateViewport( true )
    {
    }
    //////////////////////////////////////////////////////////////////////////
    RenderScissor::~RenderScissor()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    void RenderScissor::setScissorViewport( const Viewport & _viewport )
    {
        m_viewport = _viewport;
        m_invalidateViewport = true;
    }
    //////////////////////////////////////////////////////////////////////////
    const Viewport & RenderScissor::getScissorViewport() const
    {
        return m_viewport;
    }
    //////////////////////////////////////////////////////////////////////////
    void RenderScissor::setIntersectParent( bool _intersectParent )
    {
        m_intersectParent = _intersectParent;
    }
    //////////////////////////////////////////////////////////////////////////
    const Viewport & RenderScissor::getScissorViewportWM() const
    {
        if( m_invalidateViewport == true )
        {
            const mt::mat4f & wm = this->getWorldMatrix();

            Helper::calcViewportBounds( m_viewport, wm, &m_viewportWM );

            m_invalidateViewport = false;
        }

        if( m_intersectParent == false )
        {
            return m_viewportWM;
        }

        const RenderScissorInterface * parent = this->findParentScissor_();

        if( parent == nullptr )
        {
            return m_viewportWM;
        }

        m_clippedViewportWM = m_viewportWM;

        const Viewport & parentViewportWM = parent->getScissorViewportWM();

        m_clippedViewportWM.clamp( parentViewportWM );

        return m_clippedViewportWM;
    }
    //////////////////////////////////////////////////////////////////////////
    const RenderScissorInterface * RenderScissor::findParentScissor_() const
    {
        const Node * owner = this->getParent();

        if( owner == nullptr )
        {
            return nullptr;
        }

        const RenderInterface * render = owner->getRender();

        if( render == nullptr )
        {
            return nullptr;
        }

        for( const RenderInterface * parent = render->getTotalRelationRender(); parent != nullptr; parent = parent->getTotalRelationRender() )
        {
            const RenderScissorInterfacePtr & parentScissor = parent->getRenderScissor();
            const RenderScissorInterface * scissor = parentScissor.get();

            if( scissor == nullptr )
            {
                continue;
            }

            if( scissor == this )
            {
                continue;
            }

            return scissor;
        }

        return nullptr;
    }
    //////////////////////////////////////////////////////////////////////////
    void RenderScissor::_invalidateWorldMatrix() const
    {
        m_invalidateViewport = true;
    }
    //////////////////////////////////////////////////////////////////////////
}
