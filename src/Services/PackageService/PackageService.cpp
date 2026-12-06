#include "PackageService.h"

#include "Interface/FontServiceInterface.h"
#include "Interface/NotificationServiceInterface.h"
#include "Interface/RenderSystemInterface.h"
#include "Interface/SettingsServiceInterface.h"
#include "Interface/TextServiceInterface.h"
#include "Interface/UserdataServiceInterface.h"
#include "Interface/ApplicationInterface.h"
#include "Interface/PlatformServiceInterface.h"
#include "Interface/FileServiceInterface.h"
#include "Interface/ConfigServiceInterface.h"

#include "Kernel/Logger.h"
#include "Kernel/TagsHelper.h"
#include "Kernel/FactoryPool.h"
#include "Kernel/AssertionFactory.h"
#include "Kernel/AssertionMemoryPanic.h"
#include "Kernel/ConstStringHelper.h"
#include "Kernel/BuildMode.h"
#include "Kernel/FileGroupHelper.h"
#include "Kernel/ContentHelper.h"
#include "Kernel/OptionHelper.h"
#include "Kernel/NotificationHelper.h"
#include "Kernel/FilePathHelper.h"
#include "Kernel/ConfigHelper.h"
#include "Kernel/UnorderedConstStringSet.h"

#include "Config/StdAlgorithm.h"

//////////////////////////////////////////////////////////////////////////
SERVICE_FACTORY( PackageService, Mengine::PackageService );
//////////////////////////////////////////////////////////////////////////
namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    namespace Detail
    {
        //////////////////////////////////////////////////////////////////////////
        static void configPackageDesc( const ConfigInterfacePtr & _config, const String & _name, PackageDesc * const _pack, bool _immediately )
        {
            _config->hasValue( _name.c_str(), "Name", ConstString::none(), &_pack->name );
            _config->hasValue( _name.c_str(), "Type", STRINGIZE_STRING_LOCAL( "dir" ), &_pack->type );
            
            _pack->all_locales = false;
            _pack->language = false;

            ConstString all = STRINGIZE_STRING_LOCAL( "all" );

            ConstString locale;
            if( _config->hasValue( _name.c_str(), "Locale", ConstString::none(), &locale ) == true )
            {
                LOGGER_MESSAGE( "[Deprecated] Package '%s' use 'Locales' instead of 'Locale'"
                    , _name.c_str()
                );

                if( locale == all )
                {
                    _pack->all_locales = true;
                }

                _pack->locales.emplace_back( locale );
            }
            else
            {
                VectorConstString locales;
                _config->getValues( _name.c_str(), "Locales", &locales );

                MENGINE_ASSERTION_FATAL( locales.size() == 1 || StdAlgorithm::find( locales.begin(), locales.end(), all ) == locales.end()
                    , "invalid package '%s' setup locales: if locale contains 'all' it must not contain any other locales"
                    , _name.c_str()
                );

                if( locales.empty() == false && locales[0] == all )
                {
                    _pack->all_locales = true;
                }

                _pack->locales = std::move( locales );
            }
            
            _config->hasValue( _name.c_str(), "Platform", Tags(), &_pack->platform );
            _config->hasValue( _name.c_str(), "Tag", Tags(), &_pack->tags );
            _config->hasValue( _name.c_str(), "Category", ConstString::none(), &_pack->fileGroupName ); //deprecated
            _config->hasValue( _name.c_str(), "FileGroup", ConstString::none(), &_pack->fileGroupName );
            _config->hasValue( _name.c_str(), "Parent", ConstString::none(), &_pack->parent );
            _config->hasValue( _name.c_str(), "Description", FilePath::none(), &_pack->descriptionPath );
            _config->hasValue( _name.c_str(), "Path", FilePath::none(), &_pack->path );
            _config->hasValue( _name.c_str(), "Dev", false, &_pack->dev );
            _config->hasValue( _name.c_str(), "PreLoad", true, &_pack->preload );
            _config->hasValue( _name.c_str(), "Immediately", _immediately, &_pack->immediately );

            ConstString format;
            _config->hasValue( _name.c_str(), "Format", ConstString::none(), &format );

            if( format.empty() == true )
            {
                format = Helper::getFilePathExt( _pack->descriptionPath );
            }

            _pack->format = format;
        }
        //////////////////////////////////////////////////////////////////////////
    }
    //////////////////////////////////////////////////////////////////////////
    PackageService::PackageService()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    PackageService::~PackageService()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    const ServiceRequiredList & PackageService::requiredServices() const
    {
        static const ServiceRequiredList required = {
            SERVICE_ID( ConfigServiceInterface ),
            SERVICE_ID( NotificationServiceInterface ),
            SERVICE_ID( FileServiceInterface ),
            SERVICE_ID( FontServiceInterface ),
            SERVICE_ID( TextServiceInterface ),
            SERVICE_ID( SettingsServiceInterface ),
            SERVICE_ID( UserdataServiceInterface ),
            SERVICE_ID( RenderSystemInterface )
        };

        return required;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PackageService::_initializeService()
    {
        NOTIFICATION_ADDOBSERVERMETHOD_THIS( NOTIFICATOR_CHANGE_LOCALE, &PackageService::notifyChangeLocale_, MENGINE_DOCUMENT_FACTORABLE );

        m_factoryPackage = Helper::makeFactoryPool<Package, 8>( MENGINE_DOCUMENT_FACTORABLE );

        m_defaultLocale = CONFIG_VALUE_CONSTSTRING( "Locale", "Default", STRINGIZE_STRING_LOCAL( "en" ) );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void PackageService::_finalizeService()
    {
        NOTIFICATION_REMOVEOBSERVER_THIS( NOTIFICATOR_CHANGE_LOCALE );

        for( const PackageInterfacePtr & package : m_packages )
        {
            package->finalize();
        }

        m_packages.clear();

        MENGINE_ASSERTION_FACTORY_EMPTY( m_factoryPackage );

        m_factoryPackage = nullptr;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PackageService::loadPackages( const ContentInterfacePtr & _content, const DocumentInterfacePtr & _doc )
    {
        LOGGER_INFO( "package", "load packages... %s"
            , Helper::getContentFullPath( _content ).c_str()
        );

        ConfigInterfacePtr config = Helper::loadConfig( _content, ConstString::none(), _doc );

        MENGINE_ASSERTION_MEMORY_PANIC( config, "invalid load packages '%s'"
            , Helper::getContentFullPath( _content ).c_str()
        );

        VectorString frameworkPacksSettings;
        config->getValues( "GAME_PACKAGES", "FrameworkPack", &frameworkPacksSettings );

        for( const String & frameworkPack : frameworkPacksSettings )
        {
            LOGGER_INFO( "package", "framework package: %s"
                , frameworkPack.c_str()
            );

            if( config->hasSection( frameworkPack.c_str() ) == false )
            {
                LOGGER_ERROR( "invalid load '%s' framework package no found section for '%s'"
                    , Helper::getContentFullPath( _content ).c_str()
                    , frameworkPack.c_str()
                );

                return false;
            }

            PackageDesc pack;
            Detail::configPackageDesc( config, frameworkPack, &pack, true );

            if( this->addPackage( pack, MENGINE_DOCUMENT_MESSAGE( "framework package '%s'", frameworkPack.c_str() ) ) == false )
            {
                LOGGER_ERROR( "invalid add framework package '%s'"
                    , pack.name.c_str()
                );

                return false;
            }
        }

        VectorString mobilePacksSettings;
        config->getValues( "GAME_PACKAGES", "MobilePack", &mobilePacksSettings );

        for( const String & mobilePack : mobilePacksSettings )
        {
            LOGGER_INFO( "package", "mobile package: %s"
                , mobilePack.c_str()
            );

            if( config->hasSection( mobilePack.c_str() ) == false )
            {
                LOGGER_ERROR( "invalid load '%s' mobile package no found section for '%s'"
                    , Helper::getContentFullPath( _content ).c_str()
                    , mobilePack.c_str()
                );

                return false;
            }

            PackageDesc pack;
            Detail::configPackageDesc( config, mobilePack, &pack, true );

            if( this->addPackage( pack, MENGINE_DOCUMENT_MESSAGE( "mobile package '%s'", mobilePack.c_str() ) ) == false )
            {
                LOGGER_ERROR( "invalid add mobile package '%s'"
                    , pack.name.c_str()
                );

                return false;
            }
        }

        VectorString resourcePacksSettings;
        config->getValues( "GAME_PACKAGES", "ResourcePack", &resourcePacksSettings );

        for( const String & resourcePack : resourcePacksSettings )
        {
            LOGGER_INFO( "package", "resource package: %s"
                , resourcePack.c_str()
            );

            if( config->hasSection( resourcePack.c_str() ) == false )
            {
                LOGGER_ERROR( "invalid load '%s' resource package no found section for '%s'"
                    , Helper::getContentFullPath( _content ).c_str()
                    , resourcePack.c_str()
                );

                return false;
            }

            PackageDesc pack;
            Detail::configPackageDesc( config, resourcePack, &pack, false );

            if( this->addPackage( pack, MENGINE_DOCUMENT_MESSAGE( "resource package '%s'", resourcePack.c_str() ) ) == false )
            {
                LOGGER_ERROR( "invalid add resource package '%s'"
                    , pack.name.c_str()
                );

                return false;
            }
        }

        VectorString languagePackSettings;
        config->getValues( "GAME_PACKAGES", "LanguagePack", &languagePackSettings );

        for( const String & languagePack : languagePackSettings )
        {
            LOGGER_INFO( "package", "language package: %s"
                , languagePack.c_str()
            );

            if( config->hasSection( languagePack.c_str() ) == false )
            {
                LOGGER_ERROR( "invalid load '%s' language package no found section for '%s'"
                    , Helper::getContentFullPath( _content ).c_str()
                    , languagePack.c_str()
                );

                return false;
            }

            PackageDesc pack;
            Detail::configPackageDesc( config, languagePack, &pack, false );
            pack.language = true;

            if( this->addPackage( pack, MENGINE_DOCUMENT_MESSAGE( "language package '%s'", languagePack.c_str() ) ) == false )
            {
                LOGGER_ERROR( "invalid add language package '%s'"
                    , pack.name.c_str()
                );

                return false;
            }
        }

        NOTIFICATION_NOTIFY( NOTIFICATOR_PACKAGES_LOAD );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void PackageService::unloadPackages()
    {
        for( const PackageInterfacePtr & package : m_packages )
        {
            if( package->isEnable() == true )
            {
                package->disable();
            }

            package->finalize();
        }

        m_packages.clear();
    }
    //////////////////////////////////////////////////////////////////////////
    bool PackageService::hasPackage( const ConstString & _name ) const
    {
        for( const PackageInterfacePtr & package : m_packages )
        {
            const PackageDesc & desc = package->getPackageDesc();

            if( desc.name != _name )
            {
                continue;
            }

            return true;
        }

        return false;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PackageService::addPackage( const PackageDesc & _desc, const DocumentInterfacePtr & _doc )
    {
        bool developmentMode = Helper::isDevelopmentMode();

        if( developmentMode == false && _desc.dev == true )
        {
            return true;
        }

        FileGroupInterfacePtr baseFileGroup;
        if( FILE_SERVICE()
            ->hasFileGroup( _desc.fileGroupName, &baseFileGroup ) == false )
        {
            LOGGER_ERROR( "invalid found file group '%s'"
                , _desc.fileGroupName.c_str()
            );

            return false;
        }

        PackagePtr package = m_factoryPackage->createObject( _doc );

        if( package->initialize( baseFileGroup, _desc ) == false )
        {
            LOGGER_ERROR( "invalid initialize package '%s' path '%s'"
                , _desc.name.c_str()
                , _desc.path.c_str()
            );

            return false;
        }

        if( _desc.parent.empty() == false )
        {
            const PackageInterfacePtr & parent_package = this->getPackage( _desc.parent );

            package->setParent( parent_package );
        }

        const Tags & platformTags = PLATFORM_SERVICE()
            ->getPlatformTags();

        const PackageDesc & desc = package->getPackageDesc();

        const Tags & packageTags = desc.platform;
        
        if( packageTags.empty() == true || platformTags.hasTags( packageTags ) )
        {
            if( package->load( _doc ) == false )
            {
                LOGGER_ERROR( "invalid load package '%s' path '%s'"
                    , package->getPackageDesc().name.c_str()
                    , package->getPackageDesc().path.c_str()
                );

                package->finalize();

                return false;
            }
        }

        m_packages.emplace_back( package );

        if( _desc.immediately == true )
        {
            if( packageTags.empty() == true || platformTags.hasTags( packageTags ) )
            {            
                if( package->enable() == false )
                {
                    return false;
                }
            }
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PackageService::removePackage( const ConstString & _name )
    {
        for( VectorPackages::const_iterator
            it = m_packages.begin(),
            it_end = m_packages.end();
            it != it_end;
            ++it )
        {
            const PackageInterfacePtr & package = *it;

            const PackageDesc & desc = package->getPackageDesc();

            if( desc.name != _name )
            {
                continue;
            }

            package->disable();

            package->finalize();

            m_packages.erase( it );

            return true;
        }

        return false;
    }
    //////////////////////////////////////////////////////////////////////////
    const PackageInterfacePtr & PackageService::getPackage( const ConstString & _name ) const
    {
        for( const PackageInterfacePtr & package : m_packages )
        {
            const PackageDesc & desc = package->getPackageDesc();

            if( desc.name != _name )
            {
                continue;
            }

            return package;
        }

        return PackageInterfacePtr::none();
    }
    //////////////////////////////////////////////////////////////////////////
    bool PackageService::existLocalePackage( const ConstString & _locale, const Tags & _platformTags ) const
    {
        for( const PackageInterfacePtr & package : m_packages )
        {
            const PackageDesc & desc = package->getPackageDesc();

            if( _platformTags.hasTags( desc.platform ) == false )
            {
                continue;
            }

            if( _locale.empty() == true )
            {
                return true;
            }

            if( desc.locales.empty() == true )
            {
                continue;
            }

            if( StdAlgorithm::find( desc.locales.begin(), desc.locales.end(), _locale ) == desc.locales.end() )
            {
                continue;
            }

            return true;
        }

        return false;
    }
    //////////////////////////////////////////////////////////////////////////
    void PackageService::foreachPackages( const LambdaPackage & _lambda ) const
    {
        for( const PackageInterfacePtr & package : m_packages )
        {
            _lambda( package );
        }
    }
    //////////////////////////////////////////////////////////////////////////
    void PackageService::getLocales( const Tags & _platformTags, VectorConstString * const _locales ) const
    {
        UnorderedConstStringSet localesSet;

        localesSet.insert( m_defaultLocale );

        for( const PackageInterfacePtr & package : m_packages )
        {
            const PackageDesc & desc = package->getPackageDesc();

            if( _platformTags.hasTags( desc.platform ) == false )
            {
                continue;
            }

            if( desc.all_locales == true )
            {
                continue;
            }

            if( desc.locales.empty() == true )
            {
                continue;
            }

            localesSet.insert( desc.locales.begin(), desc.locales.end() );
        }

        *_locales = {localesSet.begin(), localesSet.end()};
    }
    //////////////////////////////////////////////////////////////////////////
    ConstString PackageService::getCanonicalLocale( const ConstString & _locale, const Tags & _platformTags ) const
    {
        ConstString canonicalLocale;

        for( const PackageInterfacePtr & package : m_packages )
        {
            const PackageDesc & desc = package->getPackageDesc();

            if( desc.language == false )
            {
                continue;
            }

            if( desc.locales.size() < 2 )
            {
                continue;
            }

            if( _platformTags.hasTags( desc.platform ) == false )
            {
                continue;
            }

            if( StdAlgorithm::find( desc.locales.begin(), desc.locales.end(), _locale ) == desc.locales.end() )
            {
                continue;
            }

            const ConstString & primaryLocale = desc.locales.front();

            if( canonicalLocale.empty() == false && canonicalLocale != primaryLocale )
            {
                return _locale;
            }

            canonicalLocale = primaryLocale;
        }

        if( canonicalLocale.empty() == true )
        {
            return _locale;
        }

        return canonicalLocale;
    }
    //////////////////////////////////////////////////////////////////////////
    const ConstString & PackageService::getDefaultLocale() const
    {
        return m_defaultLocale;
    }
    //////////////////////////////////////////////////////////////////////////
    void PackageService::loadAllLocalePacksByName_( const Tags & _platformTags, VectorPackages * const _packs ) const
    {
        for( const PackageInterfacePtr & package : m_packages )
        {
            const PackageDesc & desc = package->getPackageDesc();

            if( _platformTags.hasTags( desc.platform ) == false )
            {
                continue;
            }

            if( desc.all_locales == false )
            {
                continue;
            }

            _packs->emplace_back( package );
        }
    }
    //////////////////////////////////////////////////////////////////////////
    bool PackageService::loadLocalePacksByName_( const ConstString & _locale, const Tags & _platformTags, VectorPackages * const _packs ) const
    {
        bool hasLocale = false;

        for( const PackageInterfacePtr & package : m_packages )
        {
            const PackageDesc & desc = package->getPackageDesc();

            if( _platformTags.hasTags( desc.platform ) == false )
            {
                continue;
            }

            if( StdAlgorithm::find( desc.locales.begin(), desc.locales.end(), _locale ) == desc.locales.end() )
            {
                continue;
            }

            _packs->emplace_back( package );

            hasLocale = true;
        }

        return hasLocale;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PackageService::enablePackages( const ConstString & _locale, const Tags & _platformTags )
    {
        LOGGER_INFO( "package", "enable packages..." );

        VectorPackages packages;

        for( const PackageInterfacePtr & package : m_packages )
        {
            const PackageDesc & desc = package->getPackageDesc();

            if( _platformTags.hasTags( desc.platform ) == false )
            {
                continue;
            }

            if( desc.locales.empty() == false )
            {
                continue;
            }

            packages.emplace_back( package );
        }

        this->loadLocalePacksByName_( STRINGIZE_STRING_LOCAL( "all" ), _platformTags, &packages );

        if( this->loadLocalePacksByName_( _locale, _platformTags, &packages ) == false )
        {
            LOGGER_MESSAGE( "not set locale '%s' platform '%s' pack"
                , _locale.c_str()
                , Helper::tagsToString( _platformTags ).c_str()
            );

            if( _locale != m_defaultLocale )
            {
                LOGGER_MESSAGE( "try set default locale '%s' platform '%s' pack"
                    , m_defaultLocale.c_str()
                    , Helper::tagsToString( _platformTags ).c_str()
                );

                if( this->loadLocalePacksByName_( m_defaultLocale, _platformTags, &packages ) == false )
                {
                    LOGGER_MESSAGE( "not found default locale '%s' platform '%s' pack"
                        , m_defaultLocale.c_str()
                        , Helper::tagsToString( _platformTags ).c_str()
                    );
                }
            }
        }

        for( const PackageInterfacePtr & package : packages )
        {
            const PackageDesc & desc = package->getPackageDesc();

            if( desc.preload == false )
            {
                continue;
            }

            if( package->isEnable() == true )
            {
                continue;
            }

            if( package->enable() == false )
            {
                LOGGER_ERROR( "invalid enable package '%s'"
                    , package->getPackageDesc().name.c_str()
                );

                return false;
            }
        }

        if( NOTIFICATION_NOTIFY( NOTIFICATOR_ENABLE_PACKAGES, _locale, _platformTags ) == false )
        {
            LOGGER_ERROR( "[resources validation is invalid]" );

            bool OPTION_noresourcecheckcritical = HAS_OPTION( "noresourcecheckcritical" );

            if( OPTION_noresourcecheckcritical == false )
            {
                LOGGER_FATAL( "please fix resources and restart application!" );

                return false;
            }
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PackageService::enableLocalePackages( const ConstString & _locale, const Tags & _platformTag )
    {
        VectorPackages packages;

        for( const PackageInterfacePtr & package : m_packages )
        {
            const PackageDesc & desc = package->getPackageDesc();

            if( _platformTag.hasTags( desc.platform ) == false )
            {
                continue;
            }

            if( desc.all_locales == false )
            {
                if( StdAlgorithm::find( desc.locales.begin(), desc.locales.end(), _locale ) == desc.locales.end() )
                {
                    continue;
                }
            }

            packages.emplace_back( package );
        }

        for( const PackageInterfacePtr & package : packages )
        {
            if( package->enable() == false )
            {
                LOGGER_ERROR( "invalid enable package '%s'"
                    , package->getPackageDesc().name.c_str()
                );

                return false;
            }
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PackageService::disableLocalePackages( const ConstString & _locale, const Tags & _platformTag )
    {
        VectorPackages packages;

        for( VectorPackages::const_reverse_iterator it = m_packages.rbegin(); it != m_packages.rend(); ++it )
        {
            const PackageInterfacePtr & package = *it;

            const PackageDesc & desc = package->getPackageDesc();

            if( _platformTag.hasTags( desc.platform ) == false )
            {
                continue;
            }

            if( desc.all_locales == false )
            {
                if( StdAlgorithm::find( desc.locales.begin(), desc.locales.end(), _locale ) == desc.locales.end() )
                {
                    continue;
                }
            }

            packages.emplace_back( package );
        }

        for( const PackageInterfacePtr & package : packages )
        {
            if( package->disable() == false )
            {
                LOGGER_ERROR( "invalid disable package '%s'"
                    , package->getPackageDesc().name.c_str()
                );

                return false;
            }
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PackageService::disableAllLocalesPackages( const Tags & _platformTag )
    {
        VectorPackages packages;

        for( VectorPackages::const_reverse_iterator it = m_packages.rbegin(); it != m_packages.rend(); ++it )
        {
            const PackageInterfacePtr & package = *it;

            if( package->isEnable() == false )
            {
                continue;
            }

            const PackageDesc & desc = package->getPackageDesc();

            if( _platformTag.hasTags( desc.platform ) == false )
            {
                continue;
            }

            if( desc.locales.empty() == true )
            {
                continue;
            }

            packages.emplace_back( package );
        }

        for( const PackageInterfacePtr & package : packages )
        {
            if( package->disable() == false )
            {
                LOGGER_ERROR( "invalid disable package '%s'"
                    , package->getPackageDesc().name.c_str()
                );

                return false;
            }
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void PackageService::notifyChangeLocale_( const ConstString & _prevLocale, const ConstString & _currentlocale )
    {
        MENGINE_UNUSED( _prevLocale );
        MENGINE_UNUSED( _currentlocale );

        LOGGER_INFO( "package", "begin change locale '%s' -> '%s'"
            , _prevLocale.c_str()
            , _currentlocale.c_str()
        );

        const Tags & platformTags = PLATFORM_SERVICE()
            ->getPlatformTags();

        if( this->disableAllLocalesPackages( platformTags ) == false )
        {
            LOGGER_ERROR( "invalid disable all locale package [platform: %s]"

                , Helper::tagsToString( platformTags ).c_str()
            );

            return;
        }

        if( this->enableLocalePackages( _currentlocale, platformTags ) == false )
        {
            LOGGER_ERROR( "invalid enable locale package '%s' platform '%s'"
                , _currentlocale.c_str()
                , Helper::tagsToString( platformTags ).c_str()
            );

            return;
        }

        LOGGER_INFO( "package", "end change locale '%s' -> '%s'"
            , _prevLocale.c_str()
            , _currentlocale.c_str()
        );
    }
    //////////////////////////////////////////////////////////////////////////
}
