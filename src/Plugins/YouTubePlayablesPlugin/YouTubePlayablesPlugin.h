#pragma once

#include "Kernel/PluginBase.h"

#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
#   include "YouTubePlayablesScriptEmbedding.h"
#endif

namespace Mengine
{
    class YouTubePlayablesPlugin
        : public PluginBase
        , protected EXTEND_EMBEDDABLE( YouTubePlayablesScriptEmbedding )
    {
    public:
        PLUGIN_DECLARE( "YouTubePlayables" );
        DECLARE_EMBEDDABLE();
    };
}
