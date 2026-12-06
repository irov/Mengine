#pragma once

#include "Kernel/MixerSoundBufferMemory.h"

namespace Mengine
{
    class ALSASoundBufferSilent
        : public MixerSoundBufferMemory
    {
        DECLARE_FACTORABLE( ALSASoundBufferSilent );

    public:
        bool load( const SoundDecoderInterfacePtr & _soundDecoder ) override;
        bool updateSoundBuffer() override;
    };
}
