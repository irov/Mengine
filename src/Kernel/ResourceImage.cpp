#include "ResourceImage.h"

#include "Interface/RenderTextureInterface.h"

#include "Kernel/Logger.h"
#include "Kernel/Assertion.h"

#include "Config/StdAlgorithm.h"
#include "Config/StdMath.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    ResourceImage::ResourceImage()
        : m_maxSize( -1.f, -1.f )
        , m_size( 0.f, 0.f )
        , m_offset( 0.f, 0.f )
        , m_hasAlpha( false )
        , m_isPremultiply( false )
        , m_trimAtlas( false )
        , m_isPow2( false )
    {
        StdAlgorithm::fill_n( m_uvRotate, MENGINE_RESOURCEIMAGE_MAX_TEXTURE, false );
        StdAlgorithm::fill_n( m_uvTexture, MENGINE_RESOURCEIMAGE_MAX_TEXTURE, mt::uv4f() );
        StdAlgorithm::fill_n( m_uvIdentity, MENGINE_RESOURCEIMAGE_MAX_TEXTURE, true );
    }
    //////////////////////////////////////////////////////////////////////////
    ResourceImage::~ResourceImage()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    size_t ResourceImage::getTextureContentCount() const
    {
        return 0;
    }
    //////////////////////////////////////////////////////////////////////////
    const ContentInterfacePtr & ResourceImage::getTextureContent( size_t _index ) const
    {
        MENGINE_UNUSED( _index );

        MENGINE_ASSERTION_FATAL( _index < this->getTextureContentCount(), "texture content index %zu out of range"
            , _index
        );

        return ContentInterfacePtr::none();
    }
    //////////////////////////////////////////////////////////////////////////
    void ResourceImage::setTexture( size_t _index, const RenderTextureInterfacePtr & _texture )
    {
        MENGINE_ASSERTION_FATAL( _index < MENGINE_RESOURCEIMAGE_MAX_TEXTURE, "resource image '%s' index %zu out of range"
            , this->getName().c_str()
            , _index
        );

        m_texture[_index] = _texture;
    }
    //////////////////////////////////////////////////////////////////////////
    bool ResourceImage::_compile()
    {
        MENGINE_ASSERTION_FATAL( m_maxSize.x >= 0.f && m_maxSize.y >= 0.f, "image type '%s' name '%s' not set max size"
            , Helper::getFactorableType( this ).c_str()
            , this->getName().c_str()
        );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void ResourceImage::_release()
    {
        //Empty
    }
    //////////////////////////////////////////////////////////////////////////
    mt::vec4f ResourceImage::getCoverUV( float _aspect ) const
    {
        MENGINE_ASSERTION_FATAL( m_maxSize.x > 0.f && m_maxSize.y > 0.f, "resource image '%s' has invalid max size (%f, %f)"
            , this->getName().c_str()
            , m_maxSize.x
            , m_maxSize.y
        );

        MENGINE_ASSERTION_FATAL( _aspect > 0.f && StdMath::isfinite( _aspect ) == true, "resource image '%s' has invalid cover aspect %f"
            , this->getName().c_str()
            , _aspect
        );

        float sourceAspect = m_maxSize.x / m_maxSize.y;

        MENGINE_ASSERTION_FATAL( sourceAspect > 0.f && StdMath::isfinite( sourceAspect ) == true, "resource image '%s' has invalid source aspect %f"
            , this->getName().c_str()
            , sourceAspect
        );

        if( sourceAspect > _aspect )
        {
            float margin = (1.f - _aspect / sourceAspect) * 0.5f;

            return mt::vec4f( margin, 0.f, 1.f - margin, 1.f );
        }

        float margin = (1.f - sourceAspect / _aspect) * 0.5f;

        return mt::vec4f( 0.f, margin, 1.f, 1.f - margin );
    }
    //////////////////////////////////////////////////////////////////////////
    void ResourceImage::correctUV( size_t _index, const mt::vec2f & _in, mt::vec2f * const _out ) const
    {
        MENGINE_ASSERTION_FATAL( _index < MENGINE_RESOURCEIMAGE_MAX_TEXTURE, "resource image '%s' index %zu out of range"
            , this->getName().c_str()
            , _index
        );

        bool identity = this->isUVIdentity( _index );

        if( identity == true )
        {
            *_out = _in;

            return;
        }

        const mt::uv4f & uvTexture = m_uvTexture[_index];

        bool rotate = this->isUVRotate( _index );

        if( rotate == false )
        {
            mt::uv4_quad_point( _out, uvTexture, _in);
        }
        else
        {
            mt::uv4_quad_point_rotate( _out, uvTexture, _in );
        }
    }
    //////////////////////////////////////////////////////////////////////////
}
