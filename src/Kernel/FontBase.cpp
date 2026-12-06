#include "FontBase.h"

#include "Kernel/Logger.h"
#include "Kernel/UnicodeHelper.h"

//////////////////////////////////////////////////////////////////////////
namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    namespace Detail
    {
        //////////////////////////////////////////////////////////////////////////
        static bool isTextLineDelimiter( Char32 _code )
        {
            switch( _code )
            {
            case U'\r':
            case U'\n':
            case U'\u2029':
                {
                    return true;
                }
            default:
                break;
            }

            return false;
        }
        //////////////////////////////////////////////////////////////////////////
    }
    //////////////////////////////////////////////////////////////////////////
    FontBase::FontBase()
        : m_params( EFP_NONE )
        , m_height( 0 )
        , m_lineOffset( 0.f )
        , m_charOffset( 0.f )
    {
    }
    //////////////////////////////////////////////////////////////////////////
    FontBase::~FontBase()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    void FontBase::setGlyph( const FontGlyphInterfacePtr & _glyph )
    {
        m_glyph = _glyph;
    }
    //////////////////////////////////////////////////////////////////////////
    const FontGlyphInterfacePtr & FontBase::getGlyph() const
    {
        return m_glyph;
    }
    //////////////////////////////////////////////////////////////////////////
    bool FontBase::compileFont()
    {
        bool successful = this->compile();

        return successful;
    }
    //////////////////////////////////////////////////////////////////////////
    void FontBase::releaseFont()
    {
        this->release();
    }
    //////////////////////////////////////////////////////////////////////////
    bool FontBase::isCompileFont() const
    {
        return this->isCompile();
    }
    //////////////////////////////////////////////////////////////////////////
    bool FontBase::isAvailableFont() const
    {
        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool FontBase::prefetch( const PrefetcherObserverInterfacePtr & _observer )
    {
        bool successful = this->_prefetch( _observer );

        return successful;
    }
    //////////////////////////////////////////////////////////////////////////
    void FontBase::unfetch()
    {
        this->_unfetch();
    }
    //////////////////////////////////////////////////////////////////////////
    bool FontBase::_prefetch( const PrefetcherObserverInterfacePtr & _observer )
    {
        MENGINE_UNUSED( _observer );

        //Empty

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void FontBase::_unfetch()
    {
        //Empty
    }
    //////////////////////////////////////////////////////////////////////////
    void FontBase::setHeight( uint32_t _height )
    {
        m_height = _height;
    }
    //////////////////////////////////////////////////////////////////////////
    uint32_t FontBase::getHeight() const
    {
        return m_height;
    }
    //////////////////////////////////////////////////////////////////////////
    void FontBase::setFontColor( const Color & _color )
    {
        m_colorFont = _color;

        m_params |= EFP_COLOR_FONT;
    }
    //////////////////////////////////////////////////////////////////////////
    const Color & FontBase::getFontColor() const
    {
        return m_colorFont;
    }
    //////////////////////////////////////////////////////////////////////////
    void FontBase::setLineOffset( float _lineOffset )
    {
        m_lineOffset = _lineOffset;

        m_params |= EFP_LINE_OFFSET;
    }
    //////////////////////////////////////////////////////////////////////////
    void FontBase::setCharOffset( float _charOffset )
    {
        m_charOffset = _charOffset;

        m_params |= EFP_CHAR_OFFSET;
    }
    //////////////////////////////////////////////////////////////////////////
    uint32_t FontBase::getFontParams() const
    {
        return m_params;
    }
    //////////////////////////////////////////////////////////////////////////
    float FontBase::getLineOffset() const
    {
        return m_lineOffset;
    }
    //////////////////////////////////////////////////////////////////////////
    float FontBase::getCharOffset() const
    {
        return m_charOffset;
    }
    //////////////////////////////////////////////////////////////////////////
    bool FontBase::validateText( const ConstString & _key, const U32String & _preparedText ) const
    {
        if( this->isAvailableFont() == false )
        {
            return false;
        }

        U32String ttf_codes;

        for( Char32 code : _preparedText )
        {
            if( Detail::isTextLineDelimiter( code ) == true )
            {
                continue;
            }

            Char32 normalizedCode = code == U'\u00A0' ? U' ' : code;

            ttf_codes.push_back( normalizedCode );
        }

        if( this->_validateGlyphes( ttf_codes ) == false )
        {
            LOGGER_ERROR( "font '%s' text '%s' invalid glyphes"
                , this->getName().c_str()
                , _key.c_str()
            );

            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool FontBase::prepareText( const Char * _text, size_t _size, U32String * const _out ) const
    {
        const Char * text_str = _text;
        size_t text_len = _size;

        for( const Char
            * text_it = text_str,
            *text_end = text_str + text_len + 1;
            text_it != text_end;
            )
        {
            uint32_t code;
            if( Helper::utf8NextCode( &text_it, text_end, &code ) == false )
            {
                LOGGER_ERROR( "font '%s' text '%.*s' invalid utf8"
                    , this->getName().c_str()
                    , (int32_t)_size
                    , _text
                );

                return false;
            }

            switch( code )
            {
            case 0:
            case 7:
            case 8:
            case 11:
            case 12:
            case 26:
            case 27:
            case 127:
                {
                    continue;
                }break;
            case 9:
                {
                    code = 32;
                }break;
            default:
                break;
            }

            _out->push_back( (Char32)code );
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool FontBase::isTextShaping() const
    {
        return false;
    }
    //////////////////////////////////////////////////////////////////////////
    bool FontBase::shapeText( const U32String & _text, ETextDirection _direction, VectorFontShapedGlyphs * const _glyphs, const DocumentInterfacePtr & _doc )
    {
        MENGINE_UNUSED( _text );
        MENGINE_UNUSED( _direction );
        MENGINE_UNUSED( _glyphs );
        MENGINE_UNUSED( _doc );

        return false;
    }
    //////////////////////////////////////////////////////////////////////////
    bool FontBase::getShapedGlyph( uint32_t _layout, uint32_t _index, Glyph * const _glyph ) const
    {
        MENGINE_UNUSED( _layout );
        MENGINE_UNUSED( _index );
        MENGINE_UNUSED( _glyph );

        return false;
    }
    //////////////////////////////////////////////////////////////////////////
    bool FontBase::prepareGlyph( const U32String & _text, const DocumentInterfacePtr & _doc )
    {
        for( Char32 code : _text )
        {
            if( Detail::isTextLineDelimiter( code ) == true )
            {
                continue;
            }

            Char32 normalizedCode = code == U'\u00A0' ? U' ' : code;

            if( this->_prepareGlyph( normalizedCode, _doc ) == false )
            {
                return false;
            }
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
}