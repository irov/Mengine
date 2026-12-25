MENGINE_PROJECT(AppleWebViewPlatform)

ADD_FILTER(
src
    AppleWebViewApplication.h
    AppleWebViewApplication.mm
    AppleWebViewApplicationHostInterface.h
    AppleWebViewController.h
    AppleWebViewController.mm
    AppleWebViewMCPApplicationInterface.h
    AppleWebViewPlatformService.h
    AppleWebViewPlatformService.mm
    AppleWebViewPlatformServiceExtensionInterface.h
)

ADD_MENGINE_LIBRARY(Platforms)
TARGET_LINK_LIBRARIES(${PROJECT_NAME} Kernel WebViewBridgeService AppleEnvironment "-framework WebKit")
IF(MENGINE_TARGET_MACOS)
    TARGET_LINK_LIBRARIES(${PROJECT_NAME} "-framework AppKit" "-framework QuartzCore")
ELSE()
    TARGET_LINK_LIBRARIES(${PROJECT_NAME} "-framework UIKit")
ENDIF()
