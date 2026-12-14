#pragma once

#include "Kernel/Mixin.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    // Android forwards ComponentCallbacks2.onTrimMemory levels unchanged.
    enum ETrimMemoryLevel : int32_t
    {
        TRIM_MEMORY_RUNNING_MODERATE = 5,
        TRIM_MEMORY_RUNNING_LOW = 10,
        TRIM_MEMORY_RUNNING_CRITICAL = 15,
        TRIM_MEMORY_UI_HIDDEN = 20,
        TRIM_MEMORY_BACKGROUND = 40,
        TRIM_MEMORY_MODERATE = 60,
        TRIM_MEMORY_COMPLETE = 80
    };
    //////////////////////////////////////////////////////////////////////////
    class ApplicationLifecycleInterface
        : public Mixin
    {
    public:
        virtual void onApplicationDidBecomeActive() = 0;
        virtual void onApplicationWillEnterForeground() = 0;
        virtual void onApplicationDidEnterBackground() = 0;
        virtual void onApplicationWillResignActive() = 0;
        virtual void onApplicationWillTerminate() = 0;
        virtual void onApplicationDidReceiveMemoryWarning() = 0;
        virtual void onApplicationDidReceiveTrimMemory( int32_t _level ) = 0;
    };
    //////////////////////////////////////////////////////////////////////////
}
