MENGINE_PROJECT(MacOSEnvironment)

ADD_FILTER(
src
    MacOSDetail.h
    MacOSDetail.mm

    MacOSLog.h
    MacOSLog.mm

    MacOSUtils.h
    MacOSUtils.mm

    MacOSWorkspace.h
    MacOSWorkspace.mm

    MacOSApplication.h
    MacOSApplication.mm

    MacOSEnvironmentService.h
    MacOSEnvironmentService.mm

    MacOSMainApplicationDelegateInterface.h
    MacOSProxyApplicationDelegateInterface.h
    MacOSPlatformServiceExtensionInterface.h
    MacOSRenderPlatformServiceExtensionInterface.h
    MacOSWebViewPlatformServiceExtensionInterface.h
)

ADD_MENGINE_LIBRARY(Environment)
