MENGINE_PROJECT(TTFPlugin)

ADD_FILTER(
src
    TTFIncluder.h
    TTFPlugin.h
    TTFPlugin.cpp
    TTFPlugin.def
    TTFInterface.h
    TTFFont.h
    TTFFont.cpp
    TTFFontSettingsInterface.h
    TTFFontSettings.h
    TTFFontSettings.cpp
    TTFFontGlyph.h
    TTFFontGlyph.cpp
    TTFFontConfigLoader.h
    TTFFontConfigLoader.cpp
    TTFFontGlyphConfigLoader.h
    TTFFontGlyphConfigLoader.cpp
    TTFFontValidator.h
    TTFFontValidator.cpp
    TTFFontGlyphValidator.h
    TTFFontGlyphValidator.cpp
    TTFDataInterface.h
    TTFData.h
    TTFData.cpp
    TTFDataflow.h
    TTFDataflow.cpp
    TTFAtlasService.h
    TTFAtlasService.cpp
    TTFFontPrototypeGenerator.h
    TTFFontPrototypeGenerator.cpp
    TTFFontGlyphPrototypeGenerator.h
    TTFFontGlyphPrototypeGenerator.cpp
    TTFFontTextureGlyphProvider.h
    TTFFontTextureGlyphProvider.cpp
)

INCLUDE_DIRECTORIES(${THIRDPARTY_DIR}/freetype/include)
INCLUDE_DIRECTORIES(${THIRDPARTY_DIR}/harfbuzz/src)

ADD_MENGINE_PLUGIN(MENGINE_PLUGIN_TTF)

TARGET_LINK_LIBRARIES(${PROJECT_NAME} ${THIRDPARTY_LIB_DIR}/${MENGINE_LIB_PREFIX}harfbuzz${MENGINE_LIB_SUFFIX})

TARGET_LINK_LIBRARIES(${PROJECT_NAME} ${THIRDPARTY_LIB_DIR}/${MENGINE_LIB_PREFIX}freetype${MENGINE_LIB_SUFFIX})

if(WIN32)
    TARGET_LINK_LIBRARIES(${PROJECT_NAME} ${THIRDPARTY_LIB_DIR}/${MENGINE_LIB_PREFIX}zs${MENGINE_DEPENDENCIES_DEBUG_SUFFIX}${MENGINE_LIB_SUFFIX})
else()
    TARGET_LINK_LIBRARIES(${PROJECT_NAME} ${THIRDPARTY_LIB_DIR}/${MENGINE_LIB_PREFIX}z${MENGINE_LIB_SUFFIX})
endif()

TARGET_LINK_LIBRARIES(${PROJECT_NAME} Kernel)
