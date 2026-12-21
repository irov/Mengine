#include "ContentHelper.h"

#include "Interface/CodecServiceInterface.h"
#include "Interface/SecureServiceInterface.h"

#include "FileGroupHelper.h"

#include "Kernel/AssertionMemoryPanic.h"
#include "Kernel/PrototypeHelper.h"
#include "Kernel/Ravingcode.h"

#include "Config/Path.h"

namespace Mengine
{
    namespace Helper
    {
        //////////////////////////////////////////////////////////////////////////
        ContentInterfacePtr makeFileContent( const FileGroupInterfacePtr & _fileGroup, const FilePath & _filePath, const DocumentInterfacePtr & _doc )
        {
            ContentInterfacePtr content = PROTOTYPE_SERVICE()
                ->generatePrototype( STRINGIZE_STRING_LOCAL( "Content" ), STRINGIZE_STRING_LOCAL( "File" ), _doc );

            MENGINE_ASSERTION_MEMORY_PANIC( content, "invalid create content '%s'"
                , Helper::getFileGroupFullPath( _fileGroup, _filePath ).c_str()
            );

            content->setFileGroup( _fileGroup );
            content->setFilePath( _filePath );

            return content;
        }
        //////////////////////////////////////////////////////////////////////////
        const ConstString & findContentCodecType( const ContentInterfacePtr & _content )
        {
            const ConstString & codecType = _content->getCodecType();

            if( codecType.empty() == false )
            {
                return codecType;
            }

            const FilePath & filePath = _content->getFilePath();
            const ConstString & fileCodecType = CODEC_SERVICE()
                ->findCodecType( filePath );

            return fileCodecType;
        }
        //////////////////////////////////////////////////////////////////////////
        PathString getContentFullPath( const ContentInterfacePtr & _content )
        {
            if( _content == nullptr )
            {
                return PathString( "NULL" );
            }

            const FileGroupInterfacePtr & fileGroup = _content->getFileGroup();
            const FilePath & filePath = _content->getFilePath();

            Path fullPath = {'\0'};
            fileGroup->getFullPath( filePath, fullPath );

            return PathString( fullPath );
        }
        //////////////////////////////////////////////////////////////////////////
        bool unprotectContent( void * const _buffer, size_t * const _size )
        {
            if( SECURE_SERVICE()
                ->hasProtectionHeader( _buffer, *_size ) == false )
            {
                return false;
            }

            const uint8_t * payload = static_cast<const uint8_t *>(_buffer) + MAGIC_NUMBER_SIZE;
            size_t payloadSize = *_size - MAGIC_NUMBER_SIZE;

            // Forward decoding keeps the output behind the unread input.
            SECURE_SERVICE()
                ->unprotectData( RGCD_COMPLEXITY, payload, payloadSize, _buffer );

            *_size = payloadSize;

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
    }
}
