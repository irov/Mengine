#pragma once

#include "Interface/WebViewPlatformServiceInterface.h"
#include "Interface/WebViewBridgeSenderInterface.h"

#include "AppleWebViewPlatformServiceExtensionInterface.h"

#include "Kernel/ServiceBase.h"

@class AppleWebViewController;

namespace Mengine
{
    class AppleWebViewPlatformService
        : public ServiceBase<WebViewPlatformServiceInterface>
        , public WebViewBridgeSenderInterface
        , public AppleWebViewPlatformServiceExtensionInterface
    {
        DECLARE_UNKNOWABLE();

    public:
        AppleWebViewPlatformService();
        ~AppleWebViewPlatformService() override;

    public:
        bool _initializeService() override;
        void _finalizeService() override;

    public:
        void setContentFailureCallback( const LambdaContentFailure & _callback ) override;
        WKWebView * getWKWebView() const override;

    public:
        bool openContent( const FileGroupInterfacePtr & _fileGroup, const FilePath & _entry ) override;
        bool openURL( const String & _url ) override;
        void reload() override;
        bool goBack() override;
        bool goForward() override;
        bool sendJSON( const jpp::object & _message ) override;
        jpp::object getCapabilities() const override;
        void takeSnapshot( const LambdaSnapshot & _callback ) override;
        void setExternalNavigationCallback( const LambdaExternalNavigation & _callback ) override;
        void close() override;

    protected:
        bool onWebViewBridgeSenderSendJSON( const jpp::object & _message ) override;

    protected:
        bool createBrowser_();

    protected:
        virtual void _closeWindow() = 0;

    protected:
        AppleWebViewController * m_controller;
        LambdaExternalNavigation m_externalNavigation;
        LambdaContentFailure m_contentFailure;
    };
}
