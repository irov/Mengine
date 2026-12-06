#include "TTFFont.h"

#include "TTFInterface.h"

#include "Interface/ApplicationInterface.h"
#include "Interface/FileGroupInterface.h"
#include "Interface/PackageServiceInterface.h"
#include "Interface/PlatformServiceInterface.h"
#include "Interface/PrefetcherServiceInterface.h"
#include "Interface/FileServiceInterface.h"
#include "Interface/TextAlgorithmInterface.h"

#include "TTFDataInterface.h"
#include "TTFFontTextureGlyphProvider.h"

#include "Kernel/Dataflow.h"
#include "Kernel/StreamHelper.h"
#include "Kernel/FilePathHelper.h"
#include "Kernel/MemoryStreamHelper.h"
#include "Kernel/Logger.h"
#include "Kernel/Error.h"
#include "Kernel/Assertion.h"
#include "Kernel/AssertionMemoryPanic.h"
#include "Kernel/AssertionObservable.h"
#include "Kernel/ConstStringHelper.h"
#include "Kernel/ProfilerHelper.h"
#include "Kernel/NotificationHelper.h"
#include "Kernel/VocabularyHelper.h"

#include "Config/StdAlgorithm.h"
#include "Config/StdUtility.h"

#define MENGINE_FT_FLOOR(X) (((X) & -64) / 64)
#define MENGINE_FT_CEIL(X) MENGINE_FT_FLOOR((X) + 63)
#define MENGINE_FT_CEILF(X) ((float)MENGINE_FT_CEIL((X)))
#define MENGINE_FT_INV64 (1.f / 64.f)
//////////////////////////////////////////////////////////////////////////
#define MENGINE_TTF_VARIATION_SELECTORS_FIRST 0xFE00UL
#define MENGINE_TTF_VARIATION_SELECTORS_LAST 0xFE0FUL
#define MENGINE_TTF_VARIATION_SELECTORS_SUPPLEMENT_FIRST 0xE0100UL
#define MENGINE_TTF_VARIATION_SELECTORS_SUPPLEMENT_LAST 0xE01EFUL
//////////////////////////////////////////////////////////////////////////
namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    namespace Detail
    {
        //////////////////////////////////////////////////////////////////////////
        static MemoryInterfacePtr normalizeBitmap( const FT_Bitmap & _bitmap, uint32_t _channel, bool _rgba, const DocumentInterfacePtr & _doc )
        {
            size_t pitch = (size_t)_bitmap.width * _channel;
            size_t size = pitch * _bitmap.rows;

            MemoryInterfacePtr memory = Helper::createMemoryCacheBuffer( size, _doc );

            MENGINE_ASSERTION_MEMORY_PANIC( memory, "invalid allocate font bitmap memory %zu", size );

            uint8_t * buffer = memory->getBuffer();

            uint32_t depth = 8;

            switch( _bitmap.pixel_mode )
            {
            case FT_PIXEL_MODE_MONO:
                {
                    depth = 1;
                }break;
            case FT_PIXEL_MODE_GRAY2:
                {
                    depth = 2;
                }break;
            case FT_PIXEL_MODE_GRAY4:
                {
                    depth = 4;
                }break;
            default:
                break;
            }

            uint32_t maxValue = (1U << depth) - 1U;

            if( _bitmap.pixel_mode == FT_PIXEL_MODE_GRAY && _bitmap.num_grays > 1 )
            {
                maxValue = _bitmap.num_grays - 1U;
            }

            const uint8_t * origin = _bitmap.buffer;

            if( _bitmap.pitch < 0 )
            {
                origin -= (ptrdiff_t)_bitmap.pitch * (ptrdiff_t)(_bitmap.rows - 1);
            }

            for( uint32_t y = 0; y != _bitmap.rows; ++y )
            {
                const uint8_t * source = origin + (ptrdiff_t)y * _bitmap.pitch;
                uint8_t * target = buffer + y * pitch;

                for( uint32_t x = 0; x != _bitmap.width; ++x )
                {
                    if( _channel == 1 )
                    {
                        uint32_t bit = x * depth;
                        uint32_t shift = 8U - depth - (bit % 8U);
                        uint32_t value = (source[bit / 8U] >> shift) & ((1U << depth) - 1U);

                        target[x] = (uint8_t)(value * 255U / maxValue);

                        continue;
                    }

                    uint32_t alpha = source[x * 4U + 3U];
                    uint32_t red = 0;
                    uint32_t green = 0;
                    uint32_t blue = 0;

                    if( alpha != 0 )
                    {
                        red = MENGINE_MIN( 255U, (source[x * 4U + 2U] * 255U + alpha / 2U) / alpha );
                        green = MENGINE_MIN( 255U, (source[x * 4U + 1U] * 255U + alpha / 2U) / alpha );
                        blue = MENGINE_MIN( 255U, (source[x * 4U] * 255U + alpha / 2U) / alpha );
                    }

                    target[x * 4U] = (uint8_t)(_rgba == true ? red : blue);
                    target[x * 4U + 1U] = (uint8_t)green;
                    target[x * 4U + 2U] = (uint8_t)(_rgba == true ? blue : red);
                    target[x * 4U + 3U] = (uint8_t)alpha;
                }
            }

            return memory;
        }
        //////////////////////////////////////////////////////////////////////////
        static void getFallbackScriptSegments( const uint32_t * _text, size_t _size, VectorTextScriptSegments * const _segments )
        {
            hb_unicode_funcs_t * unicode = hb_unicode_funcs_get_default();
            size_t begin = 0;

            while( begin != _size )
            {
                hb_script_t script = HB_SCRIPT_UNKNOWN;
                size_t end = begin;

                for( ; end != _size; ++end )
                {
                    hb_script_t next = hb_unicode_script( unicode, _text[end] );

                    if( next == HB_SCRIPT_COMMON )
                    {
                        continue;
                    }

                    if( next == HB_SCRIPT_INHERITED )
                    {
                        continue;
                    }

                    if( next == HB_SCRIPT_UNKNOWN )
                    {
                        continue;
                    }

                    if( script == HB_SCRIPT_UNKNOWN )
                    {
                        script = next;

                        continue;
                    }

                    if( next != script )
                    {
                        break;
                    }
                }

                MENGINE_ASSERTION_FATAL( hb_script_get_horizontal_direction( script ) != HB_DIRECTION_RTL, "right-to-left text requires the text algorithm plugin" );

                TextScriptSegmentDesc segment;
                segment.offset = begin;
                segment.length = end - begin;
                segment.scriptTag = hb_script_to_iso15924_tag( script );
                _segments->emplace_back( segment );
                begin = end;
            }
        }
        //////////////////////////////////////////////////////////////////////////
        static bool shapeText( hb_font_t * _font, const U32String & _text, ETextDirection _direction, const Char * _language, float _scale, VectorFontShapedGlyphs * const _glyphs )
        {
            typedef Vector<uint32_t> VectorCodepoints;
            U32String::const_iterator codepointsBegin = _text.begin();
            U32String::const_iterator codepointsEnd = _text.end();
            VectorCodepoints codepoints( codepointsBegin, codepointsEnd );
            size_t size = codepoints.size();
            const uint32_t * data = codepoints.data();
            TextAlgorithmInterfacePtr algorithm = VOCABULARY_GET( STRINGIZE_STRING_LOCAL( "TextAlgorithm" ), STRINGIZE_STRING_LOCAL( "Unicode" ) );

            VectorTextScriptSegments segments;

            if( algorithm != nullptr )
            {
                if( algorithm->getScriptSegments( data, size, &segments ) == false )
                {
                    return false;
                }
            }
            else
            {
                Detail::getFallbackScriptSegments( data, size, &segments );
            }

            if( _direction == ETD_RIGHT_TO_LEFT )
            {
                VectorTextScriptSegments::iterator begin = segments.begin();
                VectorTextScriptSegments::iterator end = segments.end();
                StdAlgorithm::reverse( begin, end );
            }

            hb_buffer_t * buffer = hb_buffer_create();
            hb_language_t language = hb_language_from_string( _language, -1 );
            hb_direction_t direction = _direction == ETD_RIGHT_TO_LEFT ? HB_DIRECTION_RTL : HB_DIRECTION_LTR;
            bool successful = true;

            for( const TextScriptSegmentDesc & segment : segments )
            {
                hb_script_t script = hb_script_from_iso15924_tag( segment.scriptTag );
                unsigned int offset = (unsigned int)segment.offset;
                int length = (int)segment.length;
                int textLength = (int)size;

                hb_buffer_reset( buffer );
                hb_buffer_set_direction( buffer, direction );
                hb_buffer_set_script( buffer, script );
                hb_buffer_set_language( buffer, language );
                hb_buffer_set_cluster_level( buffer, HB_BUFFER_CLUSTER_LEVEL_MONOTONE_GRAPHEMES );
                hb_buffer_add_codepoints( buffer, data, textLength, offset, length );

                if( hb_buffer_allocation_successful( buffer ) == false )
                {
                    successful = false;

                    break;
                }

                if( hb_shape_full( _font, buffer, nullptr, 0, nullptr ) == false )
                {
                    successful = false;

                    break;
                }

                if( hb_buffer_allocation_successful( buffer ) == false )
                {
                    successful = false;

                    break;
                }

                unsigned int count;
                const hb_glyph_info_t * infos = hb_buffer_get_glyph_infos( buffer, &count );
                const hb_glyph_position_t * positions = hb_buffer_get_glyph_positions( buffer, nullptr );

                for( unsigned int index = 0; index != count; ++index )
                {
                    const hb_glyph_info_t & info = infos[index];
                    const hb_glyph_position_t & position = positions[index];

                    FontShapedGlyphDesc glyph;
                    glyph.index = info.codepoint;
                    glyph.cluster = info.cluster;
                    glyph.unsafeToBreak = (hb_glyph_info_get_glyph_flags( &info ) & HB_GLYPH_FLAG_UNSAFE_TO_BREAK) != 0;
                    glyph.advance = (float)position.x_advance * MENGINE_FT_INV64 * _scale;
                    glyph.offset.x = (float)position.x_offset * MENGINE_FT_INV64 * _scale;
                    glyph.offset.y = -(float)position.y_offset * MENGINE_FT_INV64 * _scale;

                    _glyphs->emplace_back( glyph );
                }
            }

            hb_buffer_destroy( buffer );

            return successful;
        }
        //////////////////////////////////////////////////////////////////////////
    }
    //////////////////////////////////////////////////////////////////////////
    TTFFont::TTFFont()
        : m_ftlibrary( nullptr )
        , m_hbFont( nullptr )
        , m_prefetchCount( 0 )
        , m_missingGlyphReported( false )
        , m_ttfAscender( 0.f )
        , m_ttfDescender( 0.f )
        , m_ttfHeight( 0.f )
        , m_ttfBearingYA( 0.f )
        , m_ttfSpacing( 0.f )
    {
    }
    //////////////////////////////////////////////////////////////////////////
    TTFFont::~TTFFont()
    {
        MENGINE_ASSERTION_OBSERVABLE( this, "ttf font '%s'"
            , this->getName().c_str()
        );
    }
    //////////////////////////////////////////////////////////////////////////
    void TTFFont::setFTLibrary( FT_Library _ftlibrary )
    {
        m_ftlibrary = _ftlibrary;
    }
    //////////////////////////////////////////////////////////////////////////
    FT_Library TTFFont::getFTLibrary() const
    {
        return m_ftlibrary;
    }
    //////////////////////////////////////////////////////////////////////////
    //////////////////////////////////////////////////////////////////////////
    void TTFFont::setGlyph( const FontGlyphInterfacePtr & _glyph )
    {
        if( m_glyph == _glyph )
        {
            return;
        }

        MENGINE_ASSERTION_FATAL( this->isCompile() == false, "font '%s' set glyph while compiled"
            , this->getName().c_str()
        );

        this->releaseGlyphs_();

        FontBase::setGlyph( _glyph );

        this->unfetchPrefetched_( m_glyph, m_effect );
    }
    //////////////////////////////////////////////////////////////////////////
    void TTFFont::setHeight( uint32_t _height )
    {
        if( m_height == _height )
        {
            return;
        }

        MENGINE_ASSERTION_FATAL( this->isCompile() == false, "font '%s' set height while compiled"
            , this->getName().c_str()
        );

        this->releaseGlyphs_();

        FontBase::setHeight( _height );
    }
    //////////////////////////////////////////////////////////////////////////
    void TTFFont::setEffect( const FontEffectInterfacePtr & _effect )
    {
        if( m_effect == _effect )
        {
            return;
        }

        MENGINE_ASSERTION_FATAL( this->isCompile() == false, "font '%s' set effect while compiled"
            , this->getName().c_str()
        );

        m_effect = _effect;

        this->releaseGlyphs_();

        this->unfetchPrefetched_( m_glyph, m_effect );
    }
    //////////////////////////////////////////////////////////////////////////
    const FontEffectInterfacePtr & TTFFont::getEffect() const
    {
        return m_effect;
    }
    //////////////////////////////////////////////////////////////////////////
    void TTFFont::setSettings( const TTFFontSettingsInterfacePtr & _settings )
    {
        MENGINE_ASSERTION_FATAL( this->isCompile() == false, "font '%s' set settings while compiled"
            , this->getName().c_str()
        );

        m_localeSettings = _settings;
    }
    //////////////////////////////////////////////////////////////////////////
    bool TTFFont::initialize()
    {
        NOTIFICATION_ADDOBSERVERMETHOD_THIS( NOTIFICATOR_RENDER_DEVICE_LOST_PREPARE, &TTFFont::notifyRenderDeviceLostPrepare, MENGINE_DOCUMENT_FACTORABLE );

        if( m_localeSettings != nullptr )
        {
            ConstString locale;

            if( SERVICE_IS_INITIALIZE( ApplicationInterface ) == true )
            {
                locale = APPLICATION_SERVICE()
                    ->getLocale();
            }

            this->applySettings_( locale );

            NOTIFICATION_ADDOBSERVERMETHOD_THIS( NOTIFICATOR_CHANGE_LOCALE, &TTFFont::notifyChangeLocale_, MENGINE_DOCUMENT_FACTORABLE );
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void TTFFont::finalize()
    {
        MENGINE_ASSERTION_FATAL( this->getCompileReferenceCount() == 0, "font '%s' not stop compile"
            , this->getName().c_str()
        );

        NOTIFICATION_REMOVEOBSERVER_THIS( NOTIFICATOR_RENDER_DEVICE_LOST_PREPARE );

        if( m_localeSettings != nullptr )
        {
            NOTIFICATION_REMOVEOBSERVER_THIS( NOTIFICATOR_CHANGE_LOCALE );

            m_localeSettings = nullptr;
        }

        m_glyph = nullptr;
        m_effect = nullptr;

        this->releaseGlyphs_();

        m_prefetchCount = 0;

        this->unfetchPrefetched_( nullptr, nullptr );
    }
    //////////////////////////////////////////////////////////////////////////
    void TTFFont::applySettings_( const ConstString & _locale )
    {
        MENGINE_ASSERTION_FATAL( this->isCompile() == false, "font '%s' apply settings while compiled"
            , this->getName().c_str()
        );

        ConstString canonicalLocale;

        if( _locale.empty() == false && SERVICE_IS_INITIALIZE( PackageServiceInterface ) == true )
        {
            const Tags & platformTags = PLATFORM_SERVICE()
                ->getPlatformTags();

            canonicalLocale = PACKAGE_SERVICE()
                ->getCanonicalLocale( _locale, platformTags );
        }

        FontGlyphInterfacePtr glyph = m_localeSettings->getGlyph( _locale, canonicalLocale );
        FontEffectInterfacePtr effect = m_localeSettings->genEffect( _locale, canonicalLocale );
        uint32_t height = m_localeSettings->getHeight( _locale, canonicalLocale );

        if( m_glyph != glyph || m_effect != effect || m_height != height )
        {
            this->releaseGlyphs_();
        }

        FontBase::setGlyph( glyph );
        FontBase::setHeight( height );

        m_effect = StdUtility::move( effect );

        m_shapingLanguage = m_localeSettings->getShapingLanguage( _locale, canonicalLocale );

        m_params = EFP_NONE;
        m_colorFont = Color();
        m_lineOffset = 0.f;
        m_charOffset = 0.f;

        const Color * color = m_localeSettings->getFontColor( _locale, canonicalLocale );

        if( color != nullptr )
        {
            FontBase::setFontColor( *color );
        }

        const double * lineOffset = m_localeSettings->getLineOffset( _locale, canonicalLocale );

        if( lineOffset != nullptr )
        {
            FontBase::setLineOffset( (float)*lineOffset );
        }

        const double * charOffset = m_localeSettings->getCharOffset( _locale, canonicalLocale );

        if( charOffset != nullptr )
        {
            FontBase::setCharOffset( (float)*charOffset );
        }

        m_ttfAscender = 0.f;
        m_ttfDescender = 0.f;
        m_ttfHeight = 0.f;
        m_ttfBearingYA = 0.f;
        m_ttfSpacing = 0.f;

        if( this->getCompileReferenceCount() != 0 && this->isAvailableFont() == true )
        {
            if( Compilable::compile() == false )
            {
                MENGINE_ERROR_FATAL( "ttf font '%s' invalid recompile for locale '%s'"
                    , this->getName().c_str()
                    , _locale.c_str()
                );
            }
        }

        this->unfetchPrefetched_( m_glyph, m_effect );
    }
    //////////////////////////////////////////////////////////////////////////
    void TTFFont::notifyChangeLocale_( const ConstString & _prevLocale, const ConstString & _locale )
    {
        MENGINE_UNUSED( _prevLocale );

        // The outstanding references belong to the font across locale changes.
        Compilable::release();

        this->applySettings_( _locale );
    }
    //////////////////////////////////////////////////////////////////////////
    bool TTFFont::isAvailableFont() const
    {
        if( m_glyph != nullptr )
        {
            return true;
        }

        if( m_missingGlyphReported == false )
        {
            m_missingGlyphReported = true;

            LOGGER_ERROR( "ttf font '%s' has no glyph for the current locale"
                , this->getName().c_str()
            );
        }

        return false;
    }
    //////////////////////////////////////////////////////////////////////////
    bool TTFFont::compile()
    {
        if( this->getCompileReferenceCount() != 0 && this->isCompile() == false )
        {
            if( Compilable::compile() == false )
            {
                return false;
            }
        }

        if( CompilableReference::compile() == false )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool TTFFont::_compile()
    {
        if( this->isAvailableFont() == false )
        {
            return false;
        }

        if( m_effect != nullptr )
        {
            if( m_effect->compile() == false )
            {
                return false;
            }
        }

        TTFFontGlyph * glyph = m_glyph.getT<TTFFontGlyph *>();

        if( glyph->compile() == false )
        {
            if( m_effect != nullptr )
            {
                m_effect->release();
            }

            return false;
        }

        FT_Face face;
        if( this->loadFaceGlyph_( MENGINE_TTF_METRICS_SYMBOL, &face ) == false )
        {
            glyph->release();

            if( m_effect != nullptr )
            {
                m_effect->release();
            }

            return false;
        }

        FT_Size face_size = face->size;

        const FT_Size_Metrics & face_size_metrics = face_size->metrics;

        FT_Fixed scale = face_size_metrics.y_scale;

        m_ttfAscender = MENGINE_FT_CEILF( FT_MulFix( face->ascender, scale ) );
        m_ttfDescender = MENGINE_FT_CEILF( FT_MulFix( face->descender, scale ) );
        m_ttfHeight = MENGINE_FT_CEILF( FT_MulFix( face->ascender - face->descender, scale ) );

        m_ttfSpacing = m_ttfHeight - (m_ttfAscender - m_ttfDescender);

        FT_GlyphSlot face_glyphA = face->glyph;

        const FT_Glyph_Metrics & face_glyphA_metrics = face_glyphA->metrics;

        float glyphA_bearingY = (float)face_glyphA_metrics.horiBearingY * MENGINE_FT_INV64;

        m_ttfBearingYA = glyphA_bearingY;

        float sampleInv = this->getSampleInv();

        m_ttfAscender *= sampleInv;
        m_ttfDescender *= sampleInv;
        m_ttfHeight *= sampleInv;
        m_ttfSpacing *= sampleInv;
        m_ttfBearingYA *= sampleInv;

        if( this->isTextShaping() == true )
        {
            hb_font_t * hbFont = hb_ft_font_create_referenced( face );
            hb_ft_font_set_load_flags( hbFont, FT_LOAD_NO_AUTOHINT | FT_LOAD_COLOR );

            m_hbFont = hbFont;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void TTFFont::_release()
    {
        if( m_hbFont != nullptr )
        {
            hb_font_destroy( m_hbFont );
            m_hbFont = nullptr;
        }

        if( m_effect != nullptr )
        {
            m_effect->release();
        }

        MENGINE_ASSERTION_FATAL( m_glyph != nullptr, "ttf font '%s' release after finalize (glyph is null)"
            , this->getName().c_str()
        );

        TTFFontGlyph * glyph = m_glyph.getT<TTFFontGlyph *>();

        glyph->release();
    }
    //////////////////////////////////////////////////////////////////////////
    bool TTFFont::_prefetch( const PrefetcherObserverInterfacePtr & _observer )
    {
        if( this->isAvailableFont() == false )
        {
            ++m_prefetchCount;

            _observer->onPrefetchIgnored();

            return true;
        }

        if( m_prefetchedGlyph != nullptr && m_prefetchedEffect == m_effect )
        {
            ++m_prefetchCount;

            _observer->onPrefetchAlreadyExist();

            return true;
        }

        FontGlyphInterfacePtr glyph;

        if( m_prefetchedGlyph == nullptr )
        {
            glyph = m_glyph;

            if( glyph->prefetch( _observer ) == false )
            {
                return false;
            }
        }

        if( m_effect != nullptr && m_prefetchedEffect == nullptr )
        {
            FontEffectInterfacePtr effect = m_effect;

            if( effect->prefetch( _observer ) == false )
            {
                if( glyph != nullptr )
                {
                    glyph->unfetch();
                }

                return false;
            }

            m_prefetchedEffect = effect;
        }

        if( glyph != nullptr )
        {
            m_prefetchedGlyph = StdUtility::move( glyph );
        }

        ++m_prefetchCount;

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void TTFFont::_unfetch()
    {
        if( m_prefetchCount == 0 )
        {
            return;
        }

        --m_prefetchCount;

        if( m_prefetchCount != 0 )
        {
            return;
        }

        this->unfetchPrefetched_( nullptr, nullptr );
    }
    //////////////////////////////////////////////////////////////////////////
    void TTFFont::unfetchPrefetched_( const FontGlyphInterfacePtr & _keepGlyph, const FontEffectInterfacePtr & _keepEffect )
    {
        FontGlyphInterfacePtr glyph;
        FontEffectInterfacePtr effect;

        if( m_prefetchedGlyph != _keepGlyph )
        {
            glyph = StdUtility::move( m_prefetchedGlyph );
        }

        if( m_prefetchedEffect != _keepEffect )
        {
            effect = StdUtility::move( m_prefetchedEffect );
        }

        if( glyph != nullptr )
        {
            glyph->unfetch();
        }

        if( effect != nullptr )
        {
            effect->unfetch();
        }
    }
    //////////////////////////////////////////////////////////////////////////
    bool TTFFont::_prepareGlyph( GlyphCode _code, const DocumentInterfacePtr & _doc )
    {
        MENGINE_PROFILER_CATEGORY();

        FT_Face face = this->getCompiledFace_();

        if( face == nullptr )
        {
            return false;
        }

        FT_UInt index = FT_Get_Char_Index( face, _code );

        return this->prepareGlyphIndex_( face, index, _doc );
    }
    //////////////////////////////////////////////////////////////////////////
    bool TTFFont::prepareGlyphIndex_( FT_Face _face, uint32_t _index, const DocumentInterfacePtr & _doc )
    {
        uint32_t code_hash = _index % MENGINE_TTF_FONT_GLYPH_HASH_SIZE;
        VectorTTFGlyphs & glyphs = m_glyphsHash[code_hash];

        VectorTTFGlyphs::const_iterator it_found = StdAlgorithm::find_if( glyphs.begin(), glyphs.end(), [_index]( const TTFGlyph & _glyph )
        {
            return _glyph.index == _index;
        } );

        if( it_found != glyphs.end() )
        {
            return true;
        }

        FT_Error error = FT_Load_Glyph( _face, _index, FT_LOAD_RENDER | FT_LOAD_NO_AUTOHINT | FT_LOAD_COLOR );

        if( error != FT_Err_Ok )
        {
            LOGGER_ERROR( "ttf font '%s' invalid load glyph index %u error [%s]"
                , this->getName().c_str()
                , _index
                , FT_Error_String( error )
            );

            return false;
        }

        FT_GlyphSlot glyph = _face->glyph;

        const FT_Glyph_Metrics & metrics = glyph->metrics;

        float glyph_advance = (float)metrics.horiAdvance * MENGINE_FT_INV64;

        const FT_Bitmap & glyph_bitmap = glyph->bitmap;

        uint32_t bitmap_channel = 0;

        switch( glyph_bitmap.pixel_mode )
        {
        case FT_PIXEL_MODE_MONO:
            {
                bitmap_channel = 1;
            }break;
        case FT_PIXEL_MODE_GRAY:
            {
                bitmap_channel = 1;
            }break;
        case FT_PIXEL_MODE_GRAY2:
            {
                bitmap_channel = 1;
            }break;
        case FT_PIXEL_MODE_GRAY4:
            {
                bitmap_channel = 1;
            }break;
        case FT_PIXEL_MODE_BGRA:
            {
                bitmap_channel = 4;
            }break;
        case FT_PIXEL_MODE_NONE:
        case FT_PIXEL_MODE_LCD:
        case FT_PIXEL_MODE_LCD_V:
            {
                return false;
            }break;
        default:
            return false;
        };

        float sampleInv = this->getSampleInv();

        TTFGlyph ttf_glyph;
        ttf_glyph.index = _index;
        ttf_glyph.advance = glyph_advance * sampleInv;

        if( glyph_bitmap.width == 0 || glyph_bitmap.rows == 0 )
        {
            uint32_t layoutCount = this->getLayoutCount();

            MENGINE_ASSERTION_FATAL( layoutCount <= MENGINE_TTF_FONT_MAX_LAYOUTS, "font '%s' invalid layout count %u max %u"
                , this->getName().c_str()
                , layoutCount
                , MENGINE_TTF_FONT_MAX_LAYOUTS
            );

            for( uint32_t index = 0; index != layoutCount; ++index )
            {
                TTFGlyphQuad & quad = ttf_glyph.quads[index];

                quad.offset.x = 0.f;
                quad.offset.y = 0.f;
                quad.size.x = 0.f;
                quad.size.y = 0.f;

                mt::uv4_identity( &quad.uv );
                quad.texture = nullptr;
            }

            glyphs.emplace_back( ttf_glyph );

            return true;
        }

        const uint8_t * bitmapBuffer = glyph_bitmap.buffer;
        ptrdiff_t bitmapPitch = glyph_bitmap.pitch;
        MemoryInterfacePtr bitmapMemory;

        if( glyph_bitmap.pixel_mode != FT_PIXEL_MODE_GRAY || glyph_bitmap.num_grays != 256 || glyph_bitmap.pitch < 0 )
        {
#if defined(MENGINE_RENDER_TEXTURE_RGBA)
            bool rgba = true;
#else
            bool rgba = (m_effect != nullptr);
#endif

            bitmapMemory = Detail::normalizeBitmap( glyph_bitmap, bitmap_channel, rgba, _doc );
            bitmapBuffer = bitmapMemory->getBuffer();
            bitmapPitch = (ptrdiff_t)glyph_bitmap.width * bitmap_channel;
        }

        uint32_t texture_border = 1;

        if( m_effect != nullptr )
        {
            m_effect->apply( glyph_bitmap.width, glyph_bitmap.rows, (uint32_t)bitmapPitch, bitmapBuffer, bitmap_channel, glyph->bitmap_left, glyph->bitmap_top, m_height, [texture_border, &ttf_glyph, sampleInv, _doc]( uint32_t _index, int32_t _x, int32_t _y, uint32_t _width, uint32_t _height, const void * _buffer, uint32_t _pitch, uint32_t _bytespp )
            {
                MENGINE_ASSERTION_FATAL( _index < MENGINE_TTF_FONT_MAX_LAYOUTS, "invalid font effect layout index %u max %u"
                    , _index
                    , MENGINE_TTF_FONT_MAX_LAYOUTS
                );

                TTFFontTextureGlyphProvider provider( _width, _height, _buffer, _pitch, _bytespp );

                mt::uv4f uv;
                uint32_t slot;
                RenderTextureInterfacePtr texture = TTFATLAS_SERVICE()
                    ->makeTextureGlyph( _width, _height, texture_border, _bytespp, &provider, &uv, &slot, _doc );

                MENGINE_ASSERTION_MEMORY_PANIC( texture, "invalid make texture glyph" );

                TTFGlyphQuad & quad = ttf_glyph.quads[_index];

                quad.offset.x = (float)_x * sampleInv;
                quad.offset.y = (float)_y * sampleInv;
                quad.size.x = (float)_width * sampleInv;
                quad.size.y = (float)_height * sampleInv;
                quad.uv = uv;
                quad.texture = texture;
                quad.slot = slot;
            } );
        }
        else
        {
            TTFFontTextureGlyphProvider provider( glyph_bitmap.width, glyph_bitmap.rows, bitmapBuffer, bitmapPitch, bitmap_channel );

            mt::uv4f uv;
            uint32_t slot;
            RenderTextureInterfacePtr texture = TTFATLAS_SERVICE()
                ->makeTextureGlyph( glyph_bitmap.width, glyph_bitmap.rows, texture_border, bitmap_channel, &provider, &uv, &slot, _doc );

            MENGINE_ASSERTION_MEMORY_PANIC( texture, "invalid make texture glyph" );

            TTFGlyphQuad & quad = ttf_glyph.quads[0];

            quad.offset.x = (float)glyph->bitmap_left * sampleInv;
            quad.offset.y = -(float)glyph->bitmap_top * sampleInv;
            quad.size.x = (float)glyph_bitmap.width * sampleInv;
            quad.size.y = (float)glyph_bitmap.rows * sampleInv;
            quad.uv = uv;
            quad.texture = texture;
            quad.slot = slot;
        }

        glyphs.emplace_back( ttf_glyph );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool TTFFont::_validateGlyphes( const U32String & _codes ) const
    {
        const TTFFontGlyph * ttfGlyph = m_glyph.getT<const TTFFontGlyph *>();

        const ContentInterfacePtr & content = ttfGlyph->getGlyphContent();

        MemoryInterfacePtr memory = content->createMemoryFile( false, false, MENGINE_DOCUMENT_FACTORABLE );

        if( memory == nullptr )
        {
            return false;
        }

        FT_Byte * memory_byte = memory->getBuffer();
        size_t memory_size = memory->getSize();

        if( memory_byte == nullptr )
        {
            return false;
        }

        FT_Face face;
        FT_Error err_code = FT_New_Memory_Face( m_ftlibrary, memory_byte, (FT_Long)memory_size, 0, &face );

        if( err_code != 0 )
        {
            const Char * err_message = FT_Error_String( err_code );

            LOGGER_ERROR( "ttf font '%s' invalid new memory face size '%zu' error [%s]"
                , this->getName().c_str()
                , memory_size
                , err_message
            );

            return false;
        }

        err_code = FT_Select_Charmap( face, FT_ENCODING_UNICODE );

        if( err_code != FT_Err_Ok )
        {
            const Char * err_message = FT_Error_String( err_code );

            LOGGER_ERROR( "ttf font '%s' invalid select charmap 'FT_ENCODING_UNICODE' error [%s]"
                , this->getName().c_str()
                , err_message
            );

            FT_Done_Face( face );

            return false;
        }

        if( this->updateFTFaceSize( face ) == false )
        {
            FT_Done_Face( face );

            return false;
        }

        bool successful = true;

        for( Char32 ch : _codes )
        {
            FT_ULong ttf_code = (FT_ULong)ch;

            FT_UInt glyph_index = FT_Get_Char_Index( face, ttf_code );

            if( glyph_index == 0 )
            {
                hb_unicode_funcs_t * unicodeFunctions = hb_unicode_funcs_get_default();
                hb_codepoint_t codepoint = (hb_codepoint_t)ttf_code;
                hb_unicode_general_category_t category = hb_unicode_general_category( unicodeFunctions, codepoint );

                if( category == HB_UNICODE_GENERAL_CATEGORY_FORMAT )
                {
                    continue;
                }

                if( ttf_code >= MENGINE_TTF_VARIATION_SELECTORS_FIRST && ttf_code <= MENGINE_TTF_VARIATION_SELECTORS_LAST )
                {
                    continue;
                }

                if( ttf_code >= MENGINE_TTF_VARIATION_SELECTORS_SUPPLEMENT_FIRST && ttf_code <= MENGINE_TTF_VARIATION_SELECTORS_SUPPLEMENT_LAST )
                {
                    continue;
                }

                LOGGER_ERROR( "ttf font '%s' lacks glyph U+%04lX"
                    , this->getName().c_str()
                    , ttf_code
                );

                successful = false;

                continue;
            }

            err_code = FT_Load_Glyph( face, glyph_index, FT_LOAD_RENDER | FT_LOAD_NO_AUTOHINT | FT_LOAD_COLOR );

            if( err_code != FT_Err_Ok )
            {
                const Char * err_message = FT_Error_String( err_code );

                LOGGER_ERROR( "ttf font '%s' invalid load glyph code '%lu' error [%s]"
                    , this->getName().c_str()
                    , ttf_code
                    , err_message
                );

                successful = false;

                continue;
            }

            FT_GlyphSlot glyph = face->glyph;

            const FT_Bitmap & bitmap = glyph->bitmap;

            uint8_t pixel_mode = bitmap.pixel_mode;

            switch( pixel_mode )
            {
            case FT_PIXEL_MODE_NONE:
            case FT_PIXEL_MODE_LCD:
            case FT_PIXEL_MODE_LCD_V:
                {
                    LOGGER_ERROR( "ttf font '%s' glyph '%lu' unsupport mode '%u'"
                        , this->getName().c_str()
                        , ttf_code
                        , pixel_mode
                    );

                    successful = false;
                }break;
            default:
                break;
            };
        }

        FT_Done_Face( face );

        return successful;
    }
    //////////////////////////////////////////////////////////////////////////
    bool TTFFont::loadFaceGlyph_( GlyphCode _code, FT_Face * const _face ) const
    {
        const TTFFontGlyph * fontGlyph = m_glyph.getT<const TTFFontGlyph *>();

        const TTFDataInterfacePtr dataTTF = fontGlyph->getTTFData();

        FT_Face face = this->getFTFace( dataTTF );

        if( face == nullptr )
        {
            return false;
        }

        FT_UInt glyph_index = FT_Get_Char_Index( face, _code );

        FT_Error err_code = FT_Load_Glyph( face, glyph_index, FT_LOAD_RENDER | FT_LOAD_NO_AUTOHINT | FT_LOAD_COLOR );

        if( err_code != FT_Err_Ok )
        {
            const Char * err_message = FT_Error_String( err_code );

            LOGGER_ERROR( "ttf font '%s' invalid load glyph code '%u' error [%s]"
                , this->getName().c_str()
                , _code
                , err_message
            );

            return false;
        }

        *_face = face;

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void TTFFont::setShapingLanguage( const ConstString & _language )
    {
        if( m_shapingLanguage == _language )
        {
            return;
        }

        MENGINE_ASSERTION_FATAL( this->isCompile() == false, "font '%s' set shaping language while compiled"
            , this->getName().c_str()
        );

        m_shapingLanguage = _language;
    }
    //////////////////////////////////////////////////////////////////////////
    const ConstString & TTFFont::getShapingLanguage() const
    {
        return m_shapingLanguage;
    }
    //////////////////////////////////////////////////////////////////////////
    bool TTFFont::isTextShaping() const
    {
        return m_shapingLanguage.empty() == false;
    }
    //////////////////////////////////////////////////////////////////////////
    bool TTFFont::shapeText( const U32String & _text, ETextDirection _direction, VectorFontShapedGlyphs * const _glyphs, const DocumentInterfacePtr & _doc )
    {
        FT_Face face = this->getCompiledFace_();

        if( face == nullptr )
        {
            return false;
        }

        MENGINE_ASSERTION_MEMORY_PANIC( m_hbFont, "ttf font '%s' shape text without shaping font"
            , this->getName().c_str()
        );

        hb_ft_font_changed( m_hbFont );

        const Char * language = m_shapingLanguage.c_str();
        float sampleInv = this->getSampleInv();

        if( Detail::shapeText( m_hbFont, _text, _direction, language, sampleInv, _glyphs ) == false )
        {
            return false;
        }

        for( const FontShapedGlyphDesc & glyph : *_glyphs )
        {
            if( this->prepareGlyphIndex_( face, glyph.index, _doc ) == false )
            {
                return false;
            }
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool TTFFont::getShapedGlyph( uint32_t _layout, uint32_t _index, Glyph * const _glyph ) const
    {
        if( this->getGlyphIndex_( _layout, _index, _glyph ) == false )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool TTFFont::hasGlyph( GlyphCode _code ) const
    {
        FT_Face face = this->getCompiledFace_();

        if( face == nullptr )
        {
            return false;
        }

        FT_UInt index = FT_Get_Char_Index( face, _code == 160 ? 32 : _code );
        Glyph glyph;
        return this->getGlyphIndex_( 0, index, &glyph );
    }
    //////////////////////////////////////////////////////////////////////////
    bool TTFFont::getGlyphIndex_( uint32_t _layout, uint32_t _index, Glyph * const _glyph ) const
    {
        uint32_t code_hash = _index % MENGINE_TTF_FONT_GLYPH_HASH_SIZE;
        const VectorTTFGlyphs & glyphs = m_glyphsHash[code_hash];

        VectorTTFGlyphs::const_iterator it_found = StdAlgorithm::find_if( glyphs.begin(), glyphs.end(), [_index]( const TTFGlyph & _glyph )
        {
            return _glyph.index == _index;
        } );

        if( it_found == glyphs.end() )
        {
            return false;
        }

        const TTFGlyph & glyph = *it_found;
        const TTFGlyphQuad & quad = glyph.quads[_layout];

        _glyph->advance = glyph.advance;
        _glyph->offset = quad.offset;
        _glyph->size = quad.size;
        _glyph->uv = quad.uv;
        _glyph->texture = quad.texture;

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool TTFFont::getGlyph( uint32_t _layout, GlyphCode _code, GlyphCode _next, Glyph * const _glyph ) const
    {
        FT_Face face = this->getCompiledFace_();

        if( face == nullptr )
        {
            return false;
        }

        _code = _code == 160 ? 32 : _code;
        _next = _next == 160 ? 32 : _next;
        FT_UInt index = FT_Get_Char_Index( face, _code );

        if( this->getGlyphIndex_( _layout, index, _glyph ) == false )
        {
            return false;
        }

        if( _next == 0 )
        {
            return true;
        }

        if( FT_HAS_KERNING( face ) == false )
        {
            return true;
        }

        FT_UInt code_index = FT_Get_Char_Index( face, _code );
        FT_UInt next_index = FT_Get_Char_Index( face, _next );

        if( next_index == 0 )
        {
            return true;
        }

        FT_Vector ttf_kerning;
        FT_Error err_kerning_code = FT_Get_Kerning( face, code_index, next_index, FT_KERNING_DEFAULT, &ttf_kerning );

        if( err_kerning_code != FT_Err_Ok )
        {
            const Char * err_message = FT_Error_String( err_kerning_code );

            LOGGER_ERROR( "ttf font '%s' invalid get kerning code '%u' next '%u' error [%s]"
                , this->getName().c_str()
                , _code
                , _next
                , err_message
            );

            return true;
        }

        if( ttf_kerning.x == 0 )
        {
            return true;
        }

        float sampleInv = this->getSampleInv();
        float kerning = (float)ttf_kerning.x * MENGINE_FT_INV64 * sampleInv;

        _glyph->advance += kerning;

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    uint32_t TTFFont::getLayoutCount() const
    {
        if( m_effect != nullptr )
        {
            uint32_t layoutCount = m_effect->getLayoutCount();

            return layoutCount;
        }

        return 1;
    }
    //////////////////////////////////////////////////////////////////////////
    float TTFFont::getFontAscender() const
    {
        return m_ttfAscender;
    }
    //////////////////////////////////////////////////////////////////////////
    float TTFFont::getFontDescender() const
    {
        return m_ttfDescender;
    }
    //////////////////////////////////////////////////////////////////////////
    float TTFFont::getFontHeight() const
    {
        return m_ttfHeight;
    }
    //////////////////////////////////////////////////////////////////////////
    float TTFFont::getFontBearingYA() const
    {
        return m_ttfBearingYA;
    }
    //////////////////////////////////////////////////////////////////////////
    bool TTFFont::getFontPremultiply() const
    {
        if( m_effect != nullptr )
        {
            return true;
        }

        return false;
    }
    //////////////////////////////////////////////////////////////////////////
    float TTFFont::getFontSpacing() const
    {
        return m_ttfSpacing;
    }
    //////////////////////////////////////////////////////////////////////////
    void TTFFont::notifyRenderDeviceLostPrepare()
    {
        this->clearGlyphs_();
    }
    //////////////////////////////////////////////////////////////////////////
    void TTFFont::releaseGlyphs_()
    {
        for( uint32_t index = 0; index != MENGINE_TTF_FONT_GLYPH_HASH_SIZE; ++index )
        {
            const VectorTTFGlyphs & glyphs = m_glyphsHash[index];

            for( const TTFGlyph & glyph : glyphs )
            {
                for( const TTFGlyphQuad & quad : glyph.quads )
                {
                    if( quad.texture == nullptr )
                    {
                        continue;
                    }

                    TTFATLAS_SERVICE()
                        ->releaseTextureGlyph( quad.texture, quad.slot );
                }
            }
        }

        this->clearGlyphs_();
    }
    //////////////////////////////////////////////////////////////////////////
    void TTFFont::clearGlyphs_()
    {
        for( uint32_t index = 0; index != MENGINE_TTF_FONT_GLYPH_HASH_SIZE; ++index )
        {
            VectorTTFGlyphs & glyphs = m_glyphsHash[index];

            glyphs.clear();
        }
    }
    //////////////////////////////////////////////////////////////////////////
    uint32_t TTFFont::getSample() const
    {
        if( m_effect != nullptr )
        {
            uint32_t sample = m_effect->getEffectSample();

            return sample;
        }

        return 1;
    }
    //////////////////////////////////////////////////////////////////////////
    float TTFFont::getSampleInv() const
    {
        if( m_effect != nullptr )
        {
            float sample = m_effect->getEffectSampleInv();

            return sample;
        }

        return 1.f;
    }
    //////////////////////////////////////////////////////////////////////////
    FT_Face TTFFont::getCompiledFace_() const
    {
        if( this->isCompile() == false )
        {
            return nullptr;
        }

        const TTFFontGlyph * glyph = m_glyph.getT<const TTFFontGlyph *>();
        const TTFDataInterfacePtr & data = glyph->getTTFData();

        FT_Face face = this->getFTFace( data );

        return face;
    }
    //////////////////////////////////////////////////////////////////////////
    FT_Face TTFFont::getFTFace( const TTFDataInterfacePtr & _data ) const
    {
        FT_Face face = _data->getFTFace();

        if( this->updateFTFaceSize( face ) == false )
        {
            return nullptr;
        }

        return face;
    }
    //////////////////////////////////////////////////////////////////////////
    bool TTFFont::updateFTFaceSize( FT_Face _face ) const
    {
        uint32_t sample = this->getSample();

        int32_t fe_height = (int32_t)(m_height * sample);

        FT_Error err_pixel_sizes = FT_Set_Pixel_Sizes( _face, 0, fe_height );

        if( err_pixel_sizes != FT_Err_Ok )
        {
            const Char * err_message = FT_Error_String( err_pixel_sizes );

            LOGGER_ERROR( "ttf font '%s' invalid set pixel sizes '%u' error [%s]"
                , this->getName().c_str()
                , fe_height
                , err_message
            );

            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
}
