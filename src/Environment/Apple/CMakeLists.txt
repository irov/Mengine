MENGINE_PROJECT(AppleEnvironment)

ADD_FILTER(
src
    AppleIncluder.h

    AppleLog.h
    AppleLog.mm
    AppleLogRecordParam.h
    AppleLogRecordParam.mm
    AppleDetail.h
    AppleDetail.mm
    AppleFile.h
    AppleFile.mm
    AppleBundle.h
    AppleBundle.mm
    AppleString.h
    AppleString.mm

    AppleISO8601Date.h
    AppleISO8601Date.mm

    AppleUserDefaults.h
    AppleUserDefaults.mm

    AppleKeyChain.h
    AppleKeyChain.mm

    AppleSemaphore.h
    AppleSemaphore.mm
    AppleSemaphoreListenerNSProxy.h
    AppleSemaphoreListenerNSProxy.mm
    AppleSemaphoreService.h
    AppleSemaphoreService.mm

    AppleKernelServiceInterface.h

    AppleKernelService.h
    AppleKernelService.mm

    AppleSemaphoreListenerInterface.h

    AppleFactorablePtr.h
    AppleFactorablePtr.mm
)

if(MENGINE_RUNTIME_NATIVE AND MENGINE_PLATFORM)
    ADD_FILTER(
    src
        AppleGameControllerInput.h
        AppleGameControllerInput.mm
    )
endif()

ADD_MENGINE_LIBRARY(Environment)

if(MENGINE_RUNTIME_NATIVE AND MENGINE_PLATFORM)
    ADD_MENGINE_APPLE_FRAMEWORK(GameController)
endif()
