#pragma once

#include "TTFIncluder.h"
#include "TTFInterface.h"
#include "TTFDataInterface.h"
#include "TTFFontSettingsInterface.h"

#include "Interface/MemoryInterface.h"
#include "Interface/FontInterface.h"

#include "TTFFontGlyph.h"

#include "Kernel/String.h"
#include "Kernel/FontBase.h"
#include "Kernel/Vector.h"

#include "math/uv4.h"

#ifndef MENGINE_TTF_FONT_GLYPH_HASH_SIZE
#define MENGINE_TTF_FONT_GLYPH_HASH_SIZE 37
#endif

#ifndef MENGINE_TTF_FONT_MAX_LAYOUTS
#define MENGINE_TTF_FONT_MAX_LAYOUTS 4
#endif

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    class TTFFont
        : public FontBase
    {
        DECLARE_FACTORABLE( TTFFont );

    public:
        TTFFont();
        ~TTFFont() override;

    public:
        void setFTLibrary( FT_Library _library );
        FT_Library getFTLibrary() const;

    public:
        void setGlyph( const FontGlyphInterfacePtr & _glyph ) override;
        void setHeight( uint32_t _height ) override;

    public:
        void setEffect( const FontEffectInterfacePtr & _effect ) override;
        const FontEffectInterfacePtr & getEffect() const override;

    public:
        void setSettings( const TTFFontSettingsInterfacePtr & _settings );

    public:
        bool initialize() override;
        void finalize() override;

        bool compile() override;
        bool isAvailableFont() const override;

    protected:
        bool _compile() override;
        void _release() override;

    protected:
        bool _prefetch( const PrefetcherObserverInterfacePtr & _observer ) override;
        void _unfetch() override;

    public:
        void setShapingLanguage( const ConstString & _language );
        const ConstString & getShapingLanguage() const;

    public:
        bool isTextShaping() const override;
        bool shapeText( const U32String & _text, ETextDirection _direction, VectorFontShapedGlyphs * const _glyphs, const DocumentInterfacePtr & _doc ) override;
        bool getShapedGlyph( uint32_t _layout, uint32_t _index, Glyph * const _glyph ) const override;

    public:
        bool hasGlyph( GlyphCode _code ) const override;
        bool getGlyph( uint32_t _layout, GlyphCode _code, GlyphCode _next, Glyph * const _glyph ) const override;

    protected:
        uint32_t getLayoutCount() const override;

    protected:
        float getFontAscender() const override;
        float getFontDescender() const override;
        float getFontHeight() const override;
        float getFontBearingYA() const override;
        float getFontSpacing() const override;

    protected:
        bool getFontPremultiply() const override;

    protected:
        bool _validateGlyphes( const U32String & _codes ) const override;
        bool _prepareGlyph( GlyphCode _code, const DocumentInterfacePtr & _doc ) override;

    protected:
        bool loadFaceGlyph_( GlyphCode _code, FT_Face * const _face ) const;
        bool prepareGlyphIndex_( FT_Face _face, uint32_t _index, const DocumentInterfacePtr & _doc );
        bool getGlyphIndex_( uint32_t _layout, uint32_t _index, Glyph * const _glyph ) const;

    protected:
        void notifyRenderDeviceLostPrepare();
        void notifyChangeLocale_( const ConstString & _prevLocale, const ConstString & _locale );

        void applySettings_( const ConstString & _locale );
        void unfetchPrefetched_( const FontGlyphInterfacePtr & _keepGlyph, const FontEffectInterfacePtr & _keepEffect );

    protected:
        void releaseGlyphs_();
        void clearGlyphs_();

    protected:
        uint32_t getSample() const;
        float getSampleInv() const;

    protected:
        FT_Face getCompiledFace_() const;
        FT_Face getFTFace( const TTFDataInterfacePtr & _data ) const;
        bool updateFTFaceSize( FT_Face _face ) const;

    protected:
        FT_Library m_ftlibrary;

        ConstString m_shapingLanguage;
        hb_font_t * m_hbFont;

        FontEffectInterfacePtr m_effect;

        TTFFontSettingsInterfacePtr m_localeSettings;

        FontGlyphInterfacePtr m_prefetchedGlyph;
        FontEffectInterfacePtr m_prefetchedEffect;
        uint32_t m_prefetchCount;

        mutable bool m_missingGlyphReported;

        float m_ttfAscender;
        float m_ttfDescender;
        float m_ttfHeight;
        float m_ttfBearingYA;
        float m_ttfSpacing;

        struct TTFGlyphQuad
        {
            mt::vec2f offset;
            mt::vec2f size;

            mt::uv4f uv;
            RenderTextureInterfacePtr texture;
            uint32_t slot;
        };

        struct TTFGlyph
        {
            uint32_t index;

            float advance;

            TTFGlyphQuad quads[MENGINE_TTF_FONT_MAX_LAYOUTS];
        };

        typedef Vector<TTFGlyph> VectorTTFGlyphs;
        VectorTTFGlyphs m_glyphsHash[MENGINE_TTF_FONT_GLYPH_HASH_SIZE];
    };
    //////////////////////////////////////////////////////////////////////////
    typedef IntrusivePtr<TTFFont, FontInterface> TTFFontPtr;
    //////////////////////////////////////////////////////////////////////////
}