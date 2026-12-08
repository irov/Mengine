#include "PolygonHelper.h"

#include "Kernel/MemoryAllocator.h"
#include "Kernel/StlAllocator.h"
#include "Kernel/Deque.h"

#include "math/segment2.h"
#include "math/polygon2.h"
#include "stdex/span.h"

//////////////////////////////////////////////////////////////////////////
namespace Mengine
{
    namespace Helper
    {
        namespace Detail
        {
            //////////////////////////////////////////////////////////////////////////
            static float is_left( const mt::vec2f & p0, const mt::vec2f & p1, const mt::vec2f & p2 )
            {
                return (p1.x - p0.x) * (p2.y - p0.y) - (p2.x - p0.x) * (p1.y - p0.y);
            }
            //////////////////////////////////////////////////////////////////////////
            static bool inside_triangle( float Ax, float Ay, float Bx, float By, float Cx, float Cy, float Px, float Py )
            {
                float ax = Cx - Bx;
                float ay = Cy - By;
                float bx = Ax - Cx;
                float by = Ay - Cy;
                float cx = Bx - Ax;
                float cy = By - Ay;
                float apx = Px - Ax;
                float apy = Py - Ay;
                float bpx = Px - Bx;
                float bpy = Py - By;
                float cpx = Px - Cx;
                float cpy = Py - Cy;
                float aCROSSbp = ax * bpy - ay * bpx;
                float cCROSSap = cx * apy - cy * apx;
                float bCROSScp = bx * cpy - by * cpx;

                return (aCROSSbp >= 0.f) && (bCROSScp >= 0.f) && (cCROSSap >= 0.f);
            }
            //////////////////////////////////////////////////////////////////////////
            static bool snip( const VectorPoints & _points, Polygon::size_type u, Polygon::size_type v, Polygon::size_type w, Polygon::size_type n, VectorPolygonIndices::value_type * const V )
            {
                Polygon::size_type Vu = V[u];
                Polygon::size_type Vv = V[v];
                Polygon::size_type Vw = V[w];

                float Ax = _points[Vu].x;
                float Ay = _points[Vu].y;
                float Bx = _points[Vv].x;
                float By = _points[Vv].y;
                float Cx = _points[Vw].x;
                float Cy = _points[Vw].y;

                float wtf = (Bx - Ax) * (Cy - Ay) - (By - Ay) * (Cx - Ax);

                if( wtf < mt::constant::eps )
                {
                    return false;
                }

                for( Polygon::size_type p = 0; p != n; ++p )
                {
                    if( (p == u) || (p == v) || (p == w) )
                    {
                        continue;
                    }

                    Polygon::size_type Vp = V[p];

                    float Px = _points[Vp].x;
                    float Py = _points[Vp].y;

                    if( Detail::inside_triangle( Ax, Ay, Bx, By, Cx, Cy, Px, Py ) == true )
                    {
                        return false;
                    }
                }

                return true;
            }
            //////////////////////////////////////////////////////////////////////////
        }
        //////////////////////////////////////////////////////////////////////////
        bool intersects( const Polygon & _polygon, const mt::vec2f & _point )
        {
            int32_t wn = 0;

            Polygon::size_type points_size = _polygon.size();

            for( Polygon::size_type i = 0; i != points_size; i++ )
            {
                const mt::vec2f & v0 = _polygon[i];
                const mt::vec2f & v1 = _polygon[(i + 1) % points_size];

                if( v0.y <= _point.y )
                {
                    if( v1.y > _point.y )
                    {
                        if( Detail::is_left( v0, v1, _point ) > 0.f )
                        {
                            ++wn;
                        }
                    }
                }
                else
                {
                    if( v1.y <= _point.y )
                    {
                        if( Detail::is_left( v0, v1, _point ) < 0.f )
                        {
                            --wn;
                        }
                    }
                }
            }

            if( wn == 0 )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        bool intersects( const Polygon & _polygon, const mt::vec2f & _point, float _rx, float _ry )
        {
            if( Helper::intersects( _polygon, _point ) == true )
            {
                return true;
            }

            float rxxinv = 1.f / (_rx * _rx);
            float ryyinv = 1.f / (_ry * _ry);

            Polygon::size_type polygon_size = _polygon.size();

            for( Polygon::size_type
                index = 0,
                index_end = polygon_size;
                index != index_end;
                ++index )
            {
                const mt::vec2f & v0 = _polygon[index + 0];
                const mt::vec2f & v1 = _polygon[(index + 1) % polygon_size];

                mt::vec2f projection;
                mt::segment2_projection_v2( mt::segment2( v0, v1 ), _point, &projection );

                mt::vec2f dp = _point - projection;

                float d = (dp.x * dp.x) * rxxinv + (dp.y * dp.y) * ryyinv;

                if( d <= 1.f )
                {
                    return true;
                }
            }

            return false;
        }
        //////////////////////////////////////////////////////////////////////////
        void centroid( const Polygon & _polygon, mt::vec2f * const _point )
        {
            mt::vec2f centroid_point( 0.f, 0.f );
            float centroid_area = 0.f;

            const VectorPoints & polygon_vertices = _polygon.getPoints();
            Polygon::size_type polygon_count = _polygon.size();

            for( Polygon::size_type i = 0; i != polygon_count - 1; ++i )
            {
                float x0 = polygon_vertices[i + 0].x;
                float y0 = polygon_vertices[i + 0].y;
                float x1 = polygon_vertices[i + 1].x;
                float y1 = polygon_vertices[i + 1].y;

                float a = x0 * y1 - x1 * y0;

                centroid_area += a;

                centroid_point.x += (x0 + x1) * a;
                centroid_point.y += (y0 + y1) * a;
            }

            {
                float x0 = polygon_vertices[polygon_count - 1].x;
                float y0 = polygon_vertices[polygon_count - 1].y;
                float x1 = polygon_vertices[0].x;
                float y1 = polygon_vertices[0].y;

                float a = x0 * y1 - x1 * y0;

                centroid_area += a;

                centroid_point.x += (x0 + x1) * a;
                centroid_point.y += (y0 + y1) * a;
            }

            centroid_area *= 0.5f;

            float centroid_area_inv6 = 6.f / centroid_area;

            centroid_point.x *= centroid_area_inv6;
            centroid_point.y *= centroid_area_inv6;

            *_point = centroid_point;
        }
        //////////////////////////////////////////////////////////////////////////
        bool triangulate( const Polygon & _polygon, VectorPoints * const _result )
        {
            const VectorPoints & polygon_points = _polygon.getPoints();
            VectorPoints::size_type polygon_size = _polygon.size();

            VectorPolygonIndices::value_type n = (VectorPolygonIndices::value_type)polygon_size;

            --n;

            if( n < 3 )
            {
                return false;
            }

            VectorPolygonIndices::value_type * V = Helper::allocateArrayT<VectorPolygonIndices::value_type>( n );  /* we want a counter-clockwise polygon in V */

            float polygon_area = _polygon.area();

            if( polygon_area < 0.f )
            {
                for( VectorPolygonIndices::value_type v = 0; v != n; ++v )
                {
                    V[v] = v;
                }
            }
            else
            {
                for( VectorPolygonIndices::value_type v = 0; v != n; ++v )
                {
                    V[v] = (n - 1) - v;
                }
            }

            VectorPolygonIndices::value_type nv = n;
            VectorPolygonIndices::value_type count = 2 * nv;

            for( VectorPolygonIndices::value_type v = nv - 1; nv > 2; )
            {
                if( 0 == (count--) )
                {
                    Helper::freeArrayT( V );

                    return false;
                }

                VectorPolygonIndices::value_type u = v;

                if( nv <= u )
                {
                    u = 0;
                }

                v = u + 1;

                if( nv <= v )
                {
                    v = 0;
                }

                VectorPolygonIndices::value_type w = v + 1;

                if( nv <= w )
                {
                    w = 0;
                }

                if( Detail::snip( polygon_points, u, v, w, nv, V ) == true )
                {
                    VectorPolygonIndices::value_type a = V[u];
                    VectorPolygonIndices::value_type b = V[v];
                    VectorPolygonIndices::value_type c = V[w];

                    const mt::vec2f & Ca = polygon_points[a];
                    const mt::vec2f & Cb = polygon_points[b];
                    const mt::vec2f & Cc = polygon_points[c];

                    _result->emplace_back( Ca );
                    _result->emplace_back( Cb );
                    _result->emplace_back( Cc );

                    for( VectorPolygonIndices::value_type s = v, t = v + 1; t < nv; s++, t++ )
                    {
                        V[s] = V[t];
                    }

                    --nv;

                    count = 2 * nv;
                }
            }

            Helper::freeArrayT( V );

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        bool triangulate_indices( const Polygon & _polygon, VectorPolygonIndices * const _result )
        {
            const VectorPoints & polygon_points = _polygon.getPoints();
            VectorPoints::size_type polygon_size = _polygon.size();

            VectorPolygonIndices::value_type n = (VectorPolygonIndices::value_type)polygon_size;

            --n;

            if( n < 3 )
            {
                return false;
            }

            VectorPolygonIndices::value_type * V = Helper::allocateArrayT<VectorPolygonIndices::value_type>( n );

            float polygon_area = _polygon.area();

            if( polygon_area < 0.f )
            {
                for( VectorPolygonIndices::value_type v = 0; v < n; v++ )
                {
                    V[v] = v;
                }
            }
            else
            {
                for( VectorPolygonIndices::value_type v = 0; v < n; v++ )
                {
                    V[v] = (n - 1) - v;
                }
            }

            VectorPolygonIndices::value_type nv = n;
            VectorPolygonIndices::value_type count = 2 * nv;

            for( VectorPolygonIndices::value_type v = nv - 1; nv > 2; )
            {
                if( 0 == (count--) )
                {
                    Helper::freeArrayT( V );

                    return false;
                }

                VectorPolygonIndices::value_type u = v;

                if( nv <= u )
                {
                    u = 0;
                }

                v = u + 1;

                if( nv <= v )
                {
                    v = 0;
                }

                VectorPolygonIndices::value_type w = v + 1;

                if( nv <= w )
                {
                    w = 0;
                }

                if( Detail::snip( polygon_points, u, v, w, nv, V ) == true )
                {
                    VectorPolygonIndices::value_type a = V[u];
                    VectorPolygonIndices::value_type b = V[v];
                    VectorPolygonIndices::value_type c = V[w];

                    _result->emplace_back( a );
                    _result->emplace_back( b );
                    _result->emplace_back( c );

                    for( VectorPolygonIndices::value_type s = v, t = v + 1; t < nv; s++, t++ )
                    {
                        V[s] = V[t];
                    }

                    nv--;

                    count = 2 * nv;
                }
            }

            Helper::freeArrayT( V );

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        bool intersects( const Polygon & _lhs, const Polygon & _rhs )
        {
            mt::box2f bb_lhs;
            _lhs.to_box2f( &bb_lhs );

            mt::box2f bb_rhs;
            _rhs.to_box2f( &bb_rhs );

            if( mt::box2_intersect( bb_lhs, bb_rhs ) == false )
            {
                return false;
            }

            const VectorPoints & lhs_points = _lhs.getPoints();
            const VectorPoints & rhs_points = _rhs.getPoints();

            const mt::vec2f * lhs_points_data = lhs_points.data();
            VectorPoints::size_type lhs_points_size = lhs_points.size();

            const mt::vec2f * rhs_points_data = rhs_points.data();
            VectorPoints::size_type rhs_points_size = rhs_points.size();

            if( mt::polygon2_intersect( lhs_points_data, lhs_points_size, rhs_points_data, rhs_points_size ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        void clip( const Polygon & _subject, const Polygon & _window, VectorPoints * const _out )
        {
            size_t windowSize = _window.size();
            float area = _window.area();

            if( _subject.size() < 3 || windowSize < 3 || area == 0.f )
            {
                _out->clear();

                return;
            }

            float winding = area > 0.f ? 1.f : -1.f;
            VectorPoints points = _subject.getPoints();
            VectorPoints clipped;

            for( size_t index = 0, previousIndex = windowSize - 1; index != windowSize && points.empty() == false; previousIndex = index, ++index )
            {
                const mt::vec2f & origin = _window[previousIndex];
                mt::vec2f edge = _window[index] - origin;

                const mt::vec2f * previous = &points.back();
                mt::vec2f previousOffset = *previous - origin;
                float previousDistance = winding * mt::cross_v2( edge, previousOffset );

                clipped.clear();

                for( const mt::vec2f & point : points )
                {
                    mt::vec2f offset = point - origin;
                    float distance = winding * mt::cross_v2( edge, offset );
                    bool inside = distance >= 0.f;
                    bool previousInside = previousDistance >= 0.f;

                    if( previousInside != inside )
                    {
                        float t = previousDistance / (previousDistance - distance);
                        mt::vec2f intersection = *previous + (point - *previous) * t;

                        clipped.emplace_back( intersection );
                    }

                    if( inside == true )
                    {
                        clipped.emplace_back( point );
                    }

                    previous = &point;
                    previousDistance = distance;
                }

                points.swap( clipped );
            }

            _out->swap( points );
        }
        //////////////////////////////////////////////////////////////////////////
    }
}