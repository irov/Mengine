#include "SilentSoundSystem.h"

#include "Interface/ThreadSystemInterface.h"
#include "Interface/TimelineServiceInterface.h"

#include "Kernel/FactoryPool.h"
#include "Kernel/AssertionFactory.h"

//////////////////////////////////////////////////////////////////////////
SERVICE_FACTORY( SilentSoundSystem, Mengine::SilentSoundSystem );
//////////////////////////////////////////////////////////////////////////
namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    SilentSoundSystem::SilentSoundSystem()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    SilentSoundSystem::~SilentSoundSystem()
    {

    }
    //////////////////////////////////////////////////////////////////////////
    const ServiceRequiredList & SilentSoundSystem::requiredServices() const
    {
        static const ServiceRequiredList required = {
            SERVICE_ID( ThreadSystemInterface ),
            SERVICE_ID( TimelineServiceInterface )
        };

        return required;
    }
    //////////////////////////////////////////////////////////////////////////
    bool SilentSoundSystem::_initializeService()
    {
        m_factorySilentSoundBuffer = Helper::makeFactoryPoolWithMutex<SilentSoundBuffer, 32>( MENGINE_DOCUMENT_FACTORABLE );
        m_factorySilentSoundSource = Helper::makeFactoryPoolWithMutex<SilentSoundSource, 32>( MENGINE_DOCUMENT_FACTORABLE );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void SilentSoundSystem::_finalizeService()
    {
        MENGINE_ASSERTION_FACTORY_EMPTY( m_factorySilentSoundBuffer );
        MENGINE_ASSERTION_FACTORY_EMPTY( m_factorySilentSoundSource );

        m_factorySilentSoundBuffer = nullptr;
        m_factorySilentSoundSource = nullptr;
    }
    //////////////////////////////////////////////////////////////////////////
    void SilentSoundSystem::update()
    {
        //Empty
    }
    //////////////////////////////////////////////////////////////////////////
    bool SilentSoundSystem::isSilent() const
    {
        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    SoundSourceInterfacePtr SilentSoundSystem::createSoundSource( bool _isHeadMode, const SoundBufferInterfacePtr & _buffer, const DocumentInterfacePtr & _doc )
    {
        SilentSoundSourcePtr soundSource = m_factorySilentSoundSource->createObject( _doc );

        soundSource->setHeadMode( _isHeadMode );
        soundSource->setSoundBuffer( _buffer );

        return soundSource;
    }
    //////////////////////////////////////////////////////////////////////////
    SoundBufferInterfacePtr SilentSoundSystem::createSoundBuffer( const SoundDecoderInterfacePtr & _soundDecoder, bool _streamable, const DocumentInterfacePtr & _doc )
    {
        MENGINE_UNUSED( _streamable );

        SilentSoundBufferPtr buffer = m_factorySilentSoundBuffer->createObject( _doc );

        buffer->load( _soundDecoder );

        return buffer;
    }
    //////////////////////////////////////////////////////////////////////////
}
