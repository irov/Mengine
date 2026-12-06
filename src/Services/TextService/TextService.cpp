#include "TextService.h"

#include "Interface/ConfigServiceInterface.h"
#include "Interface/ServiceInterface.h"
#include "Interface/ApplicationInterface.h"
#include "Interface/FileGroupInterface.h"
#include "Interface/PrototypeServiceInterface.h"
#include "Interface/OptionsServiceInterface.h"
#include "Interface/StringizeServiceInterface.h"
#include "Interface/ConfigLoaderInterface.h"
#include "Interface/FontServiceInterface.h"

#include "Kernel/FactoryPool.h"
#include "Kernel/Assertion.h"
#include "Kernel/AssertionFactory.h"
#include "Kernel/AssertionMemoryPanic.h"
#include "Kernel/Logger.h"
#include "Kernel/ConstStringHelper.h"
#include "Kernel/Stringalized.h"
#include "Kernel/String.h"
#include "Kernel/BuildMode.h"
#include "Kernel/FileGroupHelper.h"
#include "Kernel/ContentHelper.h"
#include "Kernel/ConfigHelper.h"
#include "Kernel/NotificationHelper.h"
#include "Kernel/UnicodeHelper.h"

#include "Config/StdString.h"
#include "Config/StdIO.h"
#include "Config/StdAlgorithm.h"
#include "Config/StdUtility.h"

#include "xmlsax/xmlsax.hpp"

//////////////////////////////////////////////////////////////////////////
SERVICE_FACTORY( TextService, Mengine::TextService );
//////////////////////////////////////////////////////////////////////////
namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    TextService::TextService()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    TextService::~TextService()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    const ServiceRequiredList & TextService::requiredServices() const
    {
        static const ServiceRequiredList required = {
            SERVICE_ID( ConfigServiceInterface )
        };

        return required;
    }
    //////////////////////////////////////////////////////////////////////////
    bool TextService::_initializeService()
    {
        m_factoryTextEntry = Helper::makeFactoryPool<TextEntry, 128>( MENGINE_DOCUMENT_FACTORABLE );
        m_factoryTextLocalePackage = Helper::makeFactoryPool<TextLocalePackage, 4>( MENGINE_DOCUMENT_FACTORABLE );
        m_factoryTextArgumentValue = Helper::makeFactoryPool<TextArgumentValue, 128>( MENGINE_DOCUMENT_FACTORABLE );
        m_factoryTextArgumentId = Helper::makeFactoryPool<TextArgumentId, 128>( MENGINE_DOCUMENT_FACTORABLE );
        m_factoryTextArgumentContext = Helper::makeFactoryPool<TextArgumentContext, 128>( MENGINE_DOCUMENT_FACTORABLE );

        uint32_t Engine_TextServiceReserveTexts = CONFIG_VALUE_INTEGER( "Engine", "TextServiceReserveTexts", 1024U );

        m_texts.reserve( Engine_TextServiceReserveTexts );

        m_lineDelims.emplace_back( U"\n" );
        m_lineDelims.emplace_back( U"\r\n" );
        m_lineDelims.emplace_back( U"\n\r" );
        m_lineDelims.emplace_back( U"\r" );
        m_lineDelims.emplace_back( U"\u2029" );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void TextService::_finalizeService()
    {
        m_lineDelims.clear();
        m_texts.clear();

        m_aliases.clear();
        m_aliasesArguments.clear();

        for( const TextLocalePackagePtr & package : m_packages )
        {
            package->finalize();
        }

        m_packages.clear();

        MENGINE_ASSERTION_FACTORY_EMPTY( m_factoryTextEntry );
        MENGINE_ASSERTION_FACTORY_EMPTY( m_factoryTextLocalePackage );
        MENGINE_ASSERTION_FACTORY_EMPTY( m_factoryTextArgumentValue );
        MENGINE_ASSERTION_FACTORY_EMPTY( m_factoryTextArgumentId );
        MENGINE_ASSERTION_FACTORY_EMPTY( m_factoryTextArgumentContext );

        m_factoryTextEntry = nullptr;
        m_factoryTextLocalePackage = nullptr;
        m_factoryTextArgumentValue = nullptr;
        m_factoryTextArgumentId = nullptr;
        m_factoryTextArgumentContext = nullptr;
    }
    //////////////////////////////////////////////////////////////////////////
    class TextService::TextManagerLoadSaxCallback
    {
    public:
        TextManagerLoadSaxCallback( TextService * _textManager, const ContentInterfacePtr & _content, const DocumentInterfacePtr & _doc )
            : m_textService( _textManager )
            , m_content( _content )
            , m_successful( true )
#if defined(MENGINE_DOCUMENT_ENABLE)
            , m_doc( _doc )
#endif
        {
            MENGINE_UNUSED( _doc );
        }

        ~TextManagerLoadSaxCallback()
        {
        }

    protected:
        void operator = ( const TextManagerLoadSaxCallback & ) = delete;

    public:
        void parse( const xmlsax_char_t * _node, uint32_t _count, const xmlsax_char_t ** const _keys, const xmlsax_char_t ** const _values )
        {
            if( StdString::strcmp( _node, "Text" ) != 0 )
            {
                return;
            }

            String repairedText;
            size_t textSize = 0;

            ConstString textKey;
            ConstString fontName;

            TextEntryDesc desc;

            desc.params = EFP_NONE;

            bool isOverride = false;
            bool isEmpty = false;

            for( uint32_t i = 0; i != _count; ++i )
            {
                const xmlsax_char_t * str_key = _keys[i];
                const xmlsax_char_t * str_value = _values[i];

                if( StdString::strcmp( str_key, "Key" ) == 0 )
                {
                    textKey = Helper::stringizeString( str_value );
                }
                else if( StdString::strcmp( str_key, "Value" ) == 0 )
                {
                    size_t str_value_size = StdString::strlen( str_value );

                    const xmlsax_char_t * str_value_end = str_value + str_value_size;

                    const xmlsax_char_t * str_value_invalid_utf8;
                    if( Helper::utf8Validate( str_value, str_value_end, &str_value_invalid_utf8 ) == false )
                    {
                        LOGGER_ASSERTION( "'%s' invalid read text key '%s' value |%s| invalid utf8 char |%s|"
                            , Helper::getContentFullPath( m_content ).c_str()
                            , textKey.c_str()
                            , str_value
                            , str_value_invalid_utf8
                        );

                        if( Helper::utf8ReplaceInvalid( str_value, str_value_end, &repairedText ) == false )
                        {
                            LOGGER_ERROR( "text file '%s' invalid replacement size for text '%s'"
                                , Helper::getContentFullPath( m_content ).c_str()
                                , textKey.c_str()
                            );

                            this->setError();

                            return;
                        }

                        LOGGER_ASSERTION( "replace to |%s|"
                            , repairedText.c_str()
                        );

                        textSize = repairedText.size();
                        desc.text = repairedText.c_str();
                    }
                    else
                    {
                        textSize = str_value_size;
                        desc.text = str_value;
                    }

                    desc.size = textSize;
                }
                else if( StdString::strcmp( str_key, "Font" ) == 0 )
                {
                    fontName = Helper::stringizeString( str_value );

                    desc.params |= EFP_FONT;
                }
                else if( StdString::strcmp( str_key, "CharOffset" ) == 0 )
                {
                    float value = 0.f;
                    if( Helper::stringalized( str_value, &value ) == false )
                    {
                        LOGGER_ERROR( "text file '%s' invalid read for text '%s' tag [CharOffset] '%s'"
                            , Helper::getContentFullPath( m_content ).c_str()
                            , textKey.c_str()
                            , str_value
                        );

                        this->setError();
                    }

                    desc.charOffset = value;

                    desc.params |= EFP_CHAR_OFFSET;
                }
                else if( StdString::strcmp( str_key, "LineOffset" ) == 0 )
                {
                    float value = 0.f;
                    if( Helper::stringalized( str_value, &value ) == false )
                    {
                        LOGGER_ERROR( "text file '%s' invalid read for text '%s' tag [LineOffset] '%s'"
                            , Helper::getContentFullPath( m_content ).c_str()
                            , textKey.c_str()
                            , str_value
                        );

                        this->setError();
                    }

                    desc.lineOffset = value;

                    desc.params |= EFP_LINE_OFFSET;
                }
                else if( StdString::strcmp( str_key, "Color" ) == 0 )
                {
                    float r = 1.f;
                    float g = 1.f;
                    float b = 1.f;
                    float a = 1.f;
                    if( MENGINE_SSCANF( str_value, "%g %g %g %g", &r, &g, &b, &a ) != 4 )
                    {
                        LOGGER_ERROR( "text file '%s' invalid read for text '%s' tag [Color] '%s'"
                            , Helper::getContentFullPath( m_content ).c_str()
                            , textKey.c_str()
                            , str_value
                        );

                        this->setError();
                    }

                    desc.colorFont.setRGBA( r, g, b, a );

                    desc.params |= EFP_COLOR_FONT;
                }
                else if( StdString::strcmp( str_key, "MaxLength" ) == 0 )
                {
                    float value = 0.f;
                    if( Helper::stringalized( str_value, &value ) == false )
                    {
                        LOGGER_ERROR( "text file '%s' invalid read for text '%s' tag [MaxLength] '%s'"
                            , Helper::getContentFullPath( m_content ).c_str()
                            , textKey.c_str()
                            , str_value
                        );

                        this->setError();
                    }

                    desc.maxLength = value;

                    desc.params |= EFP_MAX_LENGTH;
                }
                else if( StdString::strcmp( str_key, "MaxHeight" ) == 0 )
                {
                    float value = 0.f;
                    if( Helper::stringalized( str_value, &value ) == false )
                    {
                        LOGGER_ERROR( "text file '%s' invalid read for text '%s' tag [MaxHeight] '%s'"
                            , Helper::getContentFullPath( m_content ).c_str()
                            , textKey.c_str()
                            , str_value
                        );

                        this->setError();
                    }

                    desc.maxHeight = value;

                    desc.params |= EFP_MAX_HEIGHT;
                }
                else if( StdString::strcmp( str_key, "Override" ) == 0 )
                {
                    uint32_t value = 0;
                    if( Helper::stringalized( str_value, &value ) == false )
                    {
                        LOGGER_ERROR( "text file '%s' invalid read for text '%s' tag [Override] '%s'"
                            , Helper::getContentFullPath( m_content ).c_str()
                            , textKey.c_str()
                            , str_value
                        );

                        this->setError();
                    }

                    isOverride = (value != 0);
                }
                else if( StdString::strcmp( str_key, "VerticalAlign" ) == 0 )
                {
                    if( StdString::strcmp( str_value, "Bottom" ) == 0 )
                    {
                        desc.verticalAlign = ETFVA_BOTTOM;

                        desc.params |= EFP_VERTICAL_ALIGN;
                    }
                    else if( StdString::strcmp( str_value, "Center" ) == 0 )
                    {
                        desc.verticalAlign = ETFVA_CENTER;

                        desc.params |= EFP_VERTICAL_ALIGN;
                    }
                    else if( StdString::strcmp( str_value, "Top" ) == 0 )
                    {
                        desc.verticalAlign = ETFVA_TOP;

                        desc.params |= EFP_VERTICAL_ALIGN;
                    }
                    else
                    {
                        LOGGER_ERROR( "text file '%s' invalid read for text '%s' VerticalAlign '%s' [Bottom, Center, Top]"
                            , Helper::getContentFullPath( m_content ).c_str()
                            , textKey.c_str()
                            , str_value
                        );

                        this->setError();
                    }
                }
                else if( StdString::strcmp( str_key, "HorizontAlign" ) == 0 )
                {
                    if( StdString::strcmp( str_value, "Left" ) == 0 )
                    {
                        desc.horizontAlign = ETFHA_LEFT;

                        desc.params |= EFP_HORIZONTAL_ALIGN;
                    }
                    else if( StdString::strcmp( str_value, "Center" ) == 0 )
                    {
                        desc.horizontAlign = ETFHA_CENTER;

                        desc.params |= EFP_HORIZONTAL_ALIGN;
                    }
                    else if( StdString::strcmp( str_value, "Right" ) == 0 )
                    {
                        desc.horizontAlign = ETFHA_RIGHT;

                        desc.params |= EFP_HORIZONTAL_ALIGN;
                    }
                    else
                    {
                        LOGGER_ERROR( "text file '%s' invalid read for text '%s' VerticalAlign '%s' [Left, Center, Right]"
                            , Helper::getContentFullPath( m_content ).c_str()
                            , textKey.c_str()
                            , str_value
                        );

                        this->setError();
                    }
                }
                else if( StdString::strcmp( str_key, "CharScale" ) == 0 )
                {
                    float value = 0.f;
                    if( Helper::stringalized( str_value, &value ) == false )
                    {
                        LOGGER_ERROR( "text file '%s' invalid read for text '%s' tag [CharScale] '%s'"
                            , Helper::getContentFullPath( m_content ).c_str()
                            , textKey.c_str()
                            , str_value
                        );

                        this->setError();
                    }

                    desc.charScale = value;

                    desc.params |= EFP_CHAR_SCALE;
                }
                else if( StdString::strcmp( str_key, "AutoScale" ) == 0 )
                {
                    uint32_t value = 0;
                    if( Helper::stringalized( str_value, &value ) == false )
                    {
                        LOGGER_ERROR( "text file '%s' invalid read for text '%s' tag [AutoScale] '%s'"
                            , Helper::getContentFullPath( m_content ).c_str()
                            , textKey.c_str()
                            , str_value
                        );

                        this->setError();
                    }

                    desc.autoScale = (value != 0);

                    desc.params |= EFP_CHAR_SCALE;
                }
                else if( StdString::strcmp( str_key, "Justify" ) == 0 )
                {
                    uint32_t value = 0;
                    if( Helper::stringalized( str_value, &value ) == false )
                    {
                        LOGGER_ERROR( "text file '%s' invalid read for text '%s' tag [Justify] '%s'"
                            , Helper::getContentFullPath( m_content ).c_str()
                            , textKey.c_str()
                            , str_value
                        );

                        this->setError();
                    }

                    desc.justify = (value != 0);

                    desc.params |= EFP_JUSTIFY;
                }
                else if( StdString::strcmp( str_key, "Empty" ) == 0 )
                {
                    uint32_t value = 0;
                    if( Helper::stringalized( str_value, &value ) == false )
                    {
                        LOGGER_ERROR( "text file '%s' invalid read for text '%s' tag [Empty] '%s'"
                            , Helper::getContentFullPath( m_content ).c_str()
                            , textKey.c_str()
                            , str_value
                        );

                        this->setError();
                    }

                    isEmpty = (value != 0);
                }
                else
                {
                    LOGGER_ERROR( "text file '%s' invalid tag '%s' for text '%s'"
                        , Helper::getContentFullPath( m_content ).c_str()
                        , str_key
                        , textKey.c_str()
                    );

                    this->setError();
                }
            }

            if( textSize == 0 && isEmpty == false )
            {
                LOGGER_ERROR( "text file '%s' invalid text key '%s' value is empty"
                    , Helper::getContentFullPath( m_content ).c_str()
                    , textKey.c_str()
                );

                this->setError();
            }

            FontInterfacePtr font;

            if( fontName.empty() == false )
            {
                if( FONT_SERVICE()
                    ->existFont( fontName, &font ) == false )
                {
                    LOGGER_ERROR( "text key '%s' not found font '%s'"
                        , textKey.c_str()
                        , fontName.c_str()
                    );

                    this->setError();
                }

                desc.font = font;

                desc.params |= EFP_FONT;
            }

            bool isDublicate = false;

            Tags tags;
            if( m_textService->addTextEntry( textKey, desc, isOverride, &isDublicate, MENGINE_DOCUMENT_VALUE( m_doc, nullptr ) ) == false )
            {
                LOGGER_ERROR( "text file '%s' invalid add text key '%s'"
                    , Helper::getContentFullPath( m_content ).c_str()
                    , textKey.c_str()
                );

                if( isDublicate == false )
                {
                    this->setError();
                }
            }
        }

    public:
        void setError()
        {
            m_successful = false;
        }

        bool isSuccessful() const
        {
            return m_successful;
        }

    protected:
        TextService * m_textService;

        const ContentInterfacePtr & m_content;

        bool m_successful;

#if defined(MENGINE_DOCUMENT_ENABLE)
        DocumentInterfacePtr m_doc;
#endif
    };
    //////////////////////////////////////////////////////////////////////////
    bool TextService::loadTextEntry( const VectorConstString & _locales, const ContentInterfacePtr & _content, const DocumentInterfacePtr & _doc )
    {
        TextLocalePackagePtr package = m_factoryTextLocalePackage->createObject( _doc );

        if( package->initialize( _locales, _content ) == false )
        {
            LOGGER_ERROR( "text file '%s' invalid initialize text locale package"
                , Helper::getContentFullPath( _content ).c_str()
            );

            return false;
        }

        m_packages.emplace_back( package );

        MemoryInterfacePtr xml_memory = package->getXmlBuffer();

        Char * xml_buff = xml_memory->getBuffer();

        TextManagerLoadSaxCallback tmsc( this, _content, _doc );

        xmlsax_callbacks_t callbacks;
        callbacks.begin_node = []( const xmlsax_char_t *, void * )
        {};
        callbacks.end_node = []( const xmlsax_char_t *, void * )
        {};

        callbacks.node_attributes = []( const xmlsax_char_t * _node, uint32_t _count, const xmlsax_char_t ** const _key, const xmlsax_char_t ** const _value, void * _userdata )
        {
            MENGINE_UNUSED( _userdata );

            TextManagerLoadSaxCallback * callback = (TextManagerLoadSaxCallback *)_userdata;

            callback->parse( _node, _count, _key, _value );
        };

        if( xmlsax_parse( xml_buff, &callbacks, &tmsc ) == false )
        {
            LOGGER_ERROR( "text file '%s' invalid parse text locale package"
                , Helper::getContentFullPath( _content ).c_str()
            );

            return false;
        }

        if( tmsc.isSuccessful() == false )
        {
            LOGGER_ERROR( "text file '%s' invalid load text entry"
                , Helper::getContentFullPath( _content ).c_str()
            );

            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool TextService::unloadTextEntry( const VectorConstString & _locales, const ContentInterfacePtr & _content )
    {
        TextLocalePackagePtr package = m_factoryTextLocalePackage->createObject( MENGINE_DOCUMENT_FACTORABLE );
        
        if( package->initialize( _locales, _content ) == false )
        {
            return false;
        }

        MemoryInterfacePtr xml_memory = package->getXmlBuffer();

        Char * xml_buff = xml_memory->getBuffer();

        xmlsax_callbacks_t callbacks;
        callbacks.begin_node = []( const xmlsax_char_t *, void * )
        {};
        callbacks.end_node = []( const xmlsax_char_t *, void * )
        {};

        callbacks.node_attributes = []( const xmlsax_char_t * _node, uint32_t _count, const xmlsax_char_t ** const _keys, const xmlsax_char_t ** const _values, void * _userdata )
        {
            TextService * textService = (TextService *)(_userdata);

            if( StdString::strcmp( _node, "Text" ) != 0 )
            {
                return;
            }

            ConstString text_key;

            for( uint32_t i = 0; i != _count; ++i )
            {
                const xmlsax_char_t * str_key = _keys[i];
                const xmlsax_char_t * str_value = _values[i];

                if( StdString::strcmp( str_key, "Key" ) == 0 )
                {
                    text_key = Helper::stringizeString( str_value );
                }
            }

            if( text_key.empty() == true )
            {
                return;
            }

            textService->removeTextEntry( text_key );
        };

        if( xmlsax_parse( xml_buff, &callbacks, this ) == false )
        {
            return false;
        }

        const FileGroupInterfacePtr & fileGroup = _content->getFileGroup();

        StdAlgorithm::erase_if( m_packages, [fileGroup]( const TextLocalePackagePtr & _pack )
        {
            const ContentInterfacePtr & packContent = _pack->getContent();

            if( packContent->getFileGroup() != fileGroup )
            {
                return false;
            }

            _pack->finalize();

            return true;
        } );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    TextEntryInterfacePtr TextService::createTextEntry( const ConstString & _key, const TextEntryDesc & _desc, const DocumentInterfacePtr & _doc )
    {
        TextEntryPtr textEntry = m_factoryTextEntry->createObject( _doc );

        MENGINE_ASSERTION_MEMORY_PANIC( textEntry, "invalid create text entry" );

        if( textEntry->initialize( _key, _desc ) == false )
        {
            LOGGER_ERROR( "invalid initialize text id '%s'"
                , _key.c_str()
            );

            return nullptr;
        }

        return textEntry;
    }
    //////////////////////////////////////////////////////////////////////////
    bool TextService::addTextEntry( const ConstString & _key, const TextEntryDesc & _desc, bool _isOverride, bool * const _isDublicate, const DocumentInterfacePtr & _doc )
    {
        if( _isDublicate != nullptr )
        {
            *_isDublicate = false;
        }

        const TextEntryPtr & textEntry_has = m_texts.find( _key );

        if( textEntry_has != nullptr )
        {
            if( _isDublicate != nullptr )
            {
                *_isDublicate = true;
            }

            if( _isOverride == false )
            {
                const String & text = textEntry_has->getValue();

                LOGGER_ERROR( "duplicate key found '%s' with text: %s"
                    , _key.c_str()
                    , text.c_str()
                );

                return false;
            }

            if( textEntry_has->initialize( _key, _desc ) == false )
            {
                LOGGER_ERROR( "invalid initialize text id '%s'"
                    , _key.c_str()
                );

                return false;
            }

            return true;
        }

        TextEntryInterfacePtr textEntry = this->createTextEntry( _key, _desc, _doc );

        MENGINE_ASSERTION_MEMORY_PANIC( textEntry, "invalid create text entry" );

        m_texts.emplace( _key, textEntry );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool TextService::removeTextEntry( const ConstString & _key )
    {
        TextEntryPtr entry = m_texts.erase( _key );

        if( entry == nullptr )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void TextService::removeTextEntries( const Tags & _tag )
    {
        for( const HashtableTextEntry::value_type & value : m_texts )
        {
            const TextEntryPtr & text = value.element;

            const Tags & tags = text->getTags();

            if( tags.hasTags( _tag ) == false )
            {
                continue;
            }

            m_texts.erase( value.key );
        }
    }
    //////////////////////////////////////////////////////////////////////////
    TextArgumentInterfacePtr TextService::createTextArgumentValue( const String & _value, const DocumentInterfacePtr & _doc )
    {
        TextArgumentValuePtr argument = m_factoryTextArgumentValue->createObject( _doc );

        MENGINE_ASSERTION_MEMORY_PANIC( argument, "invalid create text argument" );

        argument->setValue( _value );

        return argument;
    }
    //////////////////////////////////////////////////////////////////////////
    TextArgumentInterfacePtr TextService::createTextArgumentId( const ConstString & _textId, const DocumentInterfacePtr & _doc )
    {
        TextArgumentIdPtr argument = m_factoryTextArgumentId->createObject( _doc );

        MENGINE_ASSERTION_MEMORY_PANIC( argument, "invalid create text argument" );

        argument->setTextId( _textId );

        return argument;
    }
    //////////////////////////////////////////////////////////////////////////
    TextArgumentInterfacePtr TextService::createTextArgumentContext( const LambdaTextArgumentContext & _context, const DocumentInterfacePtr & _doc )
    {
        TextArgumentContextPtr argument = m_factoryTextArgumentContext->createObject( _doc );

        MENGINE_ASSERTION_MEMORY_PANIC( argument, "invalid create text argument" );

        argument->setContext( _context );

        return argument;
    }
    //////////////////////////////////////////////////////////////////////////
    bool TextService::hasTextEntry( const ConstString & _textId, TextEntryInterfacePtr * const _entry ) const
    {
        const TextEntryInterfacePtr & textEntry = m_texts.find( _textId );

        if( textEntry == nullptr )
        {
            return false;
        }

        if( _entry != nullptr )
        {
            *_entry = textEntry;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    const TextEntryInterfacePtr & TextService::getTextEntry( const ConstString & _key ) const
    {
        const TextEntryInterfacePtr & textEntry = m_texts.find( _key );

        if( textEntry == nullptr )
        {
            LOGGER_ERROR( "not found text id '%s'"
                , _key.c_str()
            );

            return TextEntryInterfacePtr::none();
        }

        return textEntry;
    }
    //////////////////////////////////////////////////////////////////////////
    void TextService::foreachTextEntry( const LambdaTextEntry & _lambda ) const
    {
        for( const HashtableTextEntry::value_type & value : m_texts )
        {
            const TextEntryInterfacePtr & textEntry = value.element;

            _lambda( textEntry );
        }
    }
    //////////////////////////////////////////////////////////////////////////
    bool TextService::foreachTextFontChunk( const U32String & _text, const FontInterfacePtr & _baseFont, const LambdaTextFontChunk & _lambda ) const
    {
        const Char32 fontTagBegin[] = U"{{font=";
        const Char32 fontNameEnd[] = U"}}";
        const Char32 fontTagEnd[] = U"{{font}}";
        constexpr size_t fontNameCapacity = 256;

        const Char32 * text = _text.data();
        size_t textSize = _text.size();

        size_t offset = 0;

        while( offset != textSize )
        {
            size_t tagBegin = _text.find( fontTagBegin, offset );

            if( tagBegin == U32String::npos )
            {
                break;
            }

            if( tagBegin != offset )
            {
                const Char32 * chunk = text + offset;
                size_t chunkSize = tagBegin - offset;

                if( _lambda( _baseFont, chunk, chunkSize ) == false )
                {
                    return false;
                }
            }

            size_t nameBegin = tagBegin + MENGINE_STATIC_STRING_LENGTH( fontTagBegin );
            size_t nameEnd = _text.find( fontNameEnd, nameBegin );

            if( nameEnd == U32String::npos )
            {
                LOGGER_ERROR( "unterminated font tag at offset %zu"
                    , tagBegin
                );

                return false;
            }

            size_t nameSize = nameEnd - nameBegin;

            MENGINE_ASSERTION_FATAL( nameSize <= fontNameCapacity, "text font name length %zu exceeds %zu characters"
                , nameSize
                , fontNameCapacity
            );

            size_t chunkBegin = nameEnd + MENGINE_STATIC_STRING_LENGTH( fontNameEnd );
            size_t chunkEnd = _text.find( fontTagEnd, chunkBegin );

            if( chunkEnd == U32String::npos )
            {
                LOGGER_ERROR( "missing closing font tag at offset %zu"
                    , tagBegin
                );

                return false;
            }

            if( chunkBegin != chunkEnd )
            {
                Char fontName[fontNameCapacity + 1] = {'\0'};

                for( size_t index = 0; index != nameSize; ++index )
                {
                    fontName[index] = (Char)text[nameBegin + index];
                }

                ConstString name = Helper::stringizeString( fontName );

                FontInterfacePtr font;
                if( FONT_SERVICE()
                    ->existFont( name, &font ) == false )
                {
                    LOGGER_ERROR( "text font '%s' not found"
                        , name.c_str()
                    );

                    return false;
                }

                const Char32 * chunk = text + chunkBegin;
                size_t chunkSize = chunkEnd - chunkBegin;

                if( _lambda( font, chunk, chunkSize ) == false )
                {
                    return false;
                }
            }

            offset = chunkEnd + MENGINE_STATIC_STRING_LENGTH( fontTagEnd );
        }

        if( offset != textSize )
        {
            const Char32 * chunk = text + offset;
            size_t chunkSize = textSize - offset;

            if( _lambda( _baseFont, chunk, chunkSize ) == false )
            {
                return false;
            }
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void TextService::setTextAlias( const ConstString & _environment, const ConstString & _textId, const ConstString & _key )
    {
        PairAliasKey key = StdUtility::make_pair( _environment, _textId );

        m_aliases[key] = _key;

        NOTIFICATION_NOTIFY( NOTIFICATOR_CHANGE_TEXT_ALIAS_ID, _environment, _textId );
    }
    //////////////////////////////////////////////////////////////////////////
    void TextService::removeTextAlias( const ConstString & _environment, const ConstString & _textId )
    {
        PairAliasKey key = StdUtility::make_pair( _environment, _textId );

        m_aliases.erase( key );

        NOTIFICATION_NOTIFY( NOTIFICATOR_CHANGE_TEXT_ALIAS_ID, _environment, _textId );
    }
    //////////////////////////////////////////////////////////////////////////
    bool TextService::isTextAlias( const ConstString & _textId ) const
    {
        if( _textId.empty() == true )
        {
            return false;
        }

        const Char * alias_str = _textId.c_str();

        if( alias_str[0] != '$' )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool TextService::hasTextAlias( const ConstString & _environment, const ConstString & _textId ) const
    {
        PairAliasKey key = StdUtility::make_pair( _environment, _textId );

        MapTextAliases::const_iterator it_found = m_aliases.find( key );

        if( it_found == m_aliases.end() )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    const ConstString & TextService::getTextAlias( const ConstString & _environment, const ConstString & _textId ) const
    {
        PairAliasKey key = StdUtility::make_pair( _environment, _textId );

        MapTextAliases::const_iterator it_found = m_aliases.find( key );

        if( it_found == m_aliases.end() )
        {
            MENGINE_ASSERTION_FATAL( !(_textId.empty() == false && _textId.c_str()[0] == '$'), "environment '%s' not found alias '%s'"
                , _environment.c_str()
                , _textId.c_str()
            );

            return _textId;
        }

        const ConstString & textId = it_found->second;

        return textId;
    }
    //////////////////////////////////////////////////////////////////////////
    void TextService::setTextAliasArguments( const ConstString & _environment, const ConstString & _textId, const VectorTextArguments & _arguments )
    {
        PairAliasKey key = StdUtility::make_pair( _environment, _textId );

        m_aliasesArguments.insert_or_assign( key, _arguments );

        NOTIFICATION_NOTIFY( NOTIFICATOR_CHANGE_TEXT_ALIAS_ARGUMENTS, _environment, _textId );
    }
    //////////////////////////////////////////////////////////////////////////
    bool TextService::getTextAliasArguments( const ConstString & _environment, const ConstString & _textId, VectorTextArguments * const _arguments ) const
    {
        PairAliasKey key = StdUtility::make_pair( _environment, _textId );

        MapTextAliasesArguments::const_iterator it_found = m_aliasesArguments.find( key );

        if( it_found == m_aliasesArguments.end() )
        {
            return false;
        }

        const VectorTextArguments & arguments = it_found->second;

        *_arguments = arguments;

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool TextService::hasTextAliasArguments( const ConstString & _environment, const ConstString & _textId ) const
    {
        PairAliasKey key = StdUtility::make_pair( _environment, _textId );

        MapTextAliasesArguments::const_iterator it_found = m_aliasesArguments.find( key );

        if( it_found == m_aliasesArguments.end() )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void TextService::removeTextAliasArguments( const ConstString & _environment, const ConstString & _textId )
    {
        PairAliasKey key = StdUtility::make_pair( _environment, _textId );

        m_aliasesArguments.erase( key );

        NOTIFICATION_NOTIFY( NOTIFICATOR_CHANGE_TEXT_ALIAS_ARGUMENTS, _environment, _textId );
    }
    //////////////////////////////////////////////////////////////////////////
    const VectorU32String & TextService::getLineDelims() const
    {
        return m_lineDelims;
    }
    //////////////////////////////////////////////////////////////////////////
}
