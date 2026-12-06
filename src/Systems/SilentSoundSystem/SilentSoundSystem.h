#pragma once

#include "Interface/SoundSystemInterface.h"
#include "Interface/FactoryInterface.h"

#include "SilentSoundBuffer.h"
#include "SilentSoundSource.h"

#include "Kernel/ServiceBase.h"

namespace Mengine
{
    class SilentSoundSystem
        : public ServiceBase<SoundSystemInterface>
    {
        DECLARE_FACTORABLE( SilentSoundSystem );

    public:
        SilentSoundSystem();
        ~SilentSoundSystem() override;

    public:
        const ServiceRequiredList & requiredServices() const override;
        bool _initializeService() override;
        void _finalizeService() override;

    public:
        void update() override;

    public:
        bool isSilent() const override;

    public:
        SoundSourceInterfacePtr createSoundSource( bool _isHeadMode, const SoundBufferInterfacePtr & _sample, const DocumentInterfacePtr & _doc ) override;
        SoundBufferInterfacePtr createSoundBuffer( const SoundDecoderInterfacePtr & _soundDecoder, bool _streamable, const DocumentInterfacePtr & _doc ) override;

    protected:
        FactoryInterfacePtr m_factorySilentSoundBuffer;
        FactoryInterfacePtr m_factorySilentSoundSource;
    };
}
