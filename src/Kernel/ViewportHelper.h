#pragma once

#include "Kernel/Rect.h"
#include "Kernel/VectorAspectRatioViewports.h"
#include "Kernel/Viewport.h"

namespace Mengine
{
    namespace Helper
    {
        //////////////////////////////////////////////////////////////////////////
        void calcViewportBounds( const Viewport & _viewport, const mt::mat4f & _matrix, Viewport * const _bounds );
        void projectScissorViewport( const Viewport & _scissorWM, const mt::mat4f & _viewProjection, const Viewport & _viewport, Viewport * const _scissor );
        void calcViewportRect( const Viewport & _viewport, Rect * const _rect );
        //////////////////////////////////////////////////////////////////////////
        bool findBestAspectViewport( const VectorAspectRatioViewports & _aspectRatioViewports, float _aspect, float * const _bestAspect, Viewport * const _viewport );
        //////////////////////////////////////////////////////////////////////////
    }
}
