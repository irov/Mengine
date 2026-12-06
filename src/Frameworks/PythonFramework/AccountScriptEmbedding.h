#pragma once

#include "Interface/ScriptEmbeddingInterface.h"

namespace Mengine
{
    class AccountScriptEmbedding
        : public ScriptEmbeddingInterface
    {
        DECLARE_FACTORABLE( AccountScriptEmbedding );

    public:
        AccountScriptEmbedding();
        ~AccountScriptEmbedding() override;

    public:
        bool embed( pybind::kernel_interface * _kernel ) override;
        void eject( pybind::kernel_interface * _kernel ) override;
    };
}
