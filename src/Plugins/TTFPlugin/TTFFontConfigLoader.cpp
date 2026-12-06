#include "TTFFontConfigLoader.h"

#include "Interface/FontServiceInterface.h"

#include "TTFFont.h"
#include "TTFFontSettings.h"

#include "Kernel/Assertion.h"
#include "Kernel/Logger.h"
#include "Kernel/ConstStringHelper.h"
#include "Kernel/FactorableHelper.h"
#include "Kernel/FactorableUnique.h"
#include "Kernel/FilePath.h"

#include "Config/StdUtility.h"
#include "Config/Variant.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    namespace Detail
    {
        //////////////////////////////////////////////////////////////////////////
        template<class T>
        static Params readFontLocaleParams( const ConfigInterfacePtr & _config, const ConstString & _section, const Char * _key )
        {
            Params values;
            _config->hasValue( _section.c_str(), _key, Params(), &values );

#if defined(MENGINE_ASSERTION_DEBUG_ENABLE)
            for( const Params::value_type & entry : values )
            {
                MENGINE_ASSERTION_FATAL( Helper::is<T>( entry.second ) == true, "config section '%s' invalid value for '%s' in locale '%s'"
                    , _section.c_str()
                    , _key
                    , entry.first.c_str()
                );
            }
#endif

            return values;
        }
        //////////////////////////////////////////////////////////////////////////
        template<class T = ConstString>
        static Params readFontLocaleString( const ConfigInterfacePtr & _config, const ConstString & _section, const Char * _key )
        {
            Params values = Detail::readFontLocaleParams<ParamString>( _config, _section, _key );

            for( Params::value_type & entry : values )
            {
                const ParamString * value = Helper::get<ParamString>( entry.second );

                const Char * text = value->c_str();
                ConstString string = Helper::stringizeString( text );

                entry.second = T( string );
            }

            return values;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool loadFontGlyph( const ConstString & _name, const ConstString & _section, FontGlyphInterfacePtr * const _glyph )
        {
            if( _name.empty() == true )
            {
                *_glyph = nullptr;

                return true;
            }

            if( FONT_SERVICE()
                ->hasGlyph( _name, _glyph ) == false )
            {
                LOGGER_ERROR( "ttf font settings '%s' glyph '%s' not found"
                    , _section.c_str()
                    , _name.c_str()
                );

                return false;
            }

            const ConstString & type = Helper::getFactorableType( *_glyph );

            if( type != TTFFontGlyph::getFactorableType() )
            {
                LOGGER_ERROR( "ttf font settings '%s' glyph '%s' has type '%s'"
                    , _section.c_str()
                    , _name.c_str()
                    , type.c_str()
                );

                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool loadFontGlyphs( const ConstString & _section, Params * const _values )
        {
            for( Params::value_type & entry : *_values )
            {
                const ParamString * name = Helper::get<ParamString>( entry.second );

                const Char * text = name->c_str();
                ConstString glyphName = Helper::stringizeString( text );

                FontGlyphInterfacePtr glyph;
                if( Detail::loadFontGlyph( glyphName, _section, &glyph ) == false )
                {
                    return false;
                }

                entry.second = ParamFactorablePtr( glyph );
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
    }
    //////////////////////////////////////////////////////////////////////////
    TTFFontConfigLoader::TTFFontConfigLoader()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    TTFFontConfigLoader::~TTFFontConfigLoader()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    bool TTFFontConfigLoader::load( const FactorablePtr & _factorable, const FileGroupInterfacePtr & _fileGroup, const ConfigInterfacePtr & _config, const DocumentInterfacePtr & _doc )
    {
        TTFFontPtr font = TTFFontPtr::from( _factorable );

        const ConstString & section = font->getName();

        Params glyphs = Detail::readFontLocaleParams<ParamString>( _config, section, "Glyph" );
        Params shapingLanguages = Detail::readFontLocaleString( _config, section, "ShapingLanguage" );
        Params heights = Detail::readFontLocaleParams<ParamInteger>( _config, section, "Height" );
        Params colors = Detail::readFontLocaleParams<ParamColor>( _config, section, "ColorFont" );
        Params lineOffsets = Detail::readFontLocaleParams<ParamDouble>( _config, section, "LineOffset" );
        Params charOffsets = Detail::readFontLocaleParams<ParamDouble>( _config, section, "CharOffset" );
        Params effectPaths = Detail::readFontLocaleString<FilePath>( _config, section, "FEPath" );
        Params effectNames = Detail::readFontLocaleString( _config, section, "FEName" );
        Params effectTypes = Detail::readFontLocaleString( _config, section, "FEType" );
        Params effectSamples = Detail::readFontLocaleParams<ParamInteger>( _config, section, "FESample" );

        if( Detail::loadFontGlyphs( section, &glyphs ) == false )
        {
            return false;
        }

        TTFFontSettingsPtr settings = Helper::makeFactorableUnique<TTFFontSettings>( _doc, section, _fileGroup );

        settings->setGlyphs( StdUtility::move( glyphs ) );
        settings->setShapingLanguages( StdUtility::move( shapingLanguages ) );
        settings->setFontColors( StdUtility::move( colors ) );
        settings->setHeights( StdUtility::move( heights ) );
        settings->setLineOffsets( StdUtility::move( lineOffsets ) );
        settings->setCharOffsets( StdUtility::move( charOffsets ) );
        settings->setEffectParams( StdUtility::move( effectPaths ), StdUtility::move( effectNames ), StdUtility::move( effectTypes ), StdUtility::move( effectSamples ) );

        font->setSettings( settings );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
}