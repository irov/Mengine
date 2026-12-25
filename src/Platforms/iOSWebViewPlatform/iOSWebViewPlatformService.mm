#include "iOSWebViewPlatformService.h"

#import "Platforms/AppleWebViewPlatform/AppleWebViewController.h"

//////////////////////////////////////////////////////////////////////////
SERVICE_FACTORY( WebViewPlatformService, Mengine::iOSWebViewPlatformService );
//////////////////////////////////////////////////////////////////////////
namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    iOSWebViewPlatformService::iOSWebViewPlatformService()
        : m_window( nil )
    {
    }
    //////////////////////////////////////////////////////////////////////////
    iOSWebViewPlatformService::~iOSWebViewPlatformService()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    bool iOSWebViewPlatformService::attachScene( UIWindowScene * _scene )
    {
        if( _scene == nil )
        {
            return false;
        }

        if( m_window != nil )
        {
            return false;
        }

        if( this->createBrowser_() == false )
        {
            return false;
        }

        m_window = [[UIWindow alloc] initWithWindowScene:_scene];
        m_window.rootViewController = m_controller;
        [m_window makeKeyAndVisible];

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    UIWindow * iOSWebViewPlatformService::getUIWindow() const
    {
        return m_window;
    }
    //////////////////////////////////////////////////////////////////////////
    void iOSWebViewPlatformService::_closeWindow()
    {
        m_window.hidden = YES;
        m_window.rootViewController = nil;
        m_window = nil;
    }
    //////////////////////////////////////////////////////////////////////////
}
