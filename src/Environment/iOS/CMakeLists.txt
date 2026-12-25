MENGINE_PROJECT(iOSEnvironment)

ADD_FILTER(
src    
    iOSAttribution.h
    iOSAttribution.mm
    iOSDetail.h
    iOSDetail.mm
    iOSToastView.h
    iOSToastView.mm
	
	iOSLog.h
	iOSLog.mm
    
    iOSApplication.h
    iOSApplication.mm
    
    iOSKernelServiceInterface.h

    iOSKernelService.h
    iOSKernelService.mm
    
    iOSEnvironmentService.h
    iOSEnvironmentService.mm

    iOSConsentFlowUserGeography.h
    
    iOSAppTrackingAuthorization.h
    iOSAppTrackingTransparencyParam.h
    iOSAppTrackingTransparencyParam.mm

    iOSTransparencyConsentParam.h
    iOSTransparencyConsentParam.mm

    iOSUserParam.h
    iOSUserParam.mm

    iOSAdRevenueParam.h
    iOSAdRevenueParam.mm
    
    iOSAdFormat.h
    iOSAdFormat.mm
    
    iOSAnalytics.h
    iOSAnalytics.mm
    
    iOSAnalyticsEventCategory.h
    
    iOSNetwork.h
    iOSNetwork.mm
    
    iOSUIMainApplicationDelegateInterface.h

    iOSUIBaseApplicationDelegate.h
    iOSUIBaseApplicationDelegate.mm
    
    iOSPluginUserIdDelegateInterface.h
    iOSPluginAdRevenueDelegateInterface.h
    iOSPluginInterface.h
    iOSPluginAppTrackingTransparencyDelegateInterface.h
    iOSPluginTransparencyConsentDelegateInterface.h
    iOSPluginTransparencyConsentProviderInterface.h
    iOSPluginLoggerDelegateInterface.h
	iOSPluginConfigDelegateInterface.h
    iOSPluginAnalyticDelegateInterface.h
    iOSPluginAttributionDelegateInterface.h

    iOSSafeAreaProviderInterface.h
    iOSPlatformServiceExtensionInterface.h
    iOSRenderPlatformServiceExtensionInterface.h
    iOSWebViewPlatformServiceExtensionInterface.h
)

ADD_MENGINE_LIBRARY(Environment)

ADD_MENGINE_APPLE_FRAMEWORK(AdSupport)
ADD_MENGINE_APPLE_FRAMEWORK(AppTrackingTransparency)
ADD_MENGINE_APPLE_FRAMEWORK(Network)
