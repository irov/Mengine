#pragma once

#include "Interface/ServantInterface.h"
#include "Interface/FontGlyphInterface.h"
#include "Interface/FontEffectInterface.h"

#include "Kernel/Color.h"
#include "Kernel/ConstString.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    class TTFFontSettingsInterface
        : public ServantInterface
    {
    public:
        virtual FontEffectInterfacePtr genEffect( const ConstString & _locale, const ConstString & _canonicalLocale ) = 0;

    public:
        virtual FontGlyphInterfacePtr getGlyph( const ConstString & _locale, const ConstString & _canonicalLocale ) const = 0;
        virtual const ConstString & getShapingLanguage( const ConstString & _locale, const ConstString & _canonicalLocale ) const = 0;
        virtual const Color * getFontColor( const ConstString & _locale, const ConstString & _canonicalLocale ) const = 0;
        virtual uint32_t getHeight( const ConstString & _locale, const ConstString & _canonicalLocale ) const = 0;
        virtual const double * getLineOffset( const ConstString & _locale, const ConstString & _canonicalLocale ) const = 0;
        virtual const double * getCharOffset( const ConstString & _locale, const ConstString & _canonicalLocale ) const = 0;
    };
    //////////////////////////////////////////////////////////////////////////
    typedef IntrusivePtr<TTFFontSettingsInterface> TTFFontSettingsInterfacePtr;
    //////////////////////////////////////////////////////////////////////////
}
