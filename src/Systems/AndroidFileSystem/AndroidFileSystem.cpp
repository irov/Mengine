#include "AndroidFileSystem.h"

#include "Interface/VocabularyServiceInterface.h"

#include "AndroidFileGroupDirectory.h"
#include "AndroidAssetGroupDirectory.h"

#include "Environment/Android/AndroidAssetServiceInterface.h"

#include "Kernel/FactoryHelper.h"
#include "Kernel/FactoryDefault.h"
#include "Kernel/FilePathHelper.h"
#include "Kernel/VocabularyHelper.h"
#include "Kernel/PathHelper.h"
#include "Kernel/Logger.h"

#include "Config/Path.h"
#include "Config/StdErrno.h"
#include "Config/StdString.h"

#include <sys/stat.h>
#include <dlfcn.h>

//////////////////////////////////////////////////////////////////////////
SERVICE_FACTORY( FileSystem, Mengine::AndroidFileSystem );
//////////////////////////////////////////////////////////////////////////
namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    namespace Detail
    {
        //////////////////////////////////////////////////////////////////////////
        static bool isDirectoryFullpath( const Char * _fullpath )
        {
            struct stat sb;
            if( ::stat( _fullpath, &sb ) != 0 )
            {
                return false;
            }

            if( (sb.st_mode & S_IFMT) != S_IFDIR )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool createDirectoryFullpath( const Char * _fullpath )
        {
            if( ::mkdir( _fullpath, S_IRWXU ) == 0 )
            {
                return true;
            }

            int error = errno;

            if( error == EEXIST )
            {
                if( Detail::isDirectoryFullpath( _fullpath ) == true )
                {
                    return true;
                }
            }

            LOGGER_ERROR( "failed to create directory '%s' error: %d (%s)"
                , _fullpath
                , error
                , StdString::strerror( error )
            );

            return false;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool isFileFullpath( const Char * _fullpath )
        {
            struct stat sb;
            int err = ::stat( _fullpath, &sb );

            if( err != 0 )
            {
                return false;
            }

            if( (sb.st_mode & S_IFMT) == S_IFDIR )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
    }
    //////////////////////////////////////////////////////////////////////////
    AndroidFileSystem::AndroidFileSystem()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    AndroidFileSystem::~AndroidFileSystem()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    const ServiceRequiredList & AndroidFileSystem::requiredServices() const
    {
        static const ServiceRequiredList required = {
            SERVICE_ID( VocabularyServiceInterface ),
#if !defined(MENGINE_ENVIRONMENT_RUNTIME_WEBVIEW)
            SERVICE_ID( AndroidAssetServiceInterface )
#endif
        };

        return required;
    }
    //////////////////////////////////////////////////////////////////////////
    bool AndroidFileSystem::_initializeService()
    {
        FactoryInterfacePtr factoryGlobalDirGroupDirectory = Helper::makeFactoryDefault<AndroidFileGroupDirectory>( MENGINE_DOCUMENT_FACTORABLE );
        VOCABULARY_SET( FactoryInterface, STRINGIZE_STRING_LOCAL( "FileGroupFactory" ), STRINGIZE_STRING_LOCAL( "global" ), factoryGlobalDirGroupDirectory, MENGINE_DOCUMENT_FACTORABLE );

        FactoryInterfacePtr factoryAssetGroupDirectory = Helper::makeFactoryDefault<AndroidAssetGroupDirectory>( MENGINE_DOCUMENT_FACTORABLE );
        VOCABULARY_SET( FactoryInterface, STRINGIZE_STRING_LOCAL( "FileGroupFactory" ), STRINGIZE_STRING_LOCAL( "dir" ), factoryAssetGroupDirectory, MENGINE_DOCUMENT_FACTORABLE );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void AndroidFileSystem::_finalizeService()
    {
        VOCABULARY_REMOVE( STRINGIZE_STRING_LOCAL( "FileGroupFactory" ), STRINGIZE_STRING_LOCAL( "global" ) );
        VOCABULARY_REMOVE( STRINGIZE_STRING_LOCAL( "FileGroupFactory" ), STRINGIZE_STRING_LOCAL( "dir" ) );
    }
    //////////////////////////////////////////////////////////////////////////
    bool AndroidFileSystem::existDirectory( const Char * _basePath, const Char * _directory ) const
    {
        Path correctBasePath = {'\0'};
        Helper::pathCorrectBackslashToA( correctBasePath, _basePath );

        Path correctDirectory = {'\0'};
        Helper::pathCorrectBackslashToA( correctDirectory, _directory );

        Helper::pathRemoveSlashA( correctDirectory, MENGINE_PATH_FORWARDSLASH );

        if( MENGINE_PATH_EMPTY( correctDirectory ) == true )
        {
            return true;
        }

        size_t correctDirectoryLen = StdString::strlen( correctDirectory );

        if( correctDirectory[correctDirectoryLen - 1] == ':' )
        {
            return true;
        }

        Path pathFull = {'\0'};
        Helper::pathCombineA( pathFull, correctBasePath, correctDirectory, MENGINE_PATH_FORWARDSLASH );

        bool exist = Detail::isDirectoryFullpath( pathFull );

        return exist;
    }
    //////////////////////////////////////////////////////////////////////////
    bool AndroidFileSystem::createDirectory( const Char * _basePath, const Char * _directory )
    {
        LOGGER_INFO( "file", "create directory path '%s' directory '%s'"
            , _basePath
            , _directory
        );

        Path correctBasePath = {'\0'};
        Helper::pathCorrectBackslashToA( correctBasePath, _basePath );

        Path correctDirectory = {'\0'};
        Helper::pathCorrectBackslashToA( correctDirectory, _directory );

        Helper::pathRemoveFileSpecA( correctDirectory, MENGINE_PATH_FORWARDSLASH );

        if( MENGINE_PATH_EMPTY( correctDirectory ) == true )
        {
            return true;
        }

        Path pathTestDirectory = {'\0'};
        Helper::pathCombineA( pathTestDirectory, correctBasePath, correctDirectory, MENGINE_PATH_FORWARDSLASH );

        if( Detail::isDirectoryFullpath( pathTestDirectory ) == true )
        {
            return true;
        }

        Helper::pathRemoveSlashA( correctDirectory, MENGINE_PATH_FORWARDSLASH );

        uint32_t paths_count = 0;
        Path paths[64];

        for( ;; )
        {
            if( paths_count >= 64 )
            {
                LOGGER_ERROR( "too many directories in path '%s'"
                    , correctDirectory
                );

                return false;
            }

            StdString::strcpy_safe( paths[paths_count++], correctDirectory, MENGINE_MAX_PATH );

            if( Helper::pathRemoveFileSpecA( correctDirectory, MENGINE_PATH_FORWARDSLASH ) == false )
            {
                break;
            }

            Helper::pathRemoveSlashA( correctDirectory, MENGINE_PATH_FORWARDSLASH );

            Helper::pathCombineA( pathTestDirectory, correctBasePath, correctDirectory, MENGINE_PATH_FORWARDSLASH );

            if( Detail::isDirectoryFullpath( pathTestDirectory ) == true )
            {
                break;
            }
        }

        for( uint32_t index = paths_count; index != 0; --index )
        {
            const Char * path = paths[index - 1];

            Path pathCreateDirectory = {'\0'};
            Helper::pathCombineA( pathCreateDirectory, correctBasePath, path, MENGINE_PATH_FORWARDSLASH );

            if( Detail::createDirectoryFullpath( pathCreateDirectory ) == false )
            {
                return false;
            }
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool AndroidFileSystem::existFile( const Char * _filePath )
    {
        Path pathCorrect = {'\0'};
        Helper::pathCorrectBackslashToA( pathCorrect, _filePath );

        bool exist = Detail::isFileFullpath( pathCorrect );

        return exist;
    }
    //////////////////////////////////////////////////////////////////////////
    bool AndroidFileSystem::removeFile( const Char * _filePath )
    {
        LOGGER_INFO( "file", "remove file '%s'"
            , _filePath
        );

        Path pathCorrect = {'\0'};
        Helper::pathCorrectBackslashToA( pathCorrect, _filePath );

        int result = ::remove( pathCorrect );

        if( result != 0 )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool AndroidFileSystem::moveFile( const Char * _oldFilePath, const Char * _newFilePath )
    {
        LOGGER_INFO( "file", "move file from '%s' to '%s'"
            , _oldFilePath
            , _newFilePath
        );

        Path oldPathCorrect = {'\0'};
        Helper::pathCorrectBackslashToA( oldPathCorrect, _oldFilePath );

        Path newPathCorrect = {'\0'};
        Helper::pathCorrectBackslashToA( newPathCorrect, _newFilePath );

        int result_rename = ::rename( oldPathCorrect, newPathCorrect );

        if( result_rename != 0 )
        {
            const char * msg = ::strerror( errno );

            LOGGER_ASSERTION( "invalid move file from '%s' to '%s' error '%s' [%u]"
                , _oldFilePath
                , _newFilePath
                , msg
                , errno
            );

            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool AndroidFileSystem::findFiles( const Char * _base, const Char * _path, const Char * _mask, const LambdaFilePath & _lambda ) const
    {
        MENGINE_UNUSED( _base );
        MENGINE_UNUSED( _path );
        MENGINE_UNUSED( _mask );
        MENGINE_UNUSED( _lambda );

        LOGGER_WARNING( "AndroidFileSystem::findFiles not support" );

        return false;
    }
    //////////////////////////////////////////////////////////////////////////
    uint64_t AndroidFileSystem::getFileTime( const Char * _filePath ) const
    {
        Path pathCorrect = {'\0'};
        Helper::pathCorrectBackslashToA( pathCorrect, _filePath );

        struct stat fs;
        if( ::stat( pathCorrect, &fs ) != 0 )
        {
            return 0U;
        }

        return fs.st_mtime;
    }
    //////////////////////////////////////////////////////////////////////////
}
