#pragma once

#include "Kernel/MixerSoundBufferStream.h"

#include "Config/Atomic.h"

namespace Mengine
{
    class AAudioSoundBufferStream
        : public MixerSoundBufferStream
    {
        DECLARE_FACTORABLE( AAudioSoundBufferStream );

    public:
        AAudioSoundBufferStream();
        ~AAudioSoundBufferStream() override;

    public:
        bool playSource( bool _looped, float _position ) override;
        void stopSource() override;
        void pauseSource() override;

    public:
        bool updateSoundBuffer() override;

    private:
        AtomicBool m_playFailed;
    };
}
