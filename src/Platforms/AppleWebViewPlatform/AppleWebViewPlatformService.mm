#include "AppleWebViewPlatformService.h"

#include "Interface/WebViewBridgeServiceInterface.h"

#import "AppleWebViewController.h"

#import "Environment/Apple/AppleString.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    AppleWebViewPlatformService::AppleWebViewPlatformService()
        : m_controller( nil )
    {
    }
    //////////////////////////////////////////////////////////////////////////
    AppleWebViewPlatformService::~AppleWebViewPlatformService()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    bool AppleWebViewPlatformService::_initializeService()
    {
        //Empty

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void AppleWebViewPlatformService::_finalizeService()
    {
        m_externalNavigation = nullptr;
        m_contentFailure = nullptr;
        this->close();
    }
    //////////////////////////////////////////////////////////////////////////
    void AppleWebViewPlatformService::setContentFailureCallback( const LambdaContentFailure & _callback )
    {
        m_contentFailure = _callback;
        [m_controller setContentFailure:_callback];
    }
    //////////////////////////////////////////////////////////////////////////
    WKWebView * AppleWebViewPlatformService::getWKWebView() const
    {
        WKWebView * browser = m_controller.m_webView;

        return browser;
    }
    //////////////////////////////////////////////////////////////////////////
    bool AppleWebViewPlatformService::openContent( const FileGroupInterfacePtr & _fileGroup, const FilePath & _entry )
    {
        if( [m_controller openContent:_fileGroup entry:_entry] == NO )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool AppleWebViewPlatformService::openURL( const String & _url )
    {
        NSString * url = [AppleString NSStringFromString:_url];

        if( [m_controller openURL:url] == NO )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void AppleWebViewPlatformService::reload()
    {
        [m_controller reload];
    }
    //////////////////////////////////////////////////////////////////////////
    bool AppleWebViewPlatformService::goBack()
    {
        if( [m_controller goBack] == NO )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool AppleWebViewPlatformService::goForward()
    {
        if( [m_controller goForward] == NO )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool AppleWebViewPlatformService::sendJSON( const jpp::object & _message )
    {
        if( [m_controller sendJSON:_message] == NO )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    jpp::object AppleWebViewPlatformService::getCapabilities() const
    {
        jpp::object capabilities = jpp::make_object();
        capabilities.set( "snapshot", true );
        capabilities.set( "persistentStorage", true );
        capabilities.set( "localOrigin", "mengine://localhost" );

        return capabilities;
    }
    //////////////////////////////////////////////////////////////////////////
    void AppleWebViewPlatformService::takeSnapshot( const LambdaSnapshot & _callback )
    {
        if( m_controller == nil )
        {
            Data data;
            _callback( data, 0, 0 );

            return;
        }

        [m_controller takeSnapshot:_callback];
    }
    //////////////////////////////////////////////////////////////////////////
    void AppleWebViewPlatformService::setExternalNavigationCallback( const LambdaExternalNavigation & _callback )
    {
        m_externalNavigation = _callback;
        [m_controller setExternalNavigation:_callback];
    }
    //////////////////////////////////////////////////////////////////////////
    void AppleWebViewPlatformService::close()
    {
        [m_controller close];
        m_controller = nil;

        this->_closeWindow();

        WEBVIEW_BRIDGE_SERVICE()
            ->setSender( nullptr );
    }
    //////////////////////////////////////////////////////////////////////////
    bool AppleWebViewPlatformService::onWebViewBridgeSenderSendJSON( const jpp::object & _message )
    {
        if( this->sendJSON( _message ) == false )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool AppleWebViewPlatformService::createBrowser_()
    {
        m_controller = [[AppleWebViewController alloc] init];

        if( [m_controller initializeBrowser] == NO )
        {
            this->close();

            return false;
        }

        [m_controller setExternalNavigation:m_externalNavigation];
        [m_controller setContentFailure:m_contentFailure];

        WebViewBridgeSenderInterfacePtr sender = WebViewBridgeSenderInterfacePtr::from( this );

        WEBVIEW_BRIDGE_SERVICE()
            ->setSender( sender );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
}
