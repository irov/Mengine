#include "ViewportHelper.h"

#include "Config/Limits.h"
#include "Config/StdMath.h"

#include "math/box2.h"

namespace Mengine
{
    namespace Helper
    {
        //////////////////////////////////////////////////////////////////////////
        namespace Detail
        {
            //////////////////////////////////////////////////////////////////////////
            static void extendBoundsToCameraPlane( const mt::vec4f & _front, const mt::vec4f & _behind, mt::box2f * const _bounds )
            {
                // The sign at w = 0 gives the direction in which each projected coordinate diverges.
                double x = static_cast<double>(_behind.x) * _front.w - static_cast<double>(_front.x) * _behind.w;
                double y = static_cast<double>(_behind.y) * _front.w - static_cast<double>(_front.y) * _behind.w;

                if( x < 0.0 )
                {
                    _bounds->minimum.x = -MENGINE_FLT_MAX;
                }
                else if( x > 0.0 )
                {
                    _bounds->maximum.x = MENGINE_FLT_MAX;
                }

                if( y < 0.0 )
                {
                    _bounds->minimum.y = -MENGINE_FLT_MAX;
                }
                else if( y > 0.0 )
                {
                    _bounds->maximum.y = MENGINE_FLT_MAX;
                }
            }
            //////////////////////////////////////////////////////////////////////////
            static uint32_t roundPixel( float _value )
            {
                if( _value <= 0.f )
                {
                    return 0;
                }

                uint32_t pixel = static_cast<uint32_t>(StdMath::lround( _value ));

                return pixel;
            }
            //////////////////////////////////////////////////////////////////////////
        }
        //////////////////////////////////////////////////////////////////////////
        void calcViewportBounds( const Viewport & _viewport, const mt::mat4f & _matrix, Viewport * const _bounds )
        {
            if( _viewport.empty() == true )
            {
                *_bounds = Viewport();

                return;
            }

            mt::vec4f corners[] = {
                {_viewport.begin.x, _viewport.begin.y, 0.f, 1.f},
                {_viewport.end.x, _viewport.begin.y, 0.f, 1.f},
                {_viewport.end.x, _viewport.end.y, 0.f, 1.f},
                {_viewport.begin.x, _viewport.end.y, 0.f, 1.f}
            };

            for( mt::vec4f & corner : corners )
            {
                corner = corner * _matrix;
            }

            mt::box2f bounds;
            mt::box2_insideout( &bounds );

            const mt::vec4f * previous = &corners[3];

            for( const mt::vec4f & corner : corners )
            {
                if( corner.w > 0.f )
                {
                    mt::vec2f point( corner.x / corner.w, corner.y / corner.w );

                    mt::box2_add_internal_point( &bounds, point );

                    if( previous->w <= 0.f )
                    {
                        Detail::extendBoundsToCameraPlane( corner, *previous, &bounds );
                    }
                }
                else if( previous->w > 0.f )
                {
                    Detail::extendBoundsToCameraPlane( *previous, corner, &bounds );
                }

                previous = &corner;
            }

            _bounds->setRectangle( bounds.minimum, bounds.maximum );

            if( _bounds->empty() == true )
            {
                *_bounds = Viewport();
            }
        }
        //////////////////////////////////////////////////////////////////////////
        void projectScissorViewport( const Viewport & _scissorWM, const mt::mat4f & _viewProjection, const Viewport & _viewport, Viewport * const _scissor )
        {
            if( _viewport.empty() == true )
            {
                *_scissor = Viewport();

                return;
            }

            Viewport clip;
            Helper::calcViewportBounds( _scissorWM, _viewProjection, &clip );

            if( clip.empty() == true )
            {
                *_scissor = Viewport();

                return;
            }

            clip.clamp( mt::vec2f( -1.f, -1.f ), mt::vec2f( 1.f, 1.f ) );

            mt::vec2f halfSize = _viewport.size() * 0.5f;

            _scissor->begin.x = _viewport.begin.x + (1.f + clip.begin.x) * halfSize.x;
            _scissor->begin.y = _viewport.begin.y + (1.f - clip.end.y) * halfSize.y;
            _scissor->end.x = _viewport.begin.x + (1.f + clip.end.x) * halfSize.x;
            _scissor->end.y = _viewport.begin.y + (1.f - clip.begin.y) * halfSize.y;
            _scissor->clamp( _viewport );
        }
        //////////////////////////////////////////////////////////////////////////
        void calcViewportRect( const Viewport & _viewport, Rect * const _rect )
        {
            if( _viewport.empty() == true )
            {
                *_rect = Rect();

                return;
            }

            // Round shared edges before computing extents or flipping the origin for OpenGL.
            _rect->left = Detail::roundPixel( _viewport.begin.x );
            _rect->top = Detail::roundPixel( _viewport.begin.y );
            _rect->right = Detail::roundPixel( _viewport.end.x );
            _rect->bottom = Detail::roundPixel( _viewport.end.y );
        }
        //////////////////////////////////////////////////////////////////////////
        bool findBestAspectViewport( const VectorAspectRatioViewports & _aspectRatioViewports, float _aspect, float * const _bestAspect, Viewport * const _viewport )
        {
            if( _aspectRatioViewports.empty() == true )
            {
                return false;
            }

            float minimal_aspect = 100.f;

            for( const AspectRatioViewport & aspectRatioViewport : _aspectRatioViewports )
            {
                float aspect = aspectRatioViewport.width / aspectRatioViewport.height;

                float delta_aspect = StdMath::fabsf( _aspect - aspect );

                if( delta_aspect >= minimal_aspect )
                {
                    continue;
                }

                minimal_aspect = delta_aspect;

                if( _bestAspect != nullptr )
                {
                    *_bestAspect = aspect;
                }

                if( _viewport != nullptr )
                {
                    *_viewport = aspectRatioViewport.viewport;
                }
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
    }
}

