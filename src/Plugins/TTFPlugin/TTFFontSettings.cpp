#include "TTFFontSettings.h"

#include "Interface/PrototypeServiceInterface.h"

#include "Kernel/AssertionMemoryPanic.h"
#include "Kernel/ConstStringHelper.h"
#include "Kernel/ContentHelper.h"
#include "Kernel/DocumentHelper.h"
#include "Kernel/Logger.h"

#include "Config/StdUtility.h"
#include "Config/Variant.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    namespace Detail
    {
        //////////////////////////////////////////////////////////////////////////
        template<class T>
        static const T * findTTFFontLocaleValue( const Params & _values, const ConstString & _locale, const ConstString & _canonicalLocale )
        {
            const ConstString & all = STRINGIZE_STRING_LOCAL( "all" );
            const ConstString keys[] = {_locale, _canonicalLocale, all};

            for( const ConstString & key : keys )
            {
                if( key.empty() == true )
                {
                    continue;
                }

                Params::const_iterator it_found = _values.find( key );

                if( it_found == _values.end() )
                {
                    continue;
                }

                const T * value = Helper::get<T>( it_found->second );

                return value;
            }

            return nullptr;
        }
        //////////////////////////////////////////////////////////////////////////
        template<class T>
        static T findTTFFontLocaleValue( const Params & _values, const ConstString & _locale, const ConstString & _canonicalLocale, const T & _default )
        {
            const T * value = Detail::findTTFFontLocaleValue<T>( _values, _locale, _canonicalLocale );

            if( value == nullptr )
            {
                return _default;
            }

            return *value;
        }
        //////////////////////////////////////////////////////////////////////////
    }
    //////////////////////////////////////////////////////////////////////////
    TTFFontSettings::TTFFontSettings( const ConstString & _fontName, const FileGroupInterfacePtr & _fileGroup )
        : m_fontName( _fontName )
        , m_fileGroup( _fileGroup )
    {
    }
    //////////////////////////////////////////////////////////////////////////
    TTFFontSettings::~TTFFontSettings()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    void TTFFontSettings::setGlyphs( Params && _glyphs )
    {
        m_glyphs = StdUtility::move( _glyphs );
    }
    //////////////////////////////////////////////////////////////////////////
    void TTFFontSettings::setEffectParams( Params && _paths, Params && _names, Params && _types, Params && _samples )
    {
        m_effectPaths = StdUtility::move( _paths );
        m_effectNames = StdUtility::move( _names );
        m_effectTypes = StdUtility::move( _types );
        m_effectSamples = StdUtility::move( _samples );
    }
    //////////////////////////////////////////////////////////////////////////
    void TTFFontSettings::setShapingLanguages( Params && _languages )
    {
        m_shapingLanguages = StdUtility::move( _languages );
    }
    //////////////////////////////////////////////////////////////////////////
    void TTFFontSettings::setFontColors( Params && _colors )
    {
        m_fontColors = StdUtility::move( _colors );
    }
    //////////////////////////////////////////////////////////////////////////
    void TTFFontSettings::setHeights( Params && _heights )
    {
        m_heights = StdUtility::move( _heights );
    }
    //////////////////////////////////////////////////////////////////////////
    void TTFFontSettings::setLineOffsets( Params && _lineOffsets )
    {
        m_lineOffsets = StdUtility::move( _lineOffsets );
    }
    //////////////////////////////////////////////////////////////////////////
    void TTFFontSettings::setCharOffsets( Params && _charOffsets )
    {
        m_charOffsets = StdUtility::move( _charOffsets );
    }
    //////////////////////////////////////////////////////////////////////////
    FontGlyphInterfacePtr TTFFontSettings::getGlyph( const ConstString & _locale, const ConstString & _canonicalLocale ) const
    {
        const ParamFactorablePtr * value = Detail::findTTFFontLocaleValue<ParamFactorablePtr>( m_glyphs, _locale, _canonicalLocale );

        if( value == nullptr )
        {
            return nullptr;
        }

        FontGlyphInterfacePtr glyph = FontGlyphInterfacePtr::from( *value );

        return glyph;
    }
    //////////////////////////////////////////////////////////////////////////
    FontEffectInterfacePtr TTFFontSettings::genEffect( const ConstString & _locale, const ConstString & _canonicalLocale )
    {
        FilePath effectPath = Detail::findTTFFontLocaleValue( m_effectPaths, _locale, _canonicalLocale, FilePath::none() );

        if( effectPath.empty() == true )
        {
            return nullptr;
        }

        ConstString effectName = Detail::findTTFFontLocaleValue( m_effectNames, _locale, _canonicalLocale, ConstString::none() );

        if( effectName.empty() == true )
        {
            LOGGER_ERROR( "ttf font settings '%s' don't setup FEName for locale '%s'"
                , m_fontName.c_str()
                , _locale.c_str()
            );

            return nullptr;
        }

        const ConstString & defaultEffectType = STRINGIZE_STRING_LOCAL( "FEFile" );

        ConstString effectType = Detail::findTTFFontLocaleValue( m_effectTypes, _locale, _canonicalLocale, defaultEffectType );

        if( effectType.empty() == true )
        {
            LOGGER_ERROR( "ttf font settings '%s' empty FEType for locale '%s'"
                , m_fontName.c_str()
                , _locale.c_str()
            );

            return nullptr;
        }

        const ConstString & category = STRINGIZE_STRING_LOCAL( "FontEffect" );

        PrototypeGeneratorInterfacePtr generator;
        if( PROTOTYPE_SERVICE()
            ->hasGenerator( category, effectType, &generator ) == false )
        {
            LOGGER_ERROR( "ttf font settings '%s' invalid font effect type '%s' for locale '%s'"
                , m_fontName.c_str()
                , effectType.c_str()
                , _locale.c_str()
            );

            return nullptr;
        }

        DocumentInterfacePtr doc = MENGINE_DOCUMENT_FACTORABLE;

        FontEffectInterfacePtr effect = generator->generate( doc );

        MENGINE_ASSERTION_MEMORY_PANIC( effect, "ttf font settings '%s' invalid create font effect '%s'"
            , m_fontName.c_str()
            , effectType.c_str()
        );

        UnknownFontEffectFileInterface * unknownEffect = effect->getDynamicUnknown();

        if( unknownEffect == nullptr )
        {
            LOGGER_ERROR( "ttf font settings '%s' font effect '%s' is not file based"
                , m_fontName.c_str()
                , effectType.c_str()
            );

            return nullptr;
        }

        ContentInterfacePtr content = Helper::makeFileContent( m_fileGroup, effectPath, doc );

        MENGINE_ASSERTION_MEMORY_PANIC( content, "invalid make content '%s'"
            , effectPath.c_str()
        );

        effect->setContent( content );

        unknownEffect->setEffectName( effectName );

        const ParamInteger * sample = Detail::findTTFFontLocaleValue<ParamInteger>( m_effectSamples, _locale, _canonicalLocale );

        if( sample != nullptr )
        {
            effect->setEffectSample( (uint32_t)*sample );
        }

        return effect;
    }
    //////////////////////////////////////////////////////////////////////////
    const ConstString & TTFFontSettings::getShapingLanguage( const ConstString & _locale, const ConstString & _canonicalLocale ) const
    {
        const ParamConstString * value = Detail::findTTFFontLocaleValue<ParamConstString>( m_shapingLanguages, _locale, _canonicalLocale );

        const ConstString & language = value != nullptr ? *value : ConstString::none();

        return language;
    }
    //////////////////////////////////////////////////////////////////////////
    const Color * TTFFontSettings::getFontColor( const ConstString & _locale, const ConstString & _canonicalLocale ) const
    {
        const ParamColor * color = Detail::findTTFFontLocaleValue<ParamColor>( m_fontColors, _locale, _canonicalLocale );

        return color;
    }
    //////////////////////////////////////////////////////////////////////////
    uint32_t TTFFontSettings::getHeight( const ConstString & _locale, const ConstString & _canonicalLocale ) const
    {
        uint32_t height = (uint32_t)Detail::findTTFFontLocaleValue( m_heights, _locale, _canonicalLocale, MENGINE_INT64_C(0) );

        return height;
    }
    //////////////////////////////////////////////////////////////////////////
    const double * TTFFontSettings::getLineOffset( const ConstString & _locale, const ConstString & _canonicalLocale ) const
    {
        const ParamDouble * offset = Detail::findTTFFontLocaleValue<ParamDouble>( m_lineOffsets, _locale, _canonicalLocale );

        return offset;
    }
    //////////////////////////////////////////////////////////////////////////
    const double * TTFFontSettings::getCharOffset( const ConstString & _locale, const ConstString & _canonicalLocale ) const
    {
        const ParamDouble * offset = Detail::findTTFFontLocaleValue<ParamDouble>( m_charOffsets, _locale, _canonicalLocale );

        return offset;
    }
    //////////////////////////////////////////////////////////////////////////
}
