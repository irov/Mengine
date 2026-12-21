#include "ToolUtils/ToolUtils.h"

#include "Kernel/Ravingcode.h"
#include "Kernel/SHA1.h"
#include "Kernel/WriteHelper.h"

#include "Config/StdLib.h"

//////////////////////////////////////////////////////////////////////////
int main( int _argc, char * _argv[] )
{
    MENGINE_UNUSED( _argc );
    MENGINE_UNUSED( _argv );

    ToolWString input = parse_kwds( L"--in", ToolWString() );

    if( input.empty() == true )
    {
        message_error( "not found 'in' param" );

        return EXIT_FAILURE;
    }

    ToolWString output = parse_kwds( L"--out", ToolWString() );

    if( output.empty() == true )
    {
        message_error( "not found 'out' param" );

        return EXIT_FAILURE;
    }

    ToolWString secure = parse_kwds( L"--secure", ToolWString() );

    if( secure.empty() == true )
    {
        message_error( "not found 'secure' param" );

        return EXIT_FAILURE;
    }

    ToolString secureUtf8 = unicode_to_utf8( secure );
    const char * secureValue = secureUtf8.data();
    size_t secureSize = secureUtf8.size();

    uint8_t secureHash[Mengine::RGCD_SECURE_HASH_SIZE];
    Mengine::Helper::makeSHA1( secureValue, secureSize, secureHash, Mengine::RGCD_SECURE_HASH_SIZE );

    const wchar_t * inputPath = input.c_str();

    uint8_t * buffer;
    size_t size;
    if( read_file_memory( inputPath, &buffer, &size ) == false )
    {
        message_error( "invalid read %ls"
            , inputPath
        );

        return EXIT_FAILURE;
    }

    Mengine::Helper::ravingcode( secureHash, Mengine::RGCD_COMPLEXITY, buffer, size, buffer );

    uint8_t header[Mengine::MAGIC_NUMBER_SIZE];
    Mengine::Helper::writeUint32( header, Mengine::MAGIC_RGCD );

    const wchar_t * outputPath = output.c_str();

    size_t writeSize;
    if( move_file_magic_memory( outputPath, header, Mengine::MAGIC_NUMBER_SIZE, buffer, size, &writeSize ) == false )
    {
        message_error( "invalid write %ls"
            , outputPath
        );

        return EXIT_FAILURE;
    }

    message_error( "successful ravinggen" );

    return EXIT_SUCCESS;
}
//////////////////////////////////////////////////////////////////////////
