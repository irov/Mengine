#include "Win32WebViewApplication.h"

#include "Interface/FileServiceInterface.h"
#include "Interface/LifecycleServiceInterface.h"
#include "Interface/LoggerServiceInterface.h"
#include "Interface/WebViewBootstrapperInterface.h"
#include "Interface/WebViewPlatformServiceInterface.h"

#include "Runtime/MengineRuntime.h"

#if defined(MENGINE_WEBVIEW_MCP)
#include "Win32WebViewMCP.h"
#endif

#include "Environment/Windows/Win32MessageBoxLogger.h"
#include "Environment/Windows/Win32UnicodeHelper.h"
#include "Environment/Windows/Win32ResolutionHelper.h"
#include "Environment/Windows/Win32WebViewPlatformServiceExtensionInterface.h"

#include "Kernel/ConfigHelper.h"
#include "Kernel/ConstStringHelper.h"
#include "Kernel/ContentHelper.h"
#include "Kernel/DocumentHelper.h"
#include "Kernel/FileLogger.h"
#include "Kernel/FilePathHelper.h"
#include "Kernel/FactorableUnique.h"
#include "Kernel/StdioLogger.h"
#include "Kernel/Logger.h"
#include "Kernel/MemoryStreamHelper.h"
#include "Kernel/PathHelper.h"
#include "Kernel/Resolution.h"

#include "Config/StdString.h"

//////////////////////////////////////////////////////////////////////////
SERVICE_EXTERN( WebViewPlatformService );
//////////////////////////////////////////////////////////////////////////
namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    Win32WebViewApplication::Win32WebViewApplication()
        : m_window( nullptr )
        , m_instance( nullptr )
        , m_previousTime( 0 )
        , m_running( false )
    {
    }
    //////////////////////////////////////////////////////////////////////////
    Win32WebViewApplication::~Win32WebViewApplication()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    bool Win32WebViewApplication::initialize( HINSTANCE _instance, int _argc, WChar ** _argv )
    {
        m_instance = _instance;
        WPath executable = {L'\0'};
        DWORD length = ::GetModuleFileNameW( nullptr, executable, MENGINE_MAX_PATH );

        if( length == 0 )
        {
            return false;
        }

        if( length >= MENGINE_MAX_PATH )
        {
            return false;
        }

        ::PathRemoveFileSpecW( executable );
        WPath content = {L'\0'};

        if( ::PathCombineW( content, executable, L"WebView\\" ) == nullptr )
        {
            return false;
        }

        Configuration configuration;
        configuration.nopause = true;

        for( int index = 1; index != _argc; ++index )
        {
            if( StdString::wcscmp( _argv[index], L"--windowhidden" ) == 0 )
            {
                configuration.hideWindow = true;
            }

            if( StdString::wcscmp( _argv[index], L"--cli" ) == 0 )
            {
                configuration.silentDialog = true;
            }
        }

        if( Helper::Win32UnicodeToUtf8( content, configuration.dataDirectory, MENGINE_MAX_PATH ) == false )
        {
            return false;
        }

        if( API_MengineCreate( &configuration ) == nullptr )
        {
            return false;
        }

        if( API_MengineBootstrap() == false )
        {
            return false;
        }

        if( this->initializeLoggerService_() == false )
        {
            return false;
        }

        WPath profilePath = {L'\0'};
        if( this->initializeProfilePath_( profilePath ) == false )
        {
            return false;
        }

        if( this->initializeFileLogger_( profilePath ) == false )
        {
            return false;
        }

        const FilePath & rootPath = FilePath::none();

        if( FILE_SERVICE()
            ->mountFileGroup( STRINGIZE_STRING_LOCAL( "webview" ), nullptr, nullptr, rootPath, STRINGIZE_STRING_LOCAL( "dir" ), nullptr, false, nullptr ) == false )
        {
            LOGGER_FATAL( "cannot mount WebView content directory" );

            return false;
        }

        if( SERVICE_CREATE_SAFE( WebViewPlatformService, nullptr ) == false )
        {
            LOGGER_FATAL( "cannot create WebView platform service" );

            return false;
        }

        if( API_MengineRun() == false )
        {
            LOGGER_FATAL( "cannot run WebView runtime" );

            return false;
        }

        if( ::SetProcessDpiAwarenessContext( DPI_AWARENESS_CONTEXT_PER_MONITOR_AWARE_V2 ) == FALSE )
        {
            DWORD error = ::GetLastError();

            LOGGER_WARNING( "cannot enable per-monitor DPI awareness (error %lu)"
                , error
            );
        }

        WNDCLASSW windowClass{};
        windowClass.lpfnWndProc = &Win32WebViewApplication::windowProcedure;
        windowClass.hInstance = _instance;
        windowClass.hCursor = ::LoadCursorW( nullptr, IDC_ARROW );
        windowClass.hbrBackground = reinterpret_cast<HBRUSH>(COLOR_WINDOW + 1);
        windowClass.lpszClassName = L"MengineWebViewWindow";

        if( ::RegisterClassW( &windowClass ) == 0 )
        {
            LOGGER_FATAL( "cannot register WebView window class" );

            return false;
        }

        Resolution windowResolution = CONFIG_VALUE_RESOLUTION( "Window", "Size", Resolution( 1024, 768 ) );
        RECT windowRect;
        Helper::Win32ResolutionToRect( windowResolution, &windowRect );

        if( ::IsRectEmpty( &windowRect ) == TRUE )
        {
            LOGGER_FATAL( "invalid WebView window size" );

            return false;
        }

        int left = configuration.hideWindow == true ? -32000 : CW_USEDEFAULT;
        m_window = ::CreateWindowExW( 0, windowClass.lpszClassName, L"Mengine WebView", WS_OVERLAPPEDWINDOW,
            left, left, windowRect.right, windowRect.bottom, nullptr, nullptr, _instance, this );

        if( m_window == nullptr )
        {
            LOGGER_FATAL( "cannot create WebView window" );

            return false;
        }

        // The monitor, and so the DPI, is known only after the system has placed the window.
        UINT dpi = ::GetDpiForWindow( m_window );
        windowRect.right = ::MulDiv( windowRect.right, dpi, USER_DEFAULT_SCREEN_DPI );
        windowRect.bottom = ::MulDiv( windowRect.bottom, dpi, USER_DEFAULT_SCREEN_DPI );

        if( ::AdjustWindowRectExForDpi( &windowRect, WS_OVERLAPPEDWINDOW, FALSE, 0, dpi ) == FALSE )
        {
            LOGGER_FATAL( "cannot adjust WebView window size" );

            return false;
        }

        int windowWidth = windowRect.right - windowRect.left;
        int windowHeight = windowRect.bottom - windowRect.top;

        if( ::SetWindowPos( m_window, nullptr, 0, 0, windowWidth, windowHeight, SWP_NOMOVE | SWP_NOZORDER | SWP_NOACTIVATE ) == FALSE )
        {
            LOGGER_FATAL( "cannot resize WebView window" );

            return false;
        }

        const FileGroupInterfacePtr & fileGroup = FILE_SERVICE()
            ->getFileGroup( STRINGIZE_STRING_LOCAL( "webview" ) );
        MemoryInterfacePtr bridgeMemory = Helper::createMemoryFile( fileGroup, STRINGIZE_FILEPATH_LOCAL( "MengineWebViewBridge.js" ), false, false, nullptr );

        if( bridgeMemory == nullptr )
        {
            LOGGER_FATAL( "cannot read MengineWebViewBridge.js" );

            return false;
        }

        Win32WebViewPlatformServiceExtensionInterface * platform = WEBVIEW_PLATFORM_SERVICE()
            ->getUnknown();

        if( platform->attachWindow( m_window, profilePath, bridgeMemory ) == false )
        {
            return false;
        }

        if( platform->openContent( fileGroup, STRINGIZE_FILEPATH_LOCAL( "index.html" ) ) == false )
        {
            LOGGER_FATAL( "cannot open WebView content index.html" );

            return false;
        }
#if defined(MENGINE_WEBVIEW_MCP)
        m_mcp = Helper::makeFactorableUnique<Win32WebViewMCP>( nullptr );

        if( m_mcp->initialize( m_window, _argc, _argv ) == false )
        {
            LOGGER_FATAL( "cannot initialize WebView MCP adapter" );

            return false;
        }
#endif
        m_previousTime = ::GetTickCount64();

        if( ::SetTimer( m_window, 1, 10, nullptr ) == 0 )
        {
            LOGGER_FATAL( "cannot start WebView runtime timer" );

            return false;
        }

        m_running = true;
        int show = configuration.hideWindow == true ? SW_SHOWNOACTIVATE : SW_SHOWNORMAL;
        ::ShowWindow( m_window, show );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    int Win32WebViewApplication::loop()
    {
        for( ;; )
        {
            MSG message{};
            BOOL result = ::GetMessageW( &message, nullptr, 0, 0 );

            if( result == -1 )
            {
                return 1;
            }

            if( result == 0 )
            {
                return static_cast<int>(message.wParam);
            }

            ::TranslateMessage( &message );
            ::DispatchMessageW( &message );
        }
    }
    //////////////////////////////////////////////////////////////////////////
    LRESULT CALLBACK Win32WebViewApplication::windowProcedure( HWND _window, UINT _message, WPARAM _wparam, LPARAM _lparam )
    {
        LONG_PTR applicationValue = ::GetWindowLongPtrW( _window, GWLP_USERDATA );
        Win32WebViewApplication * application = reinterpret_cast<Win32WebViewApplication *>(applicationValue);

        if( _message == WM_NCCREATE )
        {
            CREATESTRUCTW * creation = reinterpret_cast<CREATESTRUCTW *>(_lparam);
            application = static_cast<Win32WebViewApplication *>(creation->lpCreateParams);
            LONG_PTR windowData = reinterpret_cast<LONG_PTR>(application);
            ::SetWindowLongPtrW( _window, GWLP_USERDATA, windowData );
        }

        if( application != nullptr )
        {
            LRESULT result = application->handleMessage( _window, _message, _wparam, _lparam );

            return result;
        }

        LRESULT result = ::DefWindowProcW( _window, _message, _wparam, _lparam );

        return result;
    }
    //////////////////////////////////////////////////////////////////////////
    LRESULT Win32WebViewApplication::handleMessage( HWND _window, UINT _message, WPARAM _wparam, LPARAM _lparam )
    {
        if( m_running == true )
        {
            Win32WebViewPlatformServiceExtensionInterface * platform = WEBVIEW_PLATFORM_SERVICE()
                ->getUnknown();

            switch( _message )
            {
            case WM_SETFOCUS:
                {
                    platform->focusBrowser();

                    return 0;
                }
            case WM_SIZE:
                {
                    platform->resizeBrowser();
                }break;
            case WM_DPICHANGED:
                {
                    const RECT * bounds = reinterpret_cast<const RECT *>(_lparam);
                    int width = bounds->right - bounds->left;
                    int height = bounds->bottom - bounds->top;
                    ::SetWindowPos( _window, nullptr, bounds->left, bounds->top, width, height, SWP_NOZORDER | SWP_NOACTIVATE );

                    platform->resizeBrowser();

                    return 0;
                }
            case WM_TIMER:
                {
                    ULONGLONG now = ::GetTickCount64();
                    float milliseconds = static_cast<float>(now - m_previousTime);
                    m_previousTime = now;
                    WEBVIEW_BOOTSTRAPPER_SERVICE()
                        ->tick( milliseconds );
#if defined(MENGINE_WEBVIEW_MCP)
                    m_mcp->tick();
#endif
                }break;
            case WM_ACTIVATEAPP:
                {
                    if( _wparam != 0 )
                    {
                        LIFECYCLE_SERVICE()
                            ->onApplicationWillEnterForeground();
                        LIFECYCLE_SERVICE()
                            ->onApplicationDidBecomeActive();
                    }
                    else
                    {
                        LIFECYCLE_SERVICE()
                            ->onApplicationWillResignActive();
                        LIFECYCLE_SERVICE()
                            ->onApplicationDidEnterBackground();
                    }
                }break;
            case WM_CLOSE:
                {
                    platform->close();
                    ::DestroyWindow( _window );

                    return 0;
                }
            default:
                {
                }break;
            }
        }

        if( _message == WM_DESTROY )
        {
            m_window = nullptr;
            m_running = false;
            ::PostQuitMessage( 0 );

            return 0;
        }

        LRESULT result = ::DefWindowProcW( _window, _message, _wparam, _lparam );

        return result;
    }
    //////////////////////////////////////////////////////////////////////////
    bool Win32WebViewApplication::initializeLoggerService_()
    {
        LoggerInterfacePtr loggerStdio = Helper::makeFactorableUnique<StdioLogger>( MENGINE_DOCUMENT_FUNCTION );

        loggerStdio->setWriteHistory( true );

        if( LOGGER_SERVICE()
            ->registerLogger( loggerStdio ) == false )
        {
            return false;
        }

        m_loggerStdio = loggerStdio;

        LoggerInterfacePtr loggerMessageBox = Helper::makeFactorableUnique<Win32MessageBoxLogger>( MENGINE_DOCUMENT_FUNCTION );

        loggerMessageBox->setVerboseLevel( LM_FATAL );

        if( LOGGER_SERVICE()
            ->registerLogger( loggerMessageBox ) == false )
        {
            return false;
        }

        m_loggerMessageBox = loggerMessageBox;

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool Win32WebViewApplication::initializeProfilePath_( WChar * const _profilePath ) const
    {
        PWSTR localData = nullptr;
        HRESULT folderResult = ::SHGetKnownFolderPath( FOLDERID_LocalAppData, KF_FLAG_CREATE, nullptr, &localData );

        if( FAILED( folderResult ) == true )
        {
            LOGGER_FATAL( "cannot obtain LocalAppData directory" );

            return false;
        }

        bool combined = ::PathCombineW( _profilePath, localData, MENGINE_WEBVIEW_PROFILE_NAME ) != nullptr;
        ::CoTaskMemFree( localData );

        if( combined == false )
        {
            LOGGER_FATAL( "cannot combine WebView profile directory" );

            return false;
        }

        Helper::pathCorrectForwardslashW( _profilePath );

        int created = ::SHCreateDirectoryExW( nullptr, _profilePath, nullptr );

        if( created == ERROR_SUCCESS )
        {
            return true;
        }

        if( ::PathIsDirectoryW( _profilePath ) == FALSE )
        {
            LOGGER_FATAL( "cannot create WebView profile directory, error %d"
                , created
            );

            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool Win32WebViewApplication::initializeFileLogger_( const WChar * _profilePath )
    {
        WPath unicodeUserPath = {L'\0'};
        StdString::wcscpy_safe( unicodeUserPath, _profilePath, MENGINE_MAX_PATH );

        ::PathAddBackslashW( unicodeUserPath );
        Helper::pathCorrectBackslashW( unicodeUserPath );

        Path utf8UserPath = {'\0'};
        if( Helper::Win32UnicodeToUtf8( unicodeUserPath, utf8UserPath, MENGINE_MAX_PATH ) == false )
        {
            LOGGER_FATAL( "cannot convert WebView profile directory" );

            return false;
        }

        FilePath userPath = Helper::stringizeFilePath( utf8UserPath );

        FileGroupInterfacePtr userFileGroup;
        if( FILE_SERVICE()
            ->mountFileGroup( STRINGIZE_STRING_LOCAL( "user" ), nullptr, nullptr, userPath, STRINGIZE_STRING_LOCAL( "global" ), &userFileGroup, false, MENGINE_DOCUMENT_FUNCTION ) == false )
        {
            LOGGER_FATAL( "cannot mount WebView profile directory" );

            return false;
        }

        ContentInterfacePtr content = Helper::makeFileContent( userFileGroup, STRINGIZE_FILEPATH_LOCAL( "Game.log" ), MENGINE_DOCUMENT_FUNCTION );

        FileLoggerPtr loggerFile = Helper::makeFactorableUnique<FileLogger>( MENGINE_DOCUMENT_FUNCTION );

        loggerFile->setContent( content );
        loggerFile->setWriteHistory( true );

        if( LOGGER_SERVICE()
            ->registerLogger( loggerFile ) == false )
        {
            LOGGER_ERROR( "cannot register file logger 'Game.log'" );

            return true;
        }

        m_loggerFile = loggerFile;

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewApplication::finalizeLoggerService_()
    {
        if( m_loggerFile != nullptr )
        {
            LOGGER_SERVICE()
                ->unregisterLogger( m_loggerFile );

            m_loggerFile = nullptr;
        }

        if( m_loggerMessageBox != nullptr )
        {
            LOGGER_SERVICE()
                ->unregisterLogger( m_loggerMessageBox );

            m_loggerMessageBox = nullptr;
        }

        if( m_loggerStdio != nullptr )
        {
            LOGGER_SERVICE()
                ->unregisterLogger( m_loggerStdio );

            m_loggerStdio = nullptr;
        }
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewApplication::finalize()
    {
        m_running = false;

        if( SERVICE_PROVIDER_EXIST() == true )
        {
            if( SERVICE_IS_INITIALIZE( LifecycleServiceInterface ) == true )
            {
                LIFECYCLE_SERVICE()
                    ->onApplicationWillTerminate();
            }

            SERVICE_FINALIZE( WebViewPlatformService );
            SERVICE_DESTROY( WebViewPlatformService );

#if defined(MENGINE_WEBVIEW_MCP)
            if( m_mcp != nullptr )
            {
                m_mcp->finalize();
                m_mcp = nullptr;
            }
#endif

            if( SERVICE_IS_INITIALIZE( WebViewBootstrapperInterface ) == true )
            {
                WEBVIEW_BOOTSTRAPPER_SERVICE()
                    ->stop();
            }

            if( SERVICE_IS_INITIALIZE( FileServiceInterface ) == true )
            {
                if( FILE_SERVICE()
                    ->hasFileGroup( STRINGIZE_STRING_LOCAL( "webview" ), nullptr ) == true )
                {
                    FILE_SERVICE()
                        ->unmountFileGroup( STRINGIZE_STRING_LOCAL( "webview" ) );
                }
            }

            this->finalizeLoggerService_();

            if( SERVICE_IS_INITIALIZE( FileServiceInterface ) == true )
            {
                if( FILE_SERVICE()
                    ->hasFileGroup( STRINGIZE_STRING_LOCAL( "user" ), nullptr ) == true )
                {
                    FILE_SERVICE()
                        ->unmountFileGroup( STRINGIZE_STRING_LOCAL( "user" ) );
                }
            }

            API_MengineFinalize();
        }

        if( m_window != nullptr )
        {
            ::DestroyWindow( m_window );
            m_window = nullptr;
        }

        if( m_instance != nullptr )
        {
            ::UnregisterClassW( L"MengineWebViewWindow", m_instance );
            m_instance = nullptr;
        }
    }
    //////////////////////////////////////////////////////////////////////////
}
