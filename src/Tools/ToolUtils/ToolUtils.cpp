#include "ToolUtils.h"

#include "Config/StdIO.h"
#include "Config/StdLib.h"

#include "utf8/utf8.hpp"

#include <algorithm>
#include <cerrno>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <cwchar>
#include <filesystem>
#include <stdexcept>
#include <sys/stat.h>

#if defined(_WIN32)
#   include <io.h>
#endif

#if defined(__APPLE__)
#   include <crt_externs.h>
#   include <fcntl.h>
#   include <fnmatch.h>
#   include <sys/wait.h>
#   include <unistd.h>
#endif

//////////////////////////////////////////////////////////////////////////
static std::string wide_to_utf8( const wchar_t * _value, size_t _size = std::wstring::npos )
{
    size_t length = _size == std::wstring::npos ? std::wcslen( _value ) : _size;

    if( length == 0 )
    {
        std::string result;

        return result;
    }

#if defined(_WIN32)
    int size = ::WideCharToMultiByte( CP_UTF8, WC_ERR_INVALID_CHARS, _value, static_cast<int>( length ), nullptr, 0, nullptr, nullptr );

    if( size == 0 )
#else
    size_t size = utf8_from_unicodez_size( _value, length );

    if( size == UTF8_UNKNOWN )
#endif
    {
        throw std::range_error( "invalid Unicode string" );
    }

    std::string result( size, '\0' );
    char * buffer = result.data();

#if defined(_WIN32)
    ::WideCharToMultiByte( CP_UTF8, WC_ERR_INVALID_CHARS, _value, static_cast<int>( length ), buffer, size, nullptr, nullptr );
#else
    utf8_from_unicodez( _value, length, buffer, size );
#endif

    return result;
}
//////////////////////////////////////////////////////////////////////////
static std::wstring utf8_to_wide( const char * _value )
{
    if( _value[0] == '\0' )
    {
        std::wstring result;

        return result;
    }

#if defined(_WIN32)
    int length = static_cast<int>( std::strlen( _value ) );
    int size = ::MultiByteToWideChar( CP_UTF8, MB_ERR_INVALID_CHARS, _value, length, nullptr, 0 );

    if( size == 0 )
#else
    size_t size = utf8_to_unicode_size( _value );

    if( size == UTF8_UNKNOWN )
#endif
    {
        throw std::range_error( "invalid UTF-8 string" );
    }

    std::wstring result( size, L'\0' );
    wchar_t * buffer = result.data();

#if defined(_WIN32)
    ::MultiByteToWideChar( CP_UTF8, MB_ERR_INVALID_CHARS, _value, length, buffer, size );
#else
    utf8_to_unicode( _value, buffer, size );
#endif

    return result;
}
//////////////////////////////////////////////////////////////////////////
static FILE * open_wide_file( const wchar_t * _path, const wchar_t * _mode )
{
#if defined(_WIN32)
    return ::_wfopen( _path, _mode );
#else
    const std::string path = wide_to_utf8( _path );
    const std::string mode = wide_to_utf8( _mode );
    return ::fopen( path.c_str(), mode.c_str() );
#endif
}
//////////////////////////////////////////////////////////////////////////
#if !defined(_WIN32)
FILE * _wfopen( const wchar_t * _path, const wchar_t * _mode )
{
    return open_wide_file( _path, _mode );
}
//////////////////////////////////////////////////////////////////////////
errno_t _wfopen_s( FILE ** _file, const wchar_t * _path, const wchar_t * _mode )
{
    *_file = open_wide_file( _path, _mode );
    return *_file == nullptr ? errno : 0;
}
//////////////////////////////////////////////////////////////////////////
int _wremove( const wchar_t * _path )
{
    const std::string path = wide_to_utf8( _path );
    return ::remove( path.c_str() );
}
//////////////////////////////////////////////////////////////////////////
int PathCanonicalize( wchar_t * _destination, const wchar_t * _source )
{
    if( _destination == nullptr || _source == nullptr )
    {
        return 0;
    }

    const std::filesystem::path normalized = std::filesystem::path( wide_to_utf8( _source ) ).lexically_normal();
    const std::wstring value = utf8_to_wide( normalized.string().c_str() );

    if( value.size() >= MAX_PATH )
    {
        return 0;
    }

    std::wmemcpy( _destination, value.c_str(), value.size() + 1 );
    return 1;
}
//////////////////////////////////////////////////////////////////////////
void PathUnquoteSpaces( wchar_t * _path )
{
    if( _path == nullptr )
    {
        return;
    }

    const size_t size = std::wcslen( _path );

    if( size >= 2 && _path[0] == L'\"' && _path[size - 1] == L'\"' )
    {
        std::wmemmove( _path, _path + 1, size - 2 );
        _path[size - 2] = L'\0';
    }
}
//////////////////////////////////////////////////////////////////////////
#endif

//////////////////////////////////////////////////////////////////////////
void message_error( const char * _format, ... )
{
    va_list argList;
    va_start( argList, _format );

    char str[2048 + 1] = {'\0'};
    ::vsnprintf( str, 2048, _format, argList );

    va_end( argList );

    ::printf( "%s\n", str );
}
//////////////////////////////////////////////////////////////////////////
size_t unicode_to_utf8( char * _utf8, size_t _capacity, const wchar_t * _unicode, size_t _size )
{
    if( _capacity == 0 )
    {
        return 0;
    }

#if defined(_WIN32)
    const int utf8_size = ::WideCharToMultiByte(
        CP_UTF8,
        WC_ERR_INVALID_CHARS,
        _unicode,
        static_cast<int>( _size ),
        _utf8,
        static_cast<int>( _capacity - 1 ),
        nullptr,
        nullptr );

    if( utf8_size <= 0 )
    {
        _utf8[0] = '\0';
        return 0;
    }

    _utf8[utf8_size] = '\0';
    return static_cast<size_t>( utf8_size );
#else
    const std::string utf8 = wide_to_utf8( _unicode, _size );
    const size_t copy_size = std::min( utf8.size(), _capacity - 1 );
    ::memcpy( _utf8, utf8.data(), copy_size );
    _utf8[copy_size] = '\0';
    return copy_size;
#endif
}
//////////////////////////////////////////////////////////////////////////
ToolString unicode_to_utf8( const ToolWString & _unicode )
{
    const wchar_t * value = _unicode.c_str();
    size_t size = _unicode.size();

    ToolString utf8 = wide_to_utf8( value, size );

    return utf8;
}
//////////////////////////////////////////////////////////////////////////
std::wstring utf8_to_unicode( const std::string & _utf8 )
{
    return utf8_to_wide( _utf8.c_str() );
}
//////////////////////////////////////////////////////////////////////////
std::wstring path_join( const std::wstring & _left, const std::wstring & _right )
{
#if defined(_WIN32)
    std::filesystem::path path( _left );
    path /= _right;
    return path.lexically_normal().wstring();
#else
    std::filesystem::path path( wide_to_utf8( _left.c_str(), _left.size() ) );
    path /= wide_to_utf8( _right.c_str(), _right.size() );
    return utf8_to_wide( path.lexically_normal().string().c_str() );
#endif
}
//////////////////////////////////////////////////////////////////////////
std::wstring path_parent( const std::wstring & _path )
{
#if defined(_WIN32)
    return std::filesystem::path( _path ).parent_path().wstring();
#else
    const std::filesystem::path path( wide_to_utf8( _path.c_str(), _path.size() ) );
    return utf8_to_wide( path.parent_path().string().c_str() );
#endif
}
//////////////////////////////////////////////////////////////////////////
std::wstring get_temporary_directory()
{
    const std::filesystem::path path = std::filesystem::temp_directory_path();

#if defined(_WIN32)
    return path.wstring();
#else
    return utf8_to_wide( path.string().c_str() );
#endif
}
//////////////////////////////////////////////////////////////////////////
bool create_directories( const std::wstring & _path )
{
    std::error_code error;

#if defined(_WIN32)
    std::filesystem::create_directories( std::filesystem::path( _path ), error );
#else
    std::filesystem::create_directories( std::filesystem::path( wide_to_utf8( _path.c_str(), _path.size() ) ), error );
#endif

    return error ? false : true;
}
//////////////////////////////////////////////////////////////////////////
#if defined(_WIN32)
namespace Detail
{
    //////////////////////////////////////////////////////////////////////////
    static std::wstring quoteProcessArgument( const std::wstring & _argument )
    {
        if( _argument.empty() == false )
        {
            if( _argument.find_first_of( L" \t\"" ) == std::wstring::npos )
            {
                return _argument;
            }
        }

        std::wstring result = L"\"";
        size_t backslashes = 0;

        for( wchar_t character : _argument )
        {
            if( character == L'\\' )
            {
                ++backslashes;

                continue;
            }

            if( character == L'\"' )
            {
                size_t escapedBackslashes = backslashes * 2 + 1;
                result.append( escapedBackslashes, L'\\' );
                result += character;
                backslashes = 0;

                continue;
            }

            result.append( backslashes, L'\\' );
            backslashes = 0;
            result += character;
        }

        size_t escapedBackslashes = backslashes * 2;
        result.append( escapedBackslashes, L'\\' );
        result += L'\"';

        return result;
    }
    //////////////////////////////////////////////////////////////////////////
}
#endif
//////////////////////////////////////////////////////////////////////////
bool execute_process( const std::wstring & _executable, const std::vector<std::wstring> & _arguments, const std::wstring & _logPath, int * const _exitCode )
{
    const wchar_t * executablePath = _executable.c_str();
    const wchar_t * outputLogPath = _logPath.c_str();

#if defined(_WIN32)
    std::wstring commandLine = Detail::quoteProcessArgument( _executable );

    for( const std::wstring & argument : _arguments )
    {
        std::wstring quotedArgument = Detail::quoteProcessArgument( argument );
        commandLine += L' ';
        commandLine += quotedArgument;
    }

    wchar_t * mutableCommandLine = commandLine.data();

    HANDLE log = INVALID_HANDLE_VALUE;
    SECURITY_ATTRIBUTES security = {};
    security.nLength = sizeof( security );
    security.bInheritHandle = TRUE;

    STARTUPINFOW startup = {};
    startup.cb = sizeof( startup );
    startup.wShowWindow = SW_HIDE;

    if( _logPath.empty() == false )
    {
        log = ::CreateFileW( outputLogPath, FILE_APPEND_DATA, FILE_SHARE_READ | FILE_SHARE_WRITE, &security, OPEN_ALWAYS, FILE_ATTRIBUTE_NORMAL, nullptr );

        if( log == INVALID_HANDLE_VALUE )
        {
            return false;
        }

        startup.dwFlags = STARTF_USESTDHANDLES;
        startup.hStdOutput = log;
        startup.hStdError = log;
    }

    PROCESS_INFORMATION process = {};
    BOOL created = ::CreateProcessW( executablePath, mutableCommandLine, nullptr, nullptr, log != INVALID_HANDLE_VALUE, CREATE_NO_WINDOW, nullptr, nullptr, &startup, &process );

    if( created == FALSE )
    {
        if( log != INVALID_HANDLE_VALUE )
        {
            ::CloseHandle( log );
        }

        return false;
    }

    ::CloseHandle( process.hThread );
    ::WaitForSingleObject( process.hProcess, INFINITE );

    DWORD exitCode = EXIT_FAILURE;
    ::GetExitCodeProcess( process.hProcess, &exitCode );
    ::CloseHandle( process.hProcess );

    if( log != INVALID_HANDLE_VALUE )
    {
        ::CloseHandle( log );
    }

    *_exitCode = static_cast<int>( exitCode );
    return true;
#else
    size_t executableLength = _executable.size();
    std::string executable = wide_to_utf8( executablePath, executableLength );
    size_t logPathLength = _logPath.size();
    std::string logPath = wide_to_utf8( outputLogPath, logPathLength );

    size_t argumentCount = _arguments.size();
    size_t utf8ArgumentCount = argumentCount + 1;
    std::vector<std::string> utf8Arguments;
    utf8Arguments.reserve( utf8ArgumentCount );
    utf8Arguments.emplace_back( executable );

    for( const std::wstring & argument : _arguments )
    {
        const wchar_t * argumentData = argument.c_str();
        size_t argumentLength = argument.size();
        std::string utf8Argument = wide_to_utf8( argumentData, argumentLength );
        utf8Arguments.emplace_back( utf8Argument );
    }

    size_t processArgumentCount = utf8ArgumentCount + 1;
    std::vector<char *> processArguments;
    processArguments.reserve( processArgumentCount );

    for( std::string & argument : utf8Arguments )
    {
        char * argumentData = argument.data();
        processArguments.emplace_back( argumentData );
    }

    processArguments.emplace_back( nullptr );

    const char * processExecutable = executable.c_str();
    const char * processLogPath = logPath.c_str();
    char ** processArgumentData = processArguments.data();

    pid_t process = ::fork();

    if( process == -1 )
    {
        return false;
    }

    if( process == 0 )
    {
        if( _logPath.empty() == false )
        {
            int log = ::open( processLogPath, O_CREAT | O_WRONLY | O_APPEND, 0666 );

            if( log == -1 )
            {
                _exit( 126 );
            }

            ::dup2( log, STDOUT_FILENO );
            ::dup2( log, STDERR_FILENO );
            ::close( log );
        }

        ::execvp( processExecutable, processArgumentData );
        _exit( 127 );
    }

    int status = 0;

    while( ::waitpid( process, &status, 0 ) == -1 )
    {
        if( errno != EINTR )
        {
            return false;
        }
    }

    if( WIFEXITED( status ) != 0 )
    {
        *_exitCode = WEXITSTATUS( status );
    }
    else if( WIFSIGNALED( status ) != 0 )
    {
        *_exitCode = 128 + WTERMSIG( status );
    }
    else
    {
        *_exitCode = EXIT_FAILURE;
    }

    return true;
#endif
}
//////////////////////////////////////////////////////////////////////////
void parse_arg( const std::wstring & _str, bool & _value )
{
    uint32_t value = 0;
    ::swscanf( _str.c_str(), L"%u", &value );
    _value = value != 0;
}
//////////////////////////////////////////////////////////////////////////
void parse_arg( const std::wstring & _str, uint32_t & _value )
{
    uint32_t value = 0;
    ::swscanf( _str.c_str(), L"%u", &value );
    _value = value;
}
//////////////////////////////////////////////////////////////////////////
void parse_arg( const std::wstring & _str, float & _value )
{
    float value = 0.f;
    ::swscanf( _str.c_str(), L"%g", &value );
    _value = value;
}
//////////////////////////////////////////////////////////////////////////
void parse_arg( const std::wstring & _str, double & _value )
{
    double value = 0.0;
    ::swscanf( _str.c_str(), L"%lf", &value );
    _value = value;
}
//////////////////////////////////////////////////////////////////////////
void parse_arg( const std::wstring & _str, std::wstring & _value )
{
    _value = _str;
}
//////////////////////////////////////////////////////////////////////////
const std::vector<std::wstring> & get_command_line_arguments()
{
    static const std::vector<std::wstring> arguments = []()
    {
        std::vector<std::wstring> result;

#if defined(_WIN32)
        int count = 0;
        LPWSTR * values = ::CommandLineToArgvW( ::GetCommandLineW(), &count );

        if( values != nullptr )
        {
            result.assign( values, values + count );
            ::LocalFree( values );
        }
#elif defined(__APPLE__)
        const int count = *_NSGetArgc();
        char ** values = *_NSGetArgv();

        for( int index = 0; index != count; ++index )
        {
            result.emplace_back( utf8_to_wide( values[index] ) );
        }
#endif

        return result;
    }();

    return arguments;
}
//////////////////////////////////////////////////////////////////////////
bool has_args( const wchar_t * _key )
{
    const std::vector<std::wstring> & arguments = get_command_line_arguments();
    return std::find( arguments.begin(), arguments.end(), _key ) != arguments.end();
}
//////////////////////////////////////////////////////////////////////////
void ForcePathQuoteSpaces( WCHAR * _quotePath, const std::wstring & _path )
{
    if( _path.empty() == true )
    {
        _quotePath[0] = L'\0';
        return;
    }

#if defined(_WIN32)
    std::wstring true_path = _path;

    if( true_path.size() > 1 && true_path[0] == L'/' )
    {
        true_path[0] = true_path[1];
        true_path[1] = L':';
    }

    ::PathCanonicalizeW( _quotePath, true_path.c_str() );

    if( _quotePath[0] == L'"' )
    {
        return;
    }

    const size_t path_size = ::wcslen( _quotePath );
    ::wmemmove( _quotePath + 1, _quotePath, path_size );
    _quotePath[0] = L'"';
    _quotePath[path_size + 1] = L'"';
    _quotePath[path_size + 2] = L'\0';
#else
    const std::wstring quoted = L"\"" + std::filesystem::path( _path ).lexically_normal().wstring() + L"\"";
    ::wcsncpy( _quotePath, quoted.c_str(), MAX_PATH - 1 );
    _quotePath[MAX_PATH - 1] = L'\0';
#endif
}
//////////////////////////////////////////////////////////////////////////
int ForceRemoveDirectory( LPCTSTR _directory )
{
#if defined(_WIN32)
    const size_t length = ::wcslen( _directory ) + 2;
    std::vector<wchar_t> path( length, L'\0' );
    ::wcscpy_s( path.data(), length, _directory );

    SHFILEOPSTRUCTW operation = {};
    operation.wFunc = FO_DELETE;
    operation.pFrom = path.data();
    operation.fFlags = FOF_NOCONFIRMATION | FOF_NOERRORUI | FOF_SILENT;
    return ::SHFileOperationW( &operation );
#else
    std::error_code error;
    std::filesystem::remove_all( std::filesystem::path( _directory ), error );
    return error ? -1 : 0;
#endif
}
//////////////////////////////////////////////////////////////////////////
bool SelectFile( LPCTSTR _wildcard, Files & _files )
{
#if defined(_WIN32)
    WIN32_FIND_DATAW data;
    HANDLE find = ::FindFirstFileW( _wildcard, &data );

    if( find == INVALID_HANDLE_VALUE )
    {
        return false;
    }

    do
    {
        if( (data.dwFileAttributes & FILE_ATTRIBUTE_DIRECTORY) == 0 )
        {
            _files.emplace_back( data.cFileName );
        }
    } while( ::FindNextFileW( find, &data ) != FALSE );

    ::FindClose( find );
    return true;
#else
    const std::filesystem::path wildcard_path( _wildcard );
    const std::filesystem::path directory = wildcard_path.parent_path();
    const std::string pattern = wildcard_path.filename().string();
    std::error_code error;

    for( const std::filesystem::directory_entry & entry : std::filesystem::directory_iterator( directory, error ) )
    {
        if( entry.is_regular_file() == true && ::fnmatch( pattern.c_str(), entry.path().filename().string().c_str(), 0 ) == 0 )
        {
            _files.emplace_back( entry.path().filename().wstring() );
        }
    }

    return error ? false : true;
#endif
}
//////////////////////////////////////////////////////////////////////////
bool file_paths_equivalent( const wchar_t * _left, const wchar_t * _right )
{
#if defined(_WIN32)
    const std::filesystem::path leftPath( _left );
    const std::filesystem::path rightPath( _right );
#else
    const std::string left = wide_to_utf8( _left );
    const std::string right = wide_to_utf8( _right );
    const std::filesystem::path leftPath( left );
    const std::filesystem::path rightPath( right );
#endif
    std::error_code error;

    if( std::filesystem::equivalent( leftPath, rightPath, error ) == false )
    {
        return false;
    }

    return true;
}
//////////////////////////////////////////////////////////////////////////
bool read_file_to_memory( const wchar_t * _path, uint8_t * _buffer, size_t _capacity, size_t * const _size )
{
    FILE * file = open_wide_file( _path, L"rb" );

    if( file == nullptr )
    {
        return false;
    }

    ::fseek( file, 0, SEEK_END );
    const long file_size = ::ftell( file );
    ::rewind( file );

    const size_t read_size = std::min( static_cast<size_t>( file_size ), _capacity );
    const size_t read = ::fread( _buffer, 1, read_size, file );
    ::fclose( file );

    *_size = read;
    return read == read_size;
}
//////////////////////////////////////////////////////////////////////////
bool read_file_memory( const wchar_t * _path, uint8_t ** _buffer, size_t * const _size, uint32_t * const _timestamp )
{
    FILE * file = open_wide_file( _path, L"rb" );

    if( file == nullptr )
    {
        return false;
    }

    if( _timestamp != nullptr )
    {
#if defined(_WIN32)
        struct _stat64 status;
        int descriptor = ::_fileno( file );
        int result = ::_fstat64( descriptor, &status );
#else
        struct stat status;
        int descriptor = ::fileno( file );
        int result = ::fstat( descriptor, &status );
#endif

        if( result != 0 )
        {
            ::fclose( file );

            return false;
        }

        *_timestamp = static_cast<uint32_t>(status.st_mtime);
    }

    if( ::fseek( file, 0, SEEK_END ) != 0 )
    {
        ::fclose( file );

        return false;
    }

    long fileSize = ::ftell( file );

    if( fileSize < 0 )
    {
        ::fclose( file );

        return false;
    }

    if( ::fseek( file, 0, SEEK_SET ) != 0 )
    {
        ::fclose( file );

        return false;
    }

    size_t capacity = fileSize == 0 ? 1 : static_cast<size_t>(fileSize);
    uint8_t * buffer = static_cast<uint8_t *>(::malloc( capacity ));

    if( buffer == nullptr )
    {
        ::fclose( file );

        return false;
    }

    size_t read = ::fread( buffer, 1, static_cast<size_t>(fileSize), file );
    int closed = ::fclose( file );

    if( read != static_cast<size_t>(fileSize) )
    {
        ::free( buffer );

        return false;
    }

    if( closed != 0 )
    {
        ::free( buffer );

        return false;
    }

    *_buffer = buffer;
    *_size = read;

    return true;
}
//////////////////////////////////////////////////////////////////////////
bool write_file_memory( const wchar_t * _path, const uint8_t * _buffer, size_t _size )
{
    FILE * file = open_wide_file( _path, L"wb" );

    if( file == nullptr )
    {
        return false;
    }

    size_t writeSize = ::fwrite( _buffer, 1, _size, file );
    int closed = ::fclose( file );

    if( writeSize != _size )
    {
        ::_wremove( _path );

        return false;
    }

    if( closed != 0 )
    {
        ::_wremove( _path );

        return false;
    }

    return true;
}
//////////////////////////////////////////////////////////////////////////
bool move_file_memory( const wchar_t * _path, const uint8_t * _buffer, size_t _size )
{
    const bool result = write_file_memory( _path, _buffer, _size );
    ::free( const_cast<uint8_t *>( _buffer ) );
    return result;
}
//////////////////////////////////////////////////////////////////////////
bool write_file_magic_memory( const wchar_t * _path, const void * _magic, size_t _magicSize, const uint8_t * _buffer, size_t _size, size_t * const _write )
{
    FILE * file = open_wide_file( _path, L"wb" );

    if( file == nullptr )
    {
        return false;
    }

    size_t magicWrite = Mengine::StdIO::fwrite( _magic, 1, _magicSize, file );
    size_t bufferWrite = Mengine::StdIO::fwrite( _buffer, 1, _size, file );
    int closed = Mengine::StdIO::fclose( file );

    *_write = magicWrite + bufferWrite;

    if( magicWrite != _magicSize )
    {
        ::_wremove( _path );

        return false;
    }

    if( bufferWrite != _size )
    {
        ::_wremove( _path );

        return false;
    }

    if( closed != 0 )
    {
        ::_wremove( _path );

        return false;
    }

    return true;
}
//////////////////////////////////////////////////////////////////////////
bool move_file_magic_memory( const wchar_t * _path, const void * _magic, size_t _magicSize, uint8_t * _buffer, size_t _size, size_t * const _write )
{
    bool result = write_file_magic_memory( _path, _magic, _magicSize, _buffer, _size, _write );

    Mengine::StdLib::free( _buffer );

    if( result == false )
    {
        return false;
    }

    return true;
}
