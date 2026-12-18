#pragma once

#include "Interface/ScriptEmbeddingInterface.h"

namespace Mengine
{
    class YouTubePlayablesScriptEmbedding
        : public ScriptEmbeddingInterface
    {
        DECLARE_FACTORABLE( YouTubePlayablesScriptEmbedding );

    public:
        bool embed( pybind::kernel_interface * _kernel ) override;
        void eject( pybind::kernel_interface * _kernel ) override;
    };
}
