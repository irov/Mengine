MENGINE_PROJECT(iOSFirebaseCrashlyticsPlugin)

OPTION(MENGINE_FIREBASE_CRASHLYTICS_UPLOAD_SYMBOLS "Enable uploading symbols to Firebase Crashlytics" ${MENGINE_BUILD_TYPE_RELEASE})

ADD_FILTER(
src
    iOSFirebaseCrashlyticsInterface.h

    iOSFirebaseCrashlyticsANRMonitor.h
    iOSFirebaseCrashlyticsANRMonitor.mm

    iOSFirebaseCrashlyticsPlugin.h
    iOSFirebaseCrashlyticsPlugin.mm
)

ADD_MENGINE_PLUGIN(MENGINE_PLUGIN_IOS_FIREBASE_CRASHLYTICS)

ADD_MENGINE_APPLE_APPLICATION_DELEGATE("iOSFirebaseCrashlyticsPlugin")

ADD_MENGINE_SWIFT_PACKAGE("FirebaseCrashlytics" "https://github.com/firebase/firebase-ios-sdk.git" "13.3.0")

if(MENGINE_FIREBASE_CRASHLYTICS_UPLOAD_SYMBOLS)
    MESSAGE(STATUS "Firebase Crashlytics symbols upload is enabled.")

    get_filename_component(FIREBASE_CONFIG_NAME "${MENGINE_APPLICATION_DEPLOY_FIREBASE}" NAME)

    ADD_MENGINE_CRASHLYTICS_SCRIPT_PHASE("${FIREBASE_CONFIG_NAME}")
endif()

TARGET_LINK_LIBRARIES(${PROJECT_NAME} iOSFirebasePlugin)
