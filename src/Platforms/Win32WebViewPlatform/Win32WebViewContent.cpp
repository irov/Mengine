#include "Win32WebViewContent.h"

#include "Interface/SecureServiceInterface.h"

#include "Kernel/ContentHelper.h"
#include "Kernel/Data.h"
#include "Kernel/HttpCode.h"
#include "Kernel/Logger.h"
#include "Kernel/Magic.h"
#include "Kernel/WString.h"

#include "Config/Path.h"
#include "Config/StdString.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    namespace Helper
    {
        //////////////////////////////////////////////////////////////////////////
        namespace Detail
        {
            //////////////////////////////////////////////////////////////////////////
            typedef Microsoft::WRL::ComPtr<IStream> IStreamPtr;
            typedef Microsoft::WRL::ComPtr<ICoreWebView2WebResourceRequest> ICoreWebView2WebResourceRequestPtr;
            typedef Microsoft::WRL::ComPtr<ICoreWebView2HttpRequestHeaders> ICoreWebView2HttpRequestHeadersPtr;
            typedef Microsoft::WRL::ComPtr<ICoreWebView2WebResourceResponse> ICoreWebView2WebResourceResponsePtr;
            //////////////////////////////////////////////////////////////////////////
            struct ContentTypeDesc
            {
                const WChar * extension;
                const WChar * mime;
                bool text;
            };
            //////////////////////////////////////////////////////////////////////////
            static const ContentTypeDesc CONTENT_TYPES[] = {
                {L".html", L"text/html; charset=utf-8", true},
                {L".js", L"text/javascript; charset=utf-8", true},
                {L".mjs", L"text/javascript; charset=utf-8", true},
                {L".css", L"text/css; charset=utf-8", true},
                {L".json", L"application/json", true},
                {L".svg", L"image/svg+xml", true},
                {L".png", L"image/png", false},
                {L".jpg", L"image/jpeg", false},
                {L".jpeg", L"image/jpeg", false},
                {L".webp", L"image/webp", false},
                {L".avif", L"image/avif", false},
                {L".gif", L"image/gif", false},
                {L".ico", L"image/x-icon", false},
                {L".woff", L"font/woff", false},
                {L".woff2", L"font/woff2", false},
                {L".wasm", L"application/wasm", false}
            };
            //////////////////////////////////////////////////////////////////////////
            static const ContentTypeDesc BINARY_CONTENT_TYPE = {nullptr, L"application/octet-stream", false};
            //////////////////////////////////////////////////////////////////////////
            static const WChar CONTENT_HEADERS[] = L"X-Content-Type-Options: nosniff\r\nCross-Origin-Resource-Policy: same-origin\r\n";
            //////////////////////////////////////////////////////////////////////////
            static const ContentTypeDesc & getContentType( const WChar * _path )
            {
                const WChar * extension = ::PathFindExtensionW( _path );

                int nullTerminated = -1;

                for( const ContentTypeDesc & type : CONTENT_TYPES )
                {
                    int comparison = ::CompareStringOrdinal( extension, nullTerminated, type.extension, nullTerminated, TRUE );

                    if( comparison != CSTR_EQUAL )
                    {
                        continue;
                    }

                    return type;
                }

                return BINARY_CONTENT_TYPE;
            }
            //////////////////////////////////////////////////////////////////////////
            static bool isValidPathSegmentEnd( WChar _symbol )
            {
                if( _symbol == L'/' )
                {
                    return false;
                }

                if( _symbol == L' ' )
                {
                    return false;
                }

                if( _symbol == L'.' )
                {
                    return false;
                }

                return true;
            }
            //////////////////////////////////////////////////////////////////////////
            static bool getContentPath( const WChar * _url, WString * const _path )
            {
                URL_COMPONENTSW components{};
                components.dwStructSize = sizeof( components );
                components.dwUrlPathLength = MAXDWORD;
                components.dwExtraInfoLength = MAXDWORD;

                if( ::InternetCrackUrlW( _url, 0, 0, &components ) == FALSE )
                {
                    return false;
                }

                DWORD leadingSlashLength = 1;

                if( components.dwUrlPathLength <= leadingSlashLength )
                {
                    return false;
                }

                WString escaped( components.lpszUrlPath, components.dwUrlPathLength );
                WChar * escapedPath = escaped.data();

                WPath decoded;
                DWORD length = MENGINE_MAX_PATH;
                HRESULT result = ::UrlUnescapeW( escapedPath, decoded, &length, URL_UNESCAPE_AS_UTF8 );

                if( FAILED( result ) == true )
                {
                    return false;
                }

                if( length <= leadingSlashLength )
                {
                    return false;
                }

                if( decoded[0] != L'/' )
                {
                    return false;
                }

                WChar previous = decoded[0];

                for( DWORD index = leadingSlashLength; index != length; ++index )
                {
                    WChar symbol = decoded[index];

                    if( symbol < L' ' )
                    {
                        return false;
                    }

                    if( symbol == L'\\' )
                    {
                        return false;
                    }

                    if( symbol == L':' )
                    {
                        return false;
                    }

                    if( symbol == L'/' )
                    {
                        if( Detail::isValidPathSegmentEnd( previous ) == false )
                        {
                            return false;
                        }
                    }

                    previous = symbol;
                }

                if( Detail::isValidPathSegmentEnd( previous ) == false )
                {
                    return false;
                }

                const WChar * relativePath = decoded + leadingSlashLength;
                DWORD relativeLength = length - leadingSlashLength;

                _path->assign( relativePath, relativeLength );

                return true;
            }
            //////////////////////////////////////////////////////////////////////////
            static bool isLocalRequest( ICoreWebView2WebResourceRequest * _request )
            {
                ICoreWebView2HttpRequestHeadersPtr headers;
                HRESULT result = _request->get_Headers( &headers );

                if( FAILED( result ) == true )
                {
                    return false;
                }

                const WChar * headerName = L"Sec-Fetch-Site";

                BOOL present = FALSE;
                result = headers->Contains( headerName, &present );

                if( FAILED( result ) == true )
                {
                    return false;
                }

                if( present == FALSE )
                {
                    return true;
                }

                LPWSTR fetchSite = nullptr;
                result = headers->GetHeader( headerName, &fetchSite );

                if( FAILED( result ) == true )
                {
                    return false;
                }

                if( fetchSite == nullptr )
                {
                    return false;
                }

                int nullTerminated = -1;

                int sameOrigin = ::CompareStringOrdinal( fetchSite, nullTerminated, L"same-origin", nullTerminated, TRUE );
                int noOrigin = ::CompareStringOrdinal( fetchSite, nullTerminated, L"none", nullTerminated, TRUE );

                ::CoTaskMemFree( fetchSite );

                if( sameOrigin == CSTR_EQUAL )
                {
                    return true;
                }

                if( noOrigin != CSTR_EQUAL )
                {
                    return false;
                }

                return true;
            }
            //////////////////////////////////////////////////////////////////////////
            static bool openContentStream( const WChar * _path, IStream ** const _stream )
            {
                DWORD attributes = ::GetFileAttributesW( _path );

                if( attributes == INVALID_FILE_ATTRIBUTES )
                {
                    return false;
                }

                if( (attributes & FILE_ATTRIBUTE_DIRECTORY) != 0 )
                {
                    return false;
                }

                HRESULT result = ::SHCreateStreamOnFileEx( _path, STGM_READ | STGM_SHARE_DENY_NONE, FILE_ATTRIBUTE_NORMAL, FALSE, nullptr, _stream );

                if( FAILED( result ) == true )
                {
                    return false;
                }

                return true;
            }
            //////////////////////////////////////////////////////////////////////////
            static HRESULT decodeContent( IStream * _source, IStream ** const _decoded )
            {
                uint8_t header[MAGIC_NUMBER_SIZE];
                ULONG read = 0;
                HRESULT result = _source->Read( header, MAGIC_NUMBER_SIZE, &read );

                if( FAILED( result ) == true )
                {
                    return result;
                }

                if( SECURE_SERVICE()
                    ->hasProtectionHeader( header, read ) == false )
                {
                    LARGE_INTEGER start{};
                    result = _source->Seek( start, STREAM_SEEK_SET, nullptr );

                    if( FAILED( result ) == true )
                    {
                        return result;
                    }

                    return S_FALSE;
                }

                STATSTG info{};
                result = _source->Stat( &info, STATFLAG_NONAME );

                if( FAILED( result ) == true )
                {
                    return result;
                }

                if( info.cbSize.HighPart != 0 )
                {
                    return STG_E_READFAULT;
                }

                if( info.cbSize.LowPart < read )
                {
                    return STG_E_READFAULT;
                }

                size_t size = info.cbSize.LowPart;
                Data data( size );
                uint8_t * bytes = data.data();
                StdString::memcpy( bytes, header, read );

                ULONG remaining = info.cbSize.LowPart - read;

                if( remaining != 0 )
                {
                    uint8_t * tail = bytes + read;
                    result = ::IStream_Read( _source, tail, remaining );

                    if( FAILED( result ) == true )
                    {
                        return result;
                    }
                }

                if( Helper::unprotectContent( bytes, &size ) == false )
                {
                    return STG_E_READFAULT;
                }

                UINT contentSize = static_cast<UINT>(size);
                IStream * stream = ::SHCreateMemStream( bytes, contentSize );

                if( stream == nullptr )
                {
                    return E_OUTOFMEMORY;
                }

                *_decoded = stream;

                return S_OK;
            }
            //////////////////////////////////////////////////////////////////////////
            static HRESULT respond( ICoreWebView2Environment * _environment, ICoreWebView2WebResourceRequestedEventArgs * _arguments, IStream * _stream, EHttpCode _status, const WChar * _reason, const WChar * _headers )
            {
                int status = static_cast<int>(_status);

                ICoreWebView2WebResourceResponsePtr response;
                HRESULT result = _environment->CreateWebResourceResponse( _stream, status, _reason, _headers, &response );

                if( FAILED( result ) == true )
                {
                    return result;
                }

                result = _arguments->put_Response( response.Get() );

                return result;
            }
            //////////////////////////////////////////////////////////////////////////
        }
        //////////////////////////////////////////////////////////////////////////
        HRESULT serveWin32WebViewContent( ICoreWebView2Environment * _environment, ICoreWebView2WebResourceRequestedEventArgs * _arguments, const WChar * _folder )
        {
            Detail::ICoreWebView2WebResourceRequestPtr request;
            HRESULT result = _arguments->get_Request( &request );

            if( FAILED( result ) == true )
            {
                return result;
            }

            if( Detail::isLocalRequest( request.Get() ) == false )
            {
                result = Detail::respond( _environment, _arguments, nullptr, HTTP_Forbidden, L"Forbidden", Detail::CONTENT_HEADERS );

                return result;
            }

            LPWSTR url = nullptr;
            result = request->get_Uri( &url );

            if( FAILED( result ) == true )
            {
                return result;
            }

            WString address = url;

            ::CoTaskMemFree( url );

            const WChar * requestUrl = address.c_str();

            WString path;
            if( Detail::getContentPath( requestUrl, &path ) == false )
            {
                LOGGER_ERROR( "WebView content '%ls' has invalid path"
                    , requestUrl
                );

                result = Detail::respond( _environment, _arguments, nullptr, HTTP_NotFound, L"Not Found", Detail::CONTENT_HEADERS );

                return result;
            }

            WString fullPath = _folder;
            fullPath += L'/';
            fullPath += path;

            const WChar * filePath = fullPath.c_str();

            Detail::IStreamPtr source;
            if( Detail::openContentStream( filePath, &source ) == false )
            {
                LOGGER_ERROR( "WebView content '%ls' not found"
                    , requestUrl
                );

                result = Detail::respond( _environment, _arguments, nullptr, HTTP_NotFound, L"Not Found", Detail::CONTENT_HEADERS );

                return result;
            }

            const Detail::ContentTypeDesc & type = Detail::getContentType( filePath );

            WString headers = Detail::CONTENT_HEADERS;
            headers += L"Content-Type: ";
            headers += type.mime;
            headers += L"\r\n";

            if( type.text == true )
            {
                Detail::IStreamPtr decoded;
                result = Detail::decodeContent( source.Get(), &decoded );

                if( FAILED( result ) == true )
                {
                    LOGGER_ERROR( "WebView content '%ls' cannot be read (0x%08lX)"
                        , requestUrl
                        , static_cast<ULONG>(result)
                    );

                    result = Detail::respond( _environment, _arguments, nullptr, HTTP_InternalServerError, L"Cannot read WebView content", Detail::CONTENT_HEADERS );

                    return result;
                }

                if( decoded != nullptr )
                {
                    headers += L"Cache-Control: no-store\r\n";

                    source = decoded;
                }
            }

            const WChar * responseHeaders = headers.c_str();

            result = Detail::respond( _environment, _arguments, source.Get(), HTTP_OK, L"OK", responseHeaders );

            return result;
        }
        //////////////////////////////////////////////////////////////////////////
    }
    //////////////////////////////////////////////////////////////////////////
}
