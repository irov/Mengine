#include "Win32WebViewPlatformService.h"

#include "Interface/LoggerServiceInterface.h"
#include "Interface/SecureServiceInterface.h"
#include "Interface/WebViewBridgeServiceInterface.h"

#include "Win32WebViewContent.h"

#include "Environment/Windows/Win32UnicodeHelper.h"

#include "Kernel/Crash.h"
#include "Kernel/FileStreamHelper.h"
#include "Kernel/JSONHelper.h"
#include "Kernel/Logger.h"
#include "Kernel/Magic.h"
#include "Kernel/StringHelper.h"
#include "Kernel/UnicodeHelper.h"

#include "Config/StdAlgorithm.h"
#include "Config/StdIO.h"
#include "Config/StdInt.h"
#include "Config/StdLib.h"
#include "Config/StdString.h"

//////////////////////////////////////////////////////////////////////////
SERVICE_FACTORY( WebViewPlatformService, Mengine::Win32WebViewPlatformService );
//////////////////////////////////////////////////////////////////////////
namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    namespace Detail
    {
        //////////////////////////////////////////////////////////////////////////
        typedef Microsoft::WRL::ComPtr<ICoreWebView2Settings> ICoreWebView2SettingsPtr;
        typedef Microsoft::WRL::ComPtr<ICoreWebView2Settings3> ICoreWebView2Settings3Ptr;
        typedef Microsoft::WRL::ComPtr<ICoreWebView2NavigationStartingEventArgs3> ICoreWebView2NavigationStartingEventArgs3Ptr;
        typedef Microsoft::WRL::ComPtr<ICoreWebView2ProcessFailedEventArgs2> ICoreWebView2ProcessFailedEventArgs2Ptr;
        typedef Microsoft::WRL::ComPtr<IUri> IUriPtr;
        //////////////////////////////////////////////////////////////////////////
        static const size_t MAX_MESSAGE_SIZE = 1024 * 1024;
        static const size_t MAX_SNAPSHOTS = 128;
        static const uint64_t MAX_SNAPSHOT_SIZE = 8 * 1024 * 1024;
        static const int OVERLAY_HORIZONTAL_MARGIN = 16;
        static const int OVERLAY_VERTICAL_DIVISOR = 3;
        static const int OVERLAY_HEIGHT = 100;
        static const WChar LOCAL_CONTENT_HOST[] = L"mengine.localhost";
        static const WChar LOCAL_CONTENT_FILTER[] = L"https://mengine.localhost/*";
        //////////////////////////////////////////////////////////////////////////
        static HRESULT setBrowserAcceleratorKeysEnabled( ICoreWebView2 * _browser, BOOL _enabled )
        {
            ICoreWebView2SettingsPtr settings;
            HRESULT result = _browser->get_Settings( &settings );

            if( FAILED( result ) == true )
            {
                return result;
            }

            ICoreWebView2Settings3Ptr settings3;
            result = settings.As( &settings3 );

            if( FAILED( result ) == true )
            {
                return result;
            }

            result = settings3->put_AreBrowserAcceleratorKeysEnabled( _enabled );

            return result;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool readSnapshot( IStream * _stream, Data * const _data )
        {
            STATSTG info{};
            HRESULT statResult = _stream->Stat( &info, STATFLAG_NONAME );

            if( FAILED( statResult ) == true )
            {
                return false;
            }

            if( info.cbSize.QuadPart > MAX_SNAPSHOT_SIZE )
            {
                return false;
            }

            LARGE_INTEGER start{};
            HRESULT seekResult = _stream->Seek( start, STREAM_SEEK_SET, nullptr );

            if( FAILED( seekResult ) == true )
            {
                return false;
            }

            ULONG size = static_cast<ULONG>(info.cbSize.QuadPart);
            _data->resize( size );

            void * buffer = _data->data();
            ULONG read = 0;
            HRESULT result = _stream->Read( buffer, size, &read );

            if( FAILED( result ) == true )
            {
                _data->clear();

                return false;
            }

            if( read != size )
            {
                _data->clear();

                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool isEqualURL( const WChar * _url, const WChar * _other )
        {
            IUriPtr url;
            HRESULT urlResult = ::CreateUri( _url, Uri_CREATE_CANONICALIZE, 0, &url );

            if( FAILED( urlResult ) == true )
            {
                return false;
            }

            IUriPtr other;
            HRESULT otherResult = ::CreateUri( _other, Uri_CREATE_CANONICALIZE, 0, &other );

            if( FAILED( otherResult ) == true )
            {
                return false;
            }

            BOOL equal = FALSE;
            HRESULT result = url->IsEqual( other.Get(), &equal );

            if( FAILED( result ) == true )
            {
                return false;
            }

            if( equal == FALSE )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool isHTTPS( const WChar * _url, bool _local )
        {
            URL_COMPONENTSW components{};
            components.dwStructSize = sizeof( components );
            components.dwHostNameLength = MAXDWORD;
            components.dwUserNameLength = MAXDWORD;
            components.dwPasswordLength = MAXDWORD;

            if( ::InternetCrackUrlW( _url, 0, 0, &components ) == FALSE )
            {
                return false;
            }

            if( components.nScheme != INTERNET_SCHEME_HTTPS )
            {
                return false;
            }

            if( components.dwUserNameLength != 0 )
            {
                return false;
            }

            if( components.dwPasswordLength != 0 )
            {
                return false;
            }

            if( _local == false )
            {
                return true;
            }

            if( components.nPort != INTERNET_DEFAULT_HTTPS_PORT )
            {
                return false;
            }

            int length = static_cast<int>(components.dwHostNameLength);
            int nullTerminated = -1;

            int comparison = ::CompareStringOrdinal( components.lpszHostName, length, LOCAL_CONTENT_HOST, nullTerminated, TRUE );

            if( comparison != CSTR_EQUAL )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
    }
    //////////////////////////////////////////////////////////////////////////
    Win32WebViewPlatformService::Win32WebViewPlatformService()
        : m_window( nullptr )
        , m_overlay( nullptr )
        , m_overlayFont( nullptr )
        , m_overlayDPI( 0 )
        , m_overlayVisible( false )
        , m_profile{L'\0'}
        , m_folder{L'\0'}
        , m_browserReady( false )
        , m_protectedContent( false )
        , m_localDocument( false )
        , m_localNavigation( false )
        , m_navigationCommitted( false )
        , m_navigation( 0 )
        , m_snapshotSequence( 0 )
        , m_contentRequestToken{}
    {
    }
    //////////////////////////////////////////////////////////////////////////
    Win32WebViewPlatformService::~Win32WebViewPlatformService()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    const ServiceRequiredList & Win32WebViewPlatformService::requiredServices() const
    {
        static const ServiceRequiredList required = {
            SERVICE_ID( WebViewBridgeServiceInterface )
        };

        return required;
    }
    //////////////////////////////////////////////////////////////////////////
    bool Win32WebViewPlatformService::_initializeService()
    {
        WebViewBridgeSenderInterfacePtr sender = WebViewBridgeSenderInterfacePtr::from( this );

        WEBVIEW_BRIDGE_SERVICE()
            ->setSender( sender );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::_finalizeService()
    {
        WEBVIEW_BRIDGE_SERVICE()
            ->setSender( nullptr );

        this->close();

        m_externalNavigation = nullptr;
    }
    //////////////////////////////////////////////////////////////////////////
    bool Win32WebViewPlatformService::attachWindow( HWND _window, const WChar * _profile, const MemoryInterfacePtr & _bridge )
    {
        if( m_window != nullptr )
        {
            return false;
        }

        if( _window == nullptr )
        {
            return false;
        }

        const Char * bridge = _bridge->getBuffer();
        size_t bridgeSize = _bridge->getSize();

        if( Helper::Win32Utf8ToUnicode( bridge, bridgeSize, &m_bridge ) == false )
        {
            LOGGER_FATAL( "cannot convert MengineWebViewBridge.js" );

            return false;
        }

        m_bridge = L"if (window.top === window && location.origin === 'https://mengine.localhost') {" + m_bridge + L"}";

        StdString::wcscpy_safe( m_profile, _profile, MENGINE_MAX_PATH );

        m_window = _window;

        LONG_PTR instanceValue = ::GetWindowLongPtrW( _window, GWLP_HINSTANCE );
        HINSTANCE instance = reinterpret_cast<HINSTANCE>(instanceValue);
        m_overlay = ::CreateWindowExW( 0, L"STATIC", L"Loading...", WS_CHILD | WS_VISIBLE | SS_CENTER, 0, 0, 0, 0, _window, nullptr, instance, nullptr );

        if( m_overlay == nullptr )
        {
            LOGGER_FATAL( "cannot create WebView loading overlay" );

            this->close();

            return false;
        }

        this->resizeBrowser();

        if( this->createBrowser_() == false )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool Win32WebViewPlatformService::createBrowser_()
    {
        this->showOverlay_();

        m_weak = Helper::makeWin32RuntimeClassWeak( this );

        if( m_weak == nullptr )
        {
            this->failBrowser_( E_OUTOFMEMORY );

            return false;
        }

        WeakPlatformServicePtr weak = m_weak;
        HRESULT result = ::CreateCoreWebView2EnvironmentWithOptions( nullptr, m_profile, nullptr, Microsoft::WRL::Callback<ICoreWebView2CreateCoreWebView2EnvironmentCompletedHandler>(
            [weak]( HRESULT _result, ICoreWebView2Environment * _environment ) -> HRESULT
            {
                Win32WebViewPlatformService * platform = weak->get();

                if( platform == nullptr )
                {
                    return S_OK;
                }

                platform->onEnvironmentCreated_( _result, _environment );

                return S_OK;
            } ).Get() );

        if( FAILED( result ) == true )
        {
            this->failBrowser_( result );

            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::onEnvironmentCreated_( HRESULT _result, ICoreWebView2Environment * _environment )
    {
        if( FAILED( _result ) == true )
        {
            this->failBrowser_( _result );

            return;
        }

        if( _environment == nullptr )
        {
            this->failBrowser_( _result );

            return;
        }

        m_environment = _environment;

        WeakPlatformServicePtr weak = m_weak;
        HRESULT result = _environment->CreateCoreWebView2Controller( m_window, Microsoft::WRL::Callback<ICoreWebView2CreateCoreWebView2ControllerCompletedHandler>(
            [weak]( HRESULT _status, ICoreWebView2Controller * _controller ) -> HRESULT
            {
                Win32WebViewPlatformService * platform = weak->get();

                if( platform == nullptr )
                {
                    if( _controller != nullptr )
                    {
                        _controller->Close();
                    }

                    return S_OK;
                }

                platform->onControllerCreated_( _status, _controller );

                return S_OK;
            } ).Get() );

        if( FAILED( result ) == true )
        {
            this->failBrowser_( result );
        }
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::onControllerCreated_( HRESULT _result, ICoreWebView2Controller * _controller )
    {
        if( FAILED( _result ) == true )
        {
            this->failBrowser_( _result );

            return;
        }

        if( _controller == nullptr )
        {
            this->failBrowser_( _result );

            return;
        }

        m_controller = _controller;

        HRESULT browserResult = _controller->get_CoreWebView2( &m_browser );

        if( FAILED( browserResult ) == true )
        {
            this->failBrowser_( browserResult );

            return;
        }

        HRESULT configureResult = this->configureBrowser_();

        if( FAILED( configureResult ) == true )
        {
            this->failBrowser_( configureResult );
        }
    }
    //////////////////////////////////////////////////////////////////////////
    HRESULT Win32WebViewPlatformService::configureBrowser_()
    {
        this->resizeBrowser();

        WeakPlatformServicePtr weak = m_weak;
        EventRegistrationToken token{};
        HRESULT navigationResult = m_browser->add_NavigationStarting( Microsoft::WRL::Callback<ICoreWebView2NavigationStartingEventHandler>(
            [weak]( ICoreWebView2 * _sender, ICoreWebView2NavigationStartingEventArgs * _arguments ) -> HRESULT
            {
                MENGINE_UNUSED( _sender );

                Win32WebViewPlatformService * platform = weak->get();

                if( platform == nullptr )
                {
                    return S_OK;
                }

                platform->onNavigationStarting_( _arguments );

                return S_OK;
            } ).Get(), &token );

        if( FAILED( navigationResult ) == true )
        {
            return navigationResult;
        }

        HRESULT contentLoadingResult = m_browser->add_ContentLoading( Microsoft::WRL::Callback<ICoreWebView2ContentLoadingEventHandler>(
            [weak]( ICoreWebView2 * _sender, ICoreWebView2ContentLoadingEventArgs * _arguments ) -> HRESULT
            {
                MENGINE_UNUSED( _sender );

                Win32WebViewPlatformService * platform = weak->get();

                if( platform == nullptr )
                {
                    return S_OK;
                }

                platform->onContentLoading_( _arguments );

                return S_OK;
            } ).Get(), &token );

        if( FAILED( contentLoadingResult ) == true )
        {
            return contentLoadingResult;
        }

        HRESULT messageResult = m_browser->add_WebMessageReceived( Microsoft::WRL::Callback<ICoreWebView2WebMessageReceivedEventHandler>(
            [weak]( ICoreWebView2 * _sender, ICoreWebView2WebMessageReceivedEventArgs * _arguments ) -> HRESULT
            {
                MENGINE_UNUSED( _sender );

                Win32WebViewPlatformService * platform = weak->get();

                if( platform == nullptr )
                {
                    return S_OK;
                }

                platform->onWebMessageReceived_( _arguments );

                return S_OK;
            } ).Get(), &token );

        if( FAILED( messageResult ) == true )
        {
            return messageResult;
        }

        HRESULT navigationCompletedResult = m_browser->add_NavigationCompleted( Microsoft::WRL::Callback<ICoreWebView2NavigationCompletedEventHandler>(
            [weak]( ICoreWebView2 * _sender, ICoreWebView2NavigationCompletedEventArgs * _arguments ) -> HRESULT
            {
                MENGINE_UNUSED( _sender );

                Win32WebViewPlatformService * platform = weak->get();

                if( platform == nullptr )
                {
                    return S_OK;
                }

                platform->onNavigationCompleted_( _arguments );

                return S_OK;
            } ).Get(), &token );

        if( FAILED( navigationCompletedResult ) == true )
        {
            return navigationCompletedResult;
        }

        HRESULT processFailedResult = m_browser->add_ProcessFailed( Microsoft::WRL::Callback<ICoreWebView2ProcessFailedEventHandler>(
            [weak]( ICoreWebView2 * _sender, ICoreWebView2ProcessFailedEventArgs * _arguments ) -> HRESULT
            {
                MENGINE_UNUSED( _sender );

                Win32WebViewPlatformService * platform = weak->get();

                if( platform == nullptr )
                {
                    return S_OK;
                }

                platform->onProcessFailed_( _arguments );

                return S_OK;
            } ).Get(), &token );

        if( FAILED( processFailedResult ) == true )
        {
            return processFailedResult;
        }

        HRESULT newWindowResult = m_browser->add_NewWindowRequested( Microsoft::WRL::Callback<ICoreWebView2NewWindowRequestedEventHandler>(
            [weak]( ICoreWebView2 * _sender, ICoreWebView2NewWindowRequestedEventArgs * _arguments ) -> HRESULT
            {
                MENGINE_UNUSED( _sender );

                _arguments->put_Handled( TRUE );

                Win32WebViewPlatformService * platform = weak->get();

                if( platform == nullptr )
                {
                    return S_OK;
                }

                platform->onNewWindowRequested_( _arguments );

                return S_OK;
            } ).Get(), &token );

        if( FAILED( newWindowResult ) == true )
        {
            return newWindowResult;
        }

        const WChar * bridge = m_bridge.c_str();
        HRESULT scriptResult = m_browser->AddScriptToExecuteOnDocumentCreated( bridge, Microsoft::WRL::Callback<ICoreWebView2AddScriptToExecuteOnDocumentCreatedCompletedHandler>(
            [weak]( HRESULT _status, LPCWSTR _id ) -> HRESULT
            {
                MENGINE_UNUSED( _id );

                Win32WebViewPlatformService * platform = weak->get();

                if( platform == nullptr )
                {
                    return S_OK;
                }

                platform->onDocumentScriptAdded_( _status );

                return S_OK;
            } ).Get() );

        return scriptResult;
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::onNewWindowRequested_( ICoreWebView2NewWindowRequestedEventArgs * _arguments )
    {
        if( m_externalNavigation == nullptr )
        {
            return;
        }

        LPWSTR uri = nullptr;
        HRESULT result = _arguments->get_Uri( &uri );

        if( FAILED( result ) == true )
        {
            return;
        }

        if( uri == nullptr )
        {
            return;
        }

        String url;
        bool converted = Helper::Win32UnicodeToUtf8( uri, &url );
        ::CoTaskMemFree( uri );

        if( converted == false )
        {
            return;
        }

        LambdaExternalNavigation callback = m_externalNavigation;
        callback( url );
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::onDocumentScriptAdded_( HRESULT _result )
    {
        if( FAILED( _result ) == true )
        {
            this->failBrowser_( _result );

            return;
        }

        m_browserReady = true;

        if( m_url.empty() == true )
        {
            return;
        }

        WString url = m_url;

        if( this->navigate_( url ) == false )
        {
            this->failBrowser_( E_FAIL );
        }
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::focusBrowser()
    {
        if( m_controller == nullptr )
        {
            return;
        }

        if( m_overlayVisible == true )
        {
            return;
        }

        if( ::GetFocus() != m_window )
        {
            return;
        }

        if( ::IsIconic( m_window ) == TRUE )
        {
            return;
        }

        HRESULT result = m_controller->MoveFocus( COREWEBVIEW2_MOVE_FOCUS_REASON_PROGRAMMATIC );

        if( FAILED( result ) == true )
        {
            LOGGER_WARNING( "cannot restore WebView2 focus (0x%08lX)"
                , static_cast<ULONG>(result)
            );
        }
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::resizeBrowser()
    {
        if( m_window == nullptr )
        {
            return;
        }

        this->updateBrowserVisibility_();

        if( ::IsIconic( m_window ) == TRUE )
        {
            return;
        }

        RECT bounds{};
        ::GetClientRect( m_window, &bounds );

        if( m_controller != nullptr )
        {
            m_controller->put_Bounds( bounds );
        }

        UINT dpi = ::GetDpiForWindow( m_window );
        this->updateOverlayFont_( dpi );

        int overlayX = ::MulDiv( Detail::OVERLAY_HORIZONTAL_MARGIN, dpi, USER_DEFAULT_SCREEN_DPI );
        int overlayY = bounds.bottom / Detail::OVERLAY_VERTICAL_DIVISOR;
        int overlayWidth = bounds.right - overlayX * 2;
        int overlayHeight = ::MulDiv( Detail::OVERLAY_HEIGHT, dpi, USER_DEFAULT_SCREEN_DPI );
        ::MoveWindow( m_overlay, overlayX, overlayY, overlayWidth, overlayHeight, TRUE );
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::showOverlay_()
    {
        ::ShowWindow( m_overlay, SW_SHOW );

        m_overlayVisible = true;
        this->updateBrowserVisibility_();
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::hideOverlay_()
    {
        if( m_overlayVisible == false )
        {
            return;
        }

        ::ShowWindow( m_overlay, SW_HIDE );

        m_overlayVisible = false;
        this->updateBrowserVisibility_();

        this->focusBrowser();
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::updateOverlayFont_( UINT _dpi )
    {
        if( m_overlayDPI == _dpi )
        {
            return;
        }

        NONCLIENTMETRICSW metrics{};
        metrics.cbSize = sizeof( metrics );

        if( ::SystemParametersInfoForDpi( SPI_GETNONCLIENTMETRICS, sizeof( metrics ), &metrics, 0, _dpi ) == FALSE )
        {
            return;
        }

        HFONT font = ::CreateFontIndirectW( &metrics.lfMessageFont );

        if( font == nullptr )
        {
            return;
        }

        ::SendMessageW( m_overlay, WM_SETFONT, reinterpret_cast<WPARAM>(font), TRUE );

        if( m_overlayFont != nullptr )
        {
            ::DeleteObject( m_overlayFont );
        }

        m_overlayFont = font;
        m_overlayDPI = _dpi;
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::updateBrowserVisibility_()
    {
        if( m_controller == nullptr )
        {
            return;
        }

        BOOL visible = TRUE;

        if( m_overlayVisible == true )
        {
            visible = FALSE;
        }

        if( ::IsIconic( m_window ) == TRUE )
        {
            visible = FALSE;
        }

        m_controller->put_IsVisible( visible );
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::failBrowser_( HRESULT _error )
    {
        this->closeBrowser_();

        if( _error == HRESULT_FROM_WIN32( ERROR_FILE_NOT_FOUND ) )
        {
            LOGGER_FATAL( "WebView2 Runtime was not found (0x%08lX). Install Microsoft Edge WebView2 Runtime."
                , static_cast<ULONG>(_error)
            );
        }
        else
        {
            LOGGER_FATAL( "WebView2 initialization failed (0x%08lX)"
                , static_cast<ULONG>(_error)
            );
        }

        ::PostQuitMessage( EXIT_FAILURE );
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::failNavigation_( COREWEBVIEW2_WEB_ERROR_STATUS _status )
    {
        if( m_localNavigation == true )
        {
            this->closeBrowser_();

            LOGGER_FATAL( "cannot load WebView content (status %d)"
                , static_cast<int32_t>(_status)
            );

            ::PostQuitMessage( EXIT_FAILURE );

            return;
        }

        LOGGER_WARNING( "cannot load external page (status %d)"
            , static_cast<int32_t>(_status)
        );

        if( this->navigate_( m_contentURL ) == false )
        {
            this->failBrowser_( E_FAIL );
        }
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::cancelDocument_()
    {
        m_localDocument = false;

        WEBVIEW_BRIDGE_SERVICE()
            ->closeDocument();

        MapSnapshots snapshots;
        snapshots.swap( m_snapshots );

        for( const auto & [id, callback] : snapshots )
        {
            MENGINE_UNUSED( id );

            Data empty;
            callback( empty, 0, 0 );
        }
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::onNavigationStarting_( ICoreWebView2NavigationStartingEventArgs * _arguments )
    {
        LPWSTR uri = nullptr;
        HRESULT result = _arguments->get_Uri( &uri );

        if( FAILED( result ) == true )
        {
            _arguments->put_Cancel( TRUE );

            return;
        }

        if( uri == nullptr )
        {
            _arguments->put_Cancel( TRUE );

            return;
        }

        WString url = uri;
        ::CoTaskMemFree( uri );

        const WChar * address = url.c_str();
        bool local = Detail::isHTTPS( address, true );

        if( local == false )
        {
            if( this->isAllowedNavigation_( _arguments, address ) == false )
            {
                _arguments->put_Cancel( TRUE );

                if( m_externalNavigation == nullptr )
                {
                    return;
                }

                String external;
                if( Helper::Win32UnicodeToUtf8( address, &external ) == false )
                {
                    return;
                }

                LambdaExternalNavigation callback = m_externalNavigation;
                callback( external );

                return;
            }
        }

        m_allowedURL.clear();

        _arguments->get_NavigationId( &m_navigation );
        m_localNavigation = local;
        m_navigationCommitted = false;
    }
    //////////////////////////////////////////////////////////////////////////
    bool Win32WebViewPlatformService::isAllowedNavigation_( ICoreWebView2NavigationStartingEventArgs * _arguments, const WChar * _url ) const
    {
        const WChar * allowed = m_allowedURL.c_str();

        // WebView2 reports "https://example.com" as "https://example.com/".
        if( Detail::isEqualURL( _url, allowed ) == true )
        {
            return true;
        }

        if( Detail::isHTTPS( _url, false ) == false )
        {
            return false;
        }

        // Only an allowed navigation gets as far as its redirects.
        BOOL redirected = FALSE;
        _arguments->get_IsRedirected( &redirected );

        if( redirected == TRUE )
        {
            return true;
        }

        Detail::ICoreWebView2NavigationStartingEventArgs3Ptr arguments;
        HRESULT queried = _arguments->QueryInterface( IID_PPV_ARGS( &arguments ) );

        if( FAILED( queried ) == true )
        {
            return false;
        }

        COREWEBVIEW2_NAVIGATION_KIND kind = COREWEBVIEW2_NAVIGATION_KIND_NEW_DOCUMENT;
        arguments->get_NavigationKind( &kind );

        if( kind != COREWEBVIEW2_NAVIGATION_KIND_BACK_OR_FORWARD )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::onContentLoading_( ICoreWebView2ContentLoadingEventArgs * _arguments )
    {
        UINT64 navigation = 0;
        HRESULT navigationResult = _arguments->get_NavigationId( &navigation );

        if( FAILED( navigationResult ) == true )
        {
            return;
        }

        if( navigation != m_navigation )
        {
            return;
        }

        BOOL errorPage = TRUE;
        HRESULT errorPageResult = _arguments->get_IsErrorPage( &errorPage );

        if( FAILED( errorPageResult ) == true )
        {
            return;
        }

        if( errorPage == TRUE )
        {
            this->cancelDocument_();
            this->showOverlay_();

            return;
        }

        this->commitDocument_();
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::commitDocument_()
    {
        this->cancelDocument_();

        m_navigationCommitted = true;
        m_localDocument = m_localNavigation;

        BOOL enableAccelerators = m_localDocument == true ? FALSE : TRUE;
        HRESULT result = Detail::setBrowserAcceleratorKeysEnabled( m_browser.Get(), enableAccelerators );

        if( FAILED( result ) == true )
        {
            LOGGER_WARNING( "cannot configure WebView2 browser shortcuts (0x%08lX)"
                , static_cast<ULONG>(result)
            );
        }

        if( m_localDocument == false )
        {
            this->hideOverlay_();

            return;
        }

        WEBVIEW_BRIDGE_SERVICE()
            ->beginDocument();

        this->showOverlay_();
        this->connectDocument_();
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::connectDocument_()
    {
        if( m_localDocument == false )
        {
            return;
        }

        uint64_t generation = WEBVIEW_BRIDGE_SERVICE()
            ->getDocumentGeneration();
        String number = Helper::stringUInt64( generation );
        String script = "window.Mengine && window.Mengine.connect('" + number + "')";

        WString unicode;
        if( Helper::Win32Utf8ToUnicode( script, &unicode ) == false )
        {
            return;
        }

        const WChar * code = unicode.c_str();
        m_browser->ExecuteScript( code, nullptr );
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::onWebMessageReceived_( ICoreWebView2WebMessageReceivedEventArgs * _arguments )
    {
        if( m_localDocument == false )
        {
            return;
        }

        LPWSTR source = nullptr;
        HRESULT result = _arguments->get_Source( &source );

        if( FAILED( result ) == true )
        {
            return;
        }

        if( source == nullptr )
        {
            return;
        }

        bool trusted = Detail::isHTTPS( source, true );
        ::CoTaskMemFree( source );

        if( trusted == false )
        {
            return;
        }

        LPWSTR json = nullptr;
        HRESULT messageResult = _arguments->TryGetWebMessageAsString( &json );

        if( FAILED( messageResult ) == true )
        {
            return;
        }

        if( json == nullptr )
        {
            return;
        }

        String text;
        bool converted = Helper::Win32UnicodeToUtf8( json, &text );
        ::CoTaskMemFree( json );

        if( converted == false )
        {
            return;
        }

        if( text.size() > Detail::MAX_MESSAGE_SIZE )
        {
            return;
        }

        jpp::object message = Helper::loadJSONString( text, nullptr );

        if( message.is_type_object() == false )
        {
            return;
        }

        jpp::object kind;
        if( message.exist( "kind", &kind ) == false )
        {
            return;
        }

        if( kind.is_type_string() == false )
        {
            return;
        }

        String kindValue = kind;

        if( kindValue == "connect" )
        {
            this->connectDocument_();

            return;
        }

        uint64_t generation = WEBVIEW_BRIDGE_SERVICE()
            ->getDocumentGeneration();
        String expected = Helper::stringUInt64( generation );

        jpp::object field;
        if( message.exist( "generation", &field ) == false )
        {
            return;
        }

        if( field.is_type_string() == false )
        {
            return;
        }

        String received = field;

        if( received != expected )
        {
            return;
        }

        WEBVIEW_BRIDGE_SERVICE()
            ->receiveMessage( generation, message );

        bool ready = WEBVIEW_BRIDGE_SERVICE()
            ->isAppReady();

        if( ready == false )
        {
            return;
        }

        this->hideOverlay_();
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::onNavigationCompleted_( ICoreWebView2NavigationCompletedEventArgs * _arguments )
    {
        UINT64 navigation = 0;
        _arguments->get_NavigationId( &navigation );

        if( navigation != m_navigation )
        {
            return;
        }

        BOOL success = FALSE;
        _arguments->get_IsSuccess( &success );

        if( success == FALSE )
        {
            COREWEBVIEW2_WEB_ERROR_STATUS status = COREWEBVIEW2_WEB_ERROR_STATUS_UNKNOWN;
            _arguments->get_WebErrorStatus( &status );

            if( status == COREWEBVIEW2_WEB_ERROR_STATUS_OPERATION_CANCELED && m_allowedURL.empty() == false )
            {
                return;
            }

            // A stopped navigation can leave the previous page or an already running game intact.
            if( m_overlayVisible == false )
            {
                if( status != COREWEBVIEW2_WEB_ERROR_STATUS_OPERATION_CANCELED )
                {
                    LOGGER_WARNING( "WebView navigation stopped (status %d)"
                        , static_cast<int32_t>(status)
                    );
                }

                return;
            }

            this->failNavigation_( status );

            return;
        }

        if( m_navigationCommitted == false )
        {
            this->commitDocument_();

            return;
        }

        this->connectDocument_();
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::onProcessFailed_( ICoreWebView2ProcessFailedEventArgs * _arguments )
    {
        COREWEBVIEW2_PROCESS_FAILED_KIND kind = COREWEBVIEW2_PROCESS_FAILED_KIND_BROWSER_PROCESS_EXITED;
        _arguments->get_ProcessFailedKind( &kind );

        COREWEBVIEW2_PROCESS_FAILED_REASON reason = COREWEBVIEW2_PROCESS_FAILED_REASON_UNEXPECTED;
        INT32 exitCode = 0;

        Detail::ICoreWebView2ProcessFailedEventArgs2Ptr details;
        HRESULT queried = _arguments->QueryInterface( IID_PPV_ARGS( &details ) );

        if( SUCCEEDED( queried ) == true )
        {
            details->get_Reason( &reason );
            details->get_ExitCode( &exitCode );
        }

        switch( kind )
        {
        case COREWEBVIEW2_PROCESS_FAILED_KIND_RENDER_PROCESS_UNRESPONSIVE:
            {
                LOGGER_WARNING( "WebView2 renderer is unresponsive" );
            }break;
        case COREWEBVIEW2_PROCESS_FAILED_KIND_BROWSER_PROCESS_EXITED:
        case COREWEBVIEW2_PROCESS_FAILED_KIND_RENDER_PROCESS_EXITED:
            {
                constexpr size_t messageCapacity = 256;
                Char message[messageCapacity] = {'\0'};
                MENGINE_SNPRINTF( message, messageCapacity, "WebView2 process failed (kind %d reason %d exit code %d)"
                    , static_cast<int32_t>(kind)
                    , static_cast<int32_t>(reason)
                    , static_cast<int32_t>(exitCode)
                );

                LOGGER_ERROR( "%s"
                    , message
                );

                LOGGER_SERVICE()
                    ->flushMessages();

                Helper::crash( message );
            }break;
        default:
            {
                // The page is alive, WebView2 restarts the other processes itself.
                LOGGER_WARNING( "WebView2 process failed (kind %d reason %d exit code %d)"
                    , static_cast<int32_t>(kind)
                    , static_cast<int32_t>(reason)
                    , static_cast<int32_t>(exitCode)
                );
            }break;
        }
    }
    //////////////////////////////////////////////////////////////////////////
    bool Win32WebViewPlatformService::openContent( const FileGroupInterfacePtr & _fileGroup, const FilePath & _entry )
    {
        if( _fileGroup == nullptr )
        {
            return false;
        }

        if( _entry.empty() == true )
        {
            return false;
        }

        InputStreamInterfacePtr stream = Helper::openInputStreamFile( _fileGroup, _entry, false, false, nullptr );

        if( stream == nullptr )
        {
            return false;
        }

        size_t fileSize = stream->size();

        size_t expected = StdAlgorithm::min( fileSize, MAGIC_NUMBER_SIZE );

        uint8_t header[MAGIC_NUMBER_SIZE];
        size_t size = stream->read( header, expected );

        Helper::closeInputStreamFile( _fileGroup, stream );

        if( size != expected )
        {
            return false;
        }

        const FilePath & rootPath = FilePath::none();
        Path root = {'\0'};
        _fileGroup->getFullPath( rootPath, root );

        if( Helper::utf8ToUnicode( root, m_folder, MENGINE_MAX_PATH ) == false )
        {
            return false;
        }

        String address = "https://mengine.localhost/";
        const Char hex[] = "0123456789ABCDEF";

        for( const Char * cursor = _entry.c_str(); *cursor != '\0'; ++cursor )
        {
            uint8_t character = static_cast<uint8_t>(*cursor);
            bool safe = (character >= 'a' && character <= 'z')
                || (character >= 'A' && character <= 'Z')
                || (character >= '0' && character <= '9')
                || character == '/'
                || character == '-'
                || character == '_'
                || character == '.'
                || character == '~';

            if( safe == true )
            {
                address += static_cast<Char>(character);

                continue;
            }

            uint32_t highNibble = character >> 4;
            uint32_t lowNibble = character & 0x0F;
            address += '%';
            address += hex[highNibble];
            address += hex[lowNibble];
        }

        WString url;
        if( Helper::Win32Utf8ToUnicode( address, &url ) == false )
        {
            return false;
        }

        m_protectedContent = SECURE_SERVICE()
            ->hasProtectionHeader( header, size );

        m_contentURL = url;

        if( this->navigate_( url ) == false )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    HRESULT Win32WebViewPlatformService::configureContentRequests_( ICoreWebView2_3 * _mapping )
    {
        if( m_contentFilter != nullptr )
        {
            return S_OK;
        }

        // WebView2 serves folder mappings before WebResourceRequested can run.
        HRESULT result = _mapping->ClearVirtualHostNameToFolderMapping( Detail::LOCAL_CONTENT_HOST );

        if( FAILED( result ) == true )
        {
            return result;
        }

        ICoreWebView2_22Ptr filters;
        result = m_browser.As( &filters );

        if( FAILED( result ) == true )
        {
            return result;
        }

        result = filters->AddWebResourceRequestedFilterWithRequestSourceKinds( Detail::LOCAL_CONTENT_FILTER, COREWEBVIEW2_WEB_RESOURCE_CONTEXT_ALL, COREWEBVIEW2_WEB_RESOURCE_REQUEST_SOURCE_KINDS_ALL );

        if( FAILED( result ) == true )
        {
            return result;
        }

        WeakPlatformServicePtr weak = m_weak;

        result = filters->add_WebResourceRequested( Microsoft::WRL::Callback<ICoreWebView2WebResourceRequestedEventHandler>(
            [weak]( ICoreWebView2 * _sender, ICoreWebView2WebResourceRequestedEventArgs * _arguments ) -> HRESULT
            {
                MENGINE_UNUSED( _sender );

                Win32WebViewPlatformService * platform = weak->get();

                if( platform == nullptr )
                {
                    return S_OK;
                }

                if( platform->m_protectedContent == false )
                {
                    return S_OK;
                }

                HRESULT response = Helper::serveWin32WebViewContent( platform->m_environment.Get(), _arguments, platform->m_folder );

                return response;
            } ).Get(), &m_contentRequestToken );

        if( FAILED( result ) == true )
        {
            filters->RemoveWebResourceRequestedFilterWithRequestSourceKinds( Detail::LOCAL_CONTENT_FILTER, COREWEBVIEW2_WEB_RESOURCE_CONTEXT_ALL, COREWEBVIEW2_WEB_RESOURCE_REQUEST_SOURCE_KINDS_ALL );

            return result;
        }

        m_contentFilter = filters;

        return S_OK;
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::removeContentRequests_()
    {
        if( m_contentFilter == nullptr )
        {
            return;
        }

        m_contentFilter->remove_WebResourceRequested( m_contentRequestToken );
        m_contentFilter->RemoveWebResourceRequestedFilterWithRequestSourceKinds( Detail::LOCAL_CONTENT_FILTER, COREWEBVIEW2_WEB_RESOURCE_CONTEXT_ALL, COREWEBVIEW2_WEB_RESOURCE_REQUEST_SOURCE_KINDS_ALL );
        m_contentFilter.Reset();
    }
    //////////////////////////////////////////////////////////////////////////
    bool Win32WebViewPlatformService::navigate_( const WString & _url )
    {
        m_url = _url;

        if( m_browserReady == false )
        {
            if( m_window == nullptr )
            {
                return false;
            }

            return true;
        }

        if( MENGINE_WPATH_EMPTY( m_folder ) == false )
        {
            ICoreWebView2_3Ptr mapping;
            HRESULT queried = m_browser.As( &mapping );

            if( FAILED( queried ) == true )
            {
                return false;
            }

            HRESULT mapped;
            if( m_protectedContent == true )
            {
                mapped = this->configureContentRequests_( mapping.Get() );
            }
            else
            {
                this->removeContentRequests_();

                mapped = mapping->SetVirtualHostNameToFolderMapping( Detail::LOCAL_CONTENT_HOST, m_folder, COREWEBVIEW2_HOST_RESOURCE_ACCESS_KIND_DENY );
            }

            if( FAILED( mapped ) == true )
            {
                LOGGER_ERROR( "cannot configure WebView2 content (0x%08lX)"
                    , static_cast<ULONG>(mapped)
                );

                return false;
            }
        }

        m_allowedURL = _url;
        const WChar * address = _url.c_str();
        HRESULT result = m_browser->Navigate( address );

        if( FAILED( result ) == true )
        {
            m_allowedURL.clear();

            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool Win32WebViewPlatformService::openURL( const String & _url )
    {
        WString url;
        if( Helper::Win32Utf8ToUnicode( _url, &url ) == false )
        {
            return false;
        }

        const WChar * address = url.c_str();

        if( Detail::isHTTPS( address, false ) == false )
        {
            return false;
        }

        if( this->navigate_( url ) == false )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::reload()
    {
        if( m_browser == nullptr )
        {
            return;
        }

        LPWSTR source = nullptr;
        HRESULT result = m_browser->get_Source( &source );

        if( FAILED( result ) == true )
        {
            m_browser->Reload();

            return;
        }

        if( source == nullptr )
        {
            m_browser->Reload();

            return;
        }

        m_allowedURL = source;
        ::CoTaskMemFree( source );

        HRESULT reloaded = m_browser->Reload();

        if( FAILED( reloaded ) == true )
        {
            m_allowedURL.clear();
        }
    }
    //////////////////////////////////////////////////////////////////////////
    bool Win32WebViewPlatformService::goBack()
    {
        if( m_browser == nullptr )
        {
            return false;
        }

        BOOL available = FALSE;
        m_browser->get_CanGoBack( &available );

        if( available == FALSE )
        {
            return false;
        }

        HRESULT result = m_browser->GoBack();

        if( FAILED( result ) == true )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool Win32WebViewPlatformService::goForward()
    {
        if( m_browser == nullptr )
        {
            return false;
        }

        BOOL available = FALSE;
        m_browser->get_CanGoForward( &available );

        if( available == FALSE )
        {
            return false;
        }

        HRESULT result = m_browser->GoForward();

        if( FAILED( result ) == true )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool Win32WebViewPlatformService::sendJSON( const jpp::object & _message )
    {
        if( m_browser == nullptr )
        {
            return false;
        }

        if( m_localDocument == false )
        {
            return false;
        }

        if( _message.is_type_object() == false )
        {
            return false;
        }

        if( WEBVIEW_BRIDGE_SERVICE()
            ->isDocumentReady() == false )
        {
            return false;
        }

        jpp::object message = jpp::copy( _message );
        uint64_t generation = WEBVIEW_BRIDGE_SERVICE()
            ->getDocumentGeneration();
        String number = Helper::stringUInt64( generation );
        message.set( "generation", number );

        String json;
        if( Helper::writeJSONStringCompact( message, &json ) == false )
        {
            return false;
        }

        WString text;
        if( Helper::Win32Utf8ToUnicode( json, &text ) == false )
        {
            return false;
        }

        const WChar * data = text.c_str();
        HRESULT result = m_browser->PostWebMessageAsJson( data );

        if( FAILED( result ) == true )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    jpp::object Win32WebViewPlatformService::getCapabilities() const
    {
        jpp::object capabilities = jpp::make_object();
        capabilities.set( "snapshot", true );
        capabilities.set( "persistentStorage", true );
        capabilities.set( "localOrigin", "https://mengine.localhost" );

        return capabilities;
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::takeSnapshot( const LambdaSnapshot & _callback )
    {
        if( m_browser == nullptr )
        {
            Data empty;
            _callback( empty, 0, 0 );

            return;
        }

        if( m_snapshots.size() >= Detail::MAX_SNAPSHOTS )
        {
            Data empty;
            _callback( empty, 0, 0 );

            return;
        }

        IStreamPtr stream;
        HRESULT created = ::CreateStreamOnHGlobal( nullptr, TRUE, &stream );

        if( FAILED( created ) == true )
        {
            Data empty;
            _callback( empty, 0, 0 );

            return;
        }

        uint64_t id = ++m_snapshotSequence;
        m_snapshots.emplace( id, _callback );

        WeakPlatformServicePtr weak = m_weak;

        RECT bounds{};
        ::GetClientRect( m_window, &bounds );

        HRESULT result = m_browser->CapturePreview( COREWEBVIEW2_CAPTURE_PREVIEW_IMAGE_FORMAT_PNG, stream.Get(), Microsoft::WRL::Callback<ICoreWebView2CapturePreviewCompletedHandler>(
            [weak, stream, id, bounds]( HRESULT _result ) -> HRESULT
            {
                Win32WebViewPlatformService * platform = weak->get();

                if( platform == nullptr )
                {
                    return S_OK;
                }

                MapSnapshots::iterator it = platform->m_snapshots.find( id );

                if( it == platform->m_snapshots.end() )
                {
                    return S_OK;
                }

                LambdaSnapshot callback = it->second;
                platform->m_snapshots.erase( it );

                Data data;

                if( SUCCEEDED( _result ) == true )
                {
                    Detail::readSnapshot( stream.Get(), &data );
                }

                uint32_t width = static_cast<uint32_t>(bounds.right);
                uint32_t height = static_cast<uint32_t>(bounds.bottom);
                callback( data, width, height );

                return S_OK;
            } ).Get() );

        if( FAILED( result ) == true )
        {
            m_snapshots.erase( id );

            Data empty;
            _callback( empty, 0, 0 );
        }
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::setExternalNavigationCallback( const LambdaExternalNavigation & _callback )
    {
        m_externalNavigation = _callback;
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::closeBrowser_()
    {
        m_browserReady = false;
        m_allowedURL.clear();

        if( m_weak != nullptr )
        {
            m_weak->reset();
        }

        this->cancelDocument_();

        this->removeContentRequests_();

        if( m_controller != nullptr )
        {
            m_controller->Close();
        }

        m_browser.Reset();
        m_controller.Reset();
        m_environment.Reset();
        m_weak.Reset();
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::recreateBrowser()
    {
        if( m_window == nullptr )
        {
            return;
        }

        this->closeBrowser_();
        this->createBrowser_();
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32WebViewPlatformService::close()
    {
        this->closeBrowser_();

        if( m_overlay != nullptr )
        {
            ::DestroyWindow( m_overlay );

            m_overlay = nullptr;
        }

        if( m_overlayFont != nullptr )
        {
            ::DeleteObject( m_overlayFont );

            m_overlayFont = nullptr;
        }

        m_overlayDPI = 0;
        m_overlayVisible = false;

        m_window = nullptr;
    }
    //////////////////////////////////////////////////////////////////////////
    bool Win32WebViewPlatformService::onWebViewBridgeSenderSendJSON( const jpp::object & _message )
    {
        if( this->sendJSON( _message ) == false )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
}
