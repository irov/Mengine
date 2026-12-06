MENGINE_PROJECT(PythonFramework)

ADD_FILTER(
PythonFrameworkPlugin
    PythonFrameworkPlugin.cpp
    PythonFrameworkPlugin.h
)

ADD_FILTER(
ScriptHolder
    ScriptHolder.cpp
    ScriptHolder.h
)

ADD_FILTER(
ScriptableAffectorCallback
    ScriptableAffectorCallback.cpp
    ScriptableAffectorCallback.h
)

ADD_FILTER(
PythonValueFollower
    PythonValueFollower.cpp
    PythonValueFollower.h
    PythonValueFollowerLinear.cpp
    PythonValueFollowerLinear.h
    PythonValueFollowerAcceleration.cpp
    PythonValueFollowerAcceleration.h
)

ADD_FILTER(
PythonHotSpotEventReceiver
    PythonHotSpotEventReceiver.cpp
    PythonHotSpotEventReceiver.h
)

ADD_FILTER(
PyHttpReceiver
    PyHttpReceiver.cpp
    PyHttpReceiver.h
)

ADD_FILTER(
PythonGameEventReceiver
    PythonGameEventReceiver.cpp
    PythonGameEventReceiver.h
)

ADD_FILTER(
PythonSchedule
    PythonScheduleTiming.cpp
    PythonScheduleTiming.h
    PythonSchedulePipe.cpp
    PythonSchedulePipe.h
    PythonScheduleEvent.cpp
    PythonScheduleEvent.h
    DelaySchedulePipe.cpp
    DelaySchedulePipe.h
)

ADD_FILTER(
PythonLayout
    PythonLayoutSizer.cpp
    PythonLayoutSizer.h
    PythonLayoutElementGetter.cpp
    PythonLayoutElementGetter.h
    PythonLayoutElementSetter.cpp
    PythonLayoutElementSetter.h
    PythonLayoutBoxSizer.cpp
    PythonLayoutBoxSizer.h
    PythonLayoutBoxElementGetter.cpp
    PythonLayoutBoxElementGetter.h
    PythonLayoutBoxElementSetter.cpp
    PythonLayoutBoxElementSetter.h
)

ADD_FILTER(
Wrapper
    HelperScriptEmbedding.h
    HelperScriptEmbedding.cpp
    AccountScriptEmbedding.h
    AccountScriptEmbedding.cpp
    SoundScriptEmbedding.h
    SoundScriptEmbedding.cpp
    KernelScriptEmbedding.h
    KernelScriptEmbedding.cpp
    NodeScriptEmbedding.h
    NodeScriptEmbedding.cpp
    ResourceScriptEmbedding.h
    ResourceScriptEmbedding.cpp
    AttributionScriptEmbedding.h
    AttributionScriptEmbedding.cpp
    EngineScriptEmbedding.h
    EngineScriptEmbedding.cpp
    MathScriptEmbedding.h
    MathScriptEmbedding.cpp
    EntityScriptEmbedding.h
    EntityScriptEmbedding.cpp
    ConstsScriptEmbedding.h
    ConstsScriptEmbedding.cpp
    GameScriptEmbedding.h
    GameScriptEmbedding.cpp
    HttpScriptEmbedding.h
    HttpScriptEmbedding.cpp
    EnvironmentScriptEmbedding.h
    EnvironmentScriptEmbedding.cpp
    AmplifierScriptEmbedding.h
    AmplifierScriptEmbedding.cpp
)

ADD_FILTER(
EntityBehavior
    PythonEntityBehavior.h
    PythonEntityBehavior.cpp
    PythonEntityPrototypeGenerator.h
    PythonEntityPrototypeGenerator.cpp
)

ADD_FILTER(
EventReceiver
    PythonEntityEventReceiver.h
    PythonEntityEventReceiver.cpp
    PythonLayerEventReceiver.h
    PythonLayerEventReceiver.cpp
    PythonSceneEventReceiver.h
    PythonSceneEventReceiver.cpp
    PythonMeshEventReceiver.h
    PythonMeshEventReceiver.cpp
    PythonScriptHolderEventReceiver.h
    PythonScriptHolderEventReceiver.cpp
    PythonVirtualAreaEventReceiver.h
    PythonVirtualAreaEventReceiver.cpp
)

ADD_FILTER(
EventableProvider
    PythonEventableProvider.h
    PythonEventableProviderHelper.h
    PythonEventableProviderHelper.cpp
    PythonEntityEventableProvider.h
    PythonEntityEventableProvider.cpp
    PythonLayerEventableProvider.h
    PythonLayerEventableProvider.cpp
    PythonSceneEventableProvider.h
    PythonSceneEventableProvider.cpp
)

ADD_FILTER(
ScriptProviderService
    PythonScriptProviderService.h
    PythonScriptProviderService.cpp
)

ADD_FILTER(
ScriptService
    PythonScriptService.cpp
    PythonScriptService.h
    PythonFileLogger.h
    PythonFileLogger.cpp
    PythonScriptLogger.h
    PythonScriptLogger.cpp
    PythonScriptModule.h
    PythonScriptModule.cpp
    PythonScriptModuleFinder.h
    PythonScriptModuleFinder.cpp
    PythonScriptModuleLoader.h
    PythonScriptModuleLoader.cpp
    
    PythonScriptCodeData.h
    PythonScriptCodeData.cpp
    DataflowPY.h
    DataflowPY.cpp
    DataflowPYZ.h
    DataflowPYZ.cpp
    
    ConstStringHolderPythonString.h
    ConstStringHolderPythonString.cpp
)

INCLUDE_DIRECTORIES(${THIRDPARTY_DIR}/pybind/include)
INCLUDE_DIRECTORIES(${THIRDPARTY_DIR}/libmovie/include)
INCLUDE_DIRECTORIES(${THIRDPARTY_DIR}/xmlsax/include)

ADD_MENGINE_PLUGIN(MENGINE_PLUGIN_PYTHONFRAMEWORK Frameworks)

if(WIN32)
    TARGET_LINK_LIBRARIES(${PROJECT_NAME} ${THIRDPARTY_LIB_DIR}/${MENGINE_LIB_PREFIX}zs${MENGINE_DEPENDENCIES_DEBUG_SUFFIX}${MENGINE_LIB_SUFFIX})
else()
    TARGET_LINK_LIBRARIES(${PROJECT_NAME} ${THIRDPARTY_LIB_DIR}/${MENGINE_LIB_PREFIX}z${MENGINE_LIB_SUFFIX})
endif()

TARGET_LINK_LIBRARIES(${PROJECT_NAME} Kernel)
TARGET_LINK_LIBRARIES(${PROJECT_NAME} PythonEnvironment)
TARGET_LINK_LIBRARIES(${PROJECT_NAME} Engine)
