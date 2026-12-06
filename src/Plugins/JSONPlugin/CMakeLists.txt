MENGINE_PROJECT(JSONPlugin)

ADD_FILTER(
src
    JSONInterface.h

    JSONPlugin.h
    JSONPlugin.cpp
    JSONPlugin.def

    JSONService.h
    JSONService.cpp

    ResourceJSON.cpp
    ResourceJSON.h

    JSONSetting.cpp
    JSONSetting.h
    JSONSettingPrototypeGenerator.cpp
    JSONSettingPrototypeGenerator.h

    JSONConfig.cpp
    JSONConfig.h
)

ADD_FILTER(
Metabuf
    MetabufLoaderResourceJSON.cpp
    MetabufLoaderResourceJSON.h
)

add_definitions(-DMETABUF_EXTERNAL_ALLOCATOR)

INCLUDE_DIRECTORIES(${THIRDPARTY_DIR}/metabuf/include)

if(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    ADD_FILTER(
    embedding
        AssertionJSONCircularReference.cpp
        AssertionJSONCircularReference.h
        AssertionJSONKey.cpp
        AssertionJSONKey.h

        JSONScriptEmbedding.cpp
        JSONScriptEmbedding.h
        )

    INCLUDE_DIRECTORIES(${THIRDPARTY_DIR}/pybind/include)
endif()

INCLUDE_DIRECTORIES(${THIRDPARTY_DIR}/jansson/include)
INCLUDE_DIRECTORIES(${THIRDPARTY_DIR}/jpp/include)

ADD_MENGINE_PLUGIN(MENGINE_PLUGIN_JSON)

if(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    TARGET_LINK_LIBRARIES(${PROJECT_NAME} PythonEnvironment)
endif()

TARGET_LINK_LIBRARIES(${PROJECT_NAME} Kernel)

TARGET_LINK_LIBRARIES(${PROJECT_NAME} Metacode)
TARGET_LINK_LIBRARIES(${PROJECT_NAME} ${THIRDPARTY_LIB_DIR}/${MENGINE_LIB_PREFIX}metabuf${MENGINE_LIB_SUFFIX})

TARGET_LINK_LIBRARIES(${PROJECT_NAME} ${THIRDPARTY_LIB_DIR}/${MENGINE_LIB_PREFIX}jpp${MENGINE_LIB_SUFFIX})
TARGET_LINK_LIBRARIES(${PROJECT_NAME} ${THIRDPARTY_LIB_DIR}/${MENGINE_LIB_PREFIX}json${MENGINE_LIB_SUFFIX})
TARGET_LINK_LIBRARIES(${PROJECT_NAME} ${THIRDPARTY_LIB_DIR}/${MENGINE_LIB_PREFIX}jansson${MENGINE_LIB_SUFFIX})
