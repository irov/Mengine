#include "TextValidatePlugin.h"

#include "Interface/ApplicationInterface.h"
#include "Interface/TextServiceInterface.h"

#include "Kernel/BuildMode.h"
#include "Kernel/Logger.h"
#include "Kernel/OptionHelper.h"
#include "Kernel/NotificationHelper.h"
#include "Kernel/PluginHelper.h"
#include "Kernel/String.h"
#include "Kernel/U32String.h"

//////////////////////////////////////////////////////////////////////////
PLUGIN_FACTORY( TextValidate, Mengine::TextValidatePlugin );
//////////////////////////////////////////////////////////////////////////
namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    namespace Detail
    {
        //////////////////////////////////////////////////////////////////////////
        static bool validateTextFont( const ConstString & _textId, const FontInterfacePtr & _font, const ConstString & _locale )
        {
            if( _font->isAvailableFont() == false )
            {
                LOGGER_ERROR( "text '%s' font '%s' unavailable for locale '%s'"
                    , _textId.c_str()
                    , _font->getName().c_str()
                    , _locale.c_str()
                );

                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool validateTextEntry( const TextEntryInterfacePtr & _entry, const FontInterfacePtr & _baseFont, const ConstString & _locale )
        {
            const ConstString & textId = _entry->getKey();

            if( Detail::validateTextFont( textId, _baseFont, _locale ) == false )
            {
                return false;
            }

            const String & text = _entry->getValue();

            const Char * value = text.c_str();
            size_t size = text.size();

            U32String preparedText;
            if( _baseFont->prepareText( value, size, &preparedText ) == false )
            {
                return false;
            }

            auto validateChunk = [&textId, &_locale]( const FontInterfacePtr & _chunkFont, const Char32 * _chunk, size_t _size )
            {
                if( Detail::validateTextFont( textId, _chunkFont, _locale ) == false )
                {
                    return false;
                }

                U32String fragment( _chunk, _size );

                if( _chunkFont->validateText( textId, fragment ) == false )
                {
                    return false;
                }

                return true;
            };

            if( TEXT_SERVICE()
                ->foreachTextFontChunk( preparedText, _baseFont, validateChunk ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
    }
    //////////////////////////////////////////////////////////////////////////
    TextValidatePlugin::TextValidatePlugin()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    TextValidatePlugin::~TextValidatePlugin()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    bool TextValidatePlugin::_initializePlugin()
    {
        NOTIFICATION_ADDOBSERVERMETHOD_THIS( NOTIFICATOR_BOOTSTRAPPER_INITIALIZE_GAME, &TextValidatePlugin::notifyBootstrapperInitializeGame_, MENGINE_DOCUMENT_FACTORABLE );
        NOTIFICATION_ADDOBSERVERMETHOD_THIS( NOTIFICATOR_CHANGE_LOCALE_POST, &TextValidatePlugin::notifyChangeLocalePost_, MENGINE_DOCUMENT_FACTORABLE );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void TextValidatePlugin::_finalizePlugin()
    {
        NOTIFICATION_REMOVEOBSERVER_THIS( NOTIFICATOR_BOOTSTRAPPER_INITIALIZE_GAME );
        NOTIFICATION_REMOVEOBSERVER_THIS( NOTIFICATOR_CHANGE_LOCALE_POST );
    }
    //////////////////////////////////////////////////////////////////////////
    void TextValidatePlugin::notifyBootstrapperInitializeGame_()
    {
        this->validateTexts_();
    }
    //////////////////////////////////////////////////////////////////////////
    void TextValidatePlugin::notifyChangeLocalePost_( const ConstString & _prevLocale, const ConstString & _locale )
    {
        MENGINE_UNUSED( _prevLocale );
        MENGINE_UNUSED( _locale );

        this->validateTexts_();
    }
    //////////////////////////////////////////////////////////////////////////
    void TextValidatePlugin::validateTexts_()
    {
        bool OPTION_notextcheck = HAS_OPTION( "notextcheck" );

        if( OPTION_notextcheck == true )
        {
            return;
        }

        bool windowsDebug = Helper::isWindowsDebug();

        if( windowsDebug == false )
        {
            return;
        }

        bool developmentMode = Helper::isDevelopmentMode();

        if( developmentMode == false )
        {
            return;
        }

        LOGGER_MESSAGE_RELEASE( "Validate Texts..." );

        const ConstString & locale = APPLICATION_SERVICE()
            ->getLocale();

        bool successful = true;

        auto validateEntry = [&locale, &successful]( const TextEntryInterfacePtr & _textEntry )
        {
            const FontInterfacePtr & font = _textEntry->getFont();

            if( font == nullptr )
            {
                return;
            }

            if( Detail::validateTextEntry( _textEntry, font, locale ) == false )
            {
                LOGGER_ERROR( "text '%s' invalid"
                    , _textEntry->getKey().c_str()
                );

                successful = false;
            }
        };

        TEXT_SERVICE()
            ->foreachTextEntry( validateEntry );

        if( successful == false )
        {
            LOGGER_MESSAGE_RELEASE( "validate texts [FAILURE]" );

            bool OPTION_notextcheckcritical = HAS_OPTION( "notextcheckcritical" );

            if( OPTION_notextcheckcritical == false )
            {
                LOGGER_FATAL( "please fix [text] and restart application!" );

                throw ExceptionNotificationFailed();
            }
        }
        else
        {
            LOGGER_MESSAGE_RELEASE( "validate texts [OK]" );
        }
    }
    //////////////////////////////////////////////////////////////////////////
}
