#include "MacOSWebViewPlatformService.h"

#include "Kernel/ConfigHelper.h"
#include "Kernel/Resolution.h"

#import "Platforms/AppleWebViewPlatform/AppleWebViewController.h"

#import "Environment/Apple/AppleDetail.h"

//////////////////////////////////////////////////////////////////////////
SERVICE_FACTORY( WebViewPlatformService, Mengine::MacOSWebViewPlatformService );
//////////////////////////////////////////////////////////////////////////
namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    MacOSWebViewPlatformService::MacOSWebViewPlatformService()
        : m_window( nil )
        , m_keyMonitor( nil )
    {
    }
    //////////////////////////////////////////////////////////////////////////
    MacOSWebViewPlatformService::~MacOSWebViewPlatformService()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    bool MacOSWebViewPlatformService::createWindow( NSString * _title, bool _hidden )
    {
        if( m_window != nil )
        {
            return false;
        }

        Resolution windowResolution = CONFIG_VALUE_RESOLUTION( "Window", "Size", Resolution( 1024, 768 ) );
        NSSize windowSize = [AppleDetail CGSizeFromResolution:windowResolution];

        if( windowSize.width == 0 )
        {
            return false;
        }

        if( windowSize.height == 0 )
        {
            return false;
        }

        NSRect frame = NSMakeRect( 0, 0, windowSize.width, windowSize.height );

        if( this->createBrowser_() == false )
        {
            return false;
        }

        NSView * contentView = m_controller.view;
        contentView.frame = frame;
        m_window = [[NSWindow alloc] initWithContentRect:frame styleMask:NSWindowStyleMaskTitled | NSWindowStyleMaskClosable | NSWindowStyleMaskMiniaturizable | NSWindowStyleMaskResizable backing:NSBackingStoreBuffered defer:NO];
        m_window.releasedWhenClosed = NO;
        m_window.title = _title;
        m_window.contentViewController = m_controller;

        if( HAS_CONFIG( "Window", "MinSize" ) == true )
        {
            Resolution minimumResolution = CONFIG_VALUE_RESOLUTION( "Window", "MinSize", Resolution( 0, 0 ) );
            NSSize minimumSize = [AppleDetail CGSizeFromResolution:minimumResolution];
            m_window.contentMinSize = minimumSize;
        }

        if( _hidden == true )
        {
            CGFloat hiddenPosition = -10000;
            NSPoint origin = NSMakePoint( hiddenPosition, hiddenPosition );
            [m_window setFrameOrigin:origin];
            [m_window orderFront:nil];
        }
        else
        {
            [m_window center];
            [m_window makeKeyAndOrderFront:nil];
        }

        this->addKeyMonitor_();

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    NSWindow * MacOSWebViewPlatformService::getNSWindow() const
    {
        return m_window;
    }
    //////////////////////////////////////////////////////////////////////////
    void MacOSWebViewPlatformService::_closeWindow()
    {
        this->removeKeyMonitor_();

        m_window.delegate = nil;
        [m_window orderOut:nil];
        m_window.contentViewController = nil;
        [m_window close];
        m_window = nil;
    }
    //////////////////////////////////////////////////////////////////////////
    void MacOSWebViewPlatformService::addKeyMonitor_()
    {
        // WKWebView offers shortcuts to the page before the main menu, and the page bridge cancels them.
        m_keyMonitor = [NSEvent addLocalMonitorForEventsMatchingMask:NSEventMaskKeyDown handler:^NSEvent *(NSEvent * _event) {
            NSMenu * applicationMenu = NSApp.mainMenu.itemArray.firstObject.submenu;

            if( [applicationMenu performKeyEquivalent:_event] == YES )
            {
                return nil;
            }

            return _event;
        }];
    }
    //////////////////////////////////////////////////////////////////////////
    void MacOSWebViewPlatformService::removeKeyMonitor_()
    {
        if( m_keyMonitor == nil )
        {
            return;
        }

        [NSEvent removeMonitor:m_keyMonitor];
        m_keyMonitor = nil;
    }
    //////////////////////////////////////////////////////////////////////////
}
