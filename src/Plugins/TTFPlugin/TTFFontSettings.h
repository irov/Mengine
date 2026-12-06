#pragma once

#include "TTFFontSettingsInterface.h"

#include "Interface/FileGroupInterface.h"

#include "Kernel/Params.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    class TTFFontSettings
        : public TTFFontSettingsInterface
    {
        DECLARE_FACTORABLE( TTFFontSettings );

    public:
        TTFFontSettings( const ConstString & _fontName, const FileGroupInterfacePtr & _fileGroup );
        ~TTFFontSettings() override;

    public:
        void setGlyphs( Params && _glyphs );
        void setEffectParams( Params && _paths, Params && _names, Params && _types, Params && _samples );
        void setShapingLanguages( Params && _languages );
        void setFontColors( Params && _colors );
        void setHeights( Params && _heights );
        void setLineOffsets( Params && _lineOffsets );
        void setCharOffsets( Params && _charOffsets );

    protected:
        FontEffectInterfacePtr genEffect( const ConstString & _locale, const ConstString & _canonicalLocale ) override;

    protected:
        FontGlyphInterfacePtr getGlyph( const ConstString & _locale, const ConstString & _canonicalLocale ) const override;
        const ConstString & getShapingLanguage( const ConstString & _locale, const ConstString & _canonicalLocale ) const override;
        const Color * getFontColor( const ConstString & _locale, const ConstString & _canonicalLocale ) const override;
        uint32_t getHeight( const ConstString & _locale, const ConstString & _canonicalLocale ) const override;
        const double * getLineOffset( const ConstString & _locale, const ConstString & _canonicalLocale ) const override;
        const double * getCharOffset( const ConstString & _locale, const ConstString & _canonicalLocale ) const override;

    protected:
        ConstString m_fontName;
        FileGroupInterfacePtr m_fileGroup;

        Params m_effectPaths;
        Params m_effectNames;
        Params m_effectTypes;
        Params m_effectSamples;

        Params m_glyphs;
        Params m_shapingLanguages;
        Params m_fontColors;
        Params m_heights;
        Params m_lineOffsets;
        Params m_charOffsets;
    };
    //////////////////////////////////////////////////////////////////////////
    typedef IntrusivePtr<TTFFontSettings> TTFFontSettingsPtr;
    //////////////////////////////////////////////////////////////////////////
}
