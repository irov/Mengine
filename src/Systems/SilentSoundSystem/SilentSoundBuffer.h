#pragma once

#include "Interface/SoundBufferInterface.h"

#include "Kernel/Factorable.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    class SilentSoundBuffer
        : public SoundBufferInterface
    {
        DECLARE_FACTORABLE( SilentSoundBuffer );

    public:
        SilentSoundBuffer();
        ~SilentSoundBuffer() override;

    public:
        bool acquireSoundBuffer() override;
        void releaseSoundBuffer() override;

    public:
        bool updateSoundBuffer() override;

    public:
        const SoundDecoderInterfacePtr & getDecoder() const override;

    public:
        void load( const SoundDecoderInterfacePtr & _soundDecoder );
        float getTimeDuration() const;

    private:
        SoundDecoderInterfacePtr m_soundDecoder;
        float m_duration;
    };
    //////////////////////////////////////////////////////////////////////////
    typedef IntrusivePtr<SilentSoundBuffer, SoundBufferInterface> SilentSoundBufferPtr;
    //////////////////////////////////////////////////////////////////////////
}
