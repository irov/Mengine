#include "AAudioSoundSystem.h"

#include "Interface/ThreadSystemInterface.h"
#include "Interface/ThreadServiceInterface.h"
#include "Interface/TimelineServiceInterface.h"

#include "AAudioSoundBufferStream.h"
#include "AAudioSoundMixer.h"
#include "AAudioSoundSource.h"

#include "Kernel/MixerSoundBufferMemory.h"
#include "Kernel/FactoryPool.h"
#include "Kernel/FactoryPoolWithListener.h"
#include "Kernel/FactorableUnique.h"
#include "Kernel/AssertionFactory.h"
#include "Kernel/AssertionMemoryPanic.h"
#include "Kernel/Logger.h"
#include "Kernel/NotificationHelper.h"

//////////////////////////////////////////////////////////////////////////
SERVICE_FACTORY( SoundSystem, Mengine::AAudioSoundSystem );
//////////////////////////////////////////////////////////////////////////
namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    namespace Detail
    {
        //////////////////////////////////////////////////////////////////////////
        static aaudio_data_callback_result_t dataCallback( AAudioStream * _stream, void * _userData, void * _audioData, int32_t _frames )
        {
            AAudioSoundMixer * mixer = static_cast<AAudioSoundMixer *>(_userData);
            aaudio_data_callback_result_t result = mixer->onAAudioSoundMixerAudioReady( _stream, _audioData, _frames );

            return result;
        }
        //////////////////////////////////////////////////////////////////////////
        static void errorCallback( AAudioStream * _stream, void * _userData, aaudio_result_t _error )
        {
            AAudioSoundMixer * mixer = static_cast<AAudioSoundMixer *>(_userData);
            mixer->onAAudioSoundMixerAudioError( _stream, _error );
        }
        //////////////////////////////////////////////////////////////////////////
    }
    //////////////////////////////////////////////////////////////////////////
    const uint32_t OUTPUT_FREQUENCY = 48000;
    //////////////////////////////////////////////////////////////////////////
    AAudioSoundSystem::AAudioSoundSystem()
        : m_stream( nullptr )
        , m_startRequested( false )
        , m_reopenRequested( false )
        , m_active( true )
    {
    }
    //////////////////////////////////////////////////////////////////////////
    AAudioSoundSystem::~AAudioSoundSystem()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    const ServiceRequiredList & AAudioSoundSystem::requiredServices() const
    {
        static const ServiceRequiredList required = {
            SERVICE_ID( ThreadSystemInterface ),
            SERVICE_ID( NotificationServiceInterface ),
            SERVICE_ID( TimelineServiceInterface )
        };

        return required;
    }
    //////////////////////////////////////////////////////////////////////////
    bool AAudioSoundSystem::_initializeService()
    {
        m_mixer = Helper::makeFactorableUnique<AAudioSoundMixer>( MENGINE_DOCUMENT_FACTORABLE );

        m_factorySoundBuffer = Helper::makeFactoryPoolWithMutex<MixerSoundBufferMemory, 32>( MENGINE_DOCUMENT_FACTORABLE );
        m_factorySoundBufferStream = Helper::makeFactoryPoolWithMutex<AAudioSoundBufferStream, 32>( MENGINE_DOCUMENT_FACTORABLE );
        m_factorySoundSource = Helper::makeFactoryPoolWithMutexAndListener<AAudioSoundSource, 32>( this, &AAudioSoundSystem::onDestroySoundSource_, MENGINE_DOCUMENT_FACTORABLE );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void AAudioSoundSystem::_finalizeService()
    {
        m_mixer->clearSources();
        m_mixer = nullptr;

        MENGINE_ASSERTION_FACTORY_EMPTY( m_factorySoundBuffer );
        MENGINE_ASSERTION_FACTORY_EMPTY( m_factorySoundBufferStream );
        MENGINE_ASSERTION_FACTORY_EMPTY( m_factorySoundSource );

        m_factorySoundBuffer = nullptr;
        m_factorySoundBufferStream = nullptr;
        m_factorySoundSource = nullptr;
    }
    //////////////////////////////////////////////////////////////////////////
    bool AAudioSoundSystem::_runService()
    {
        m_reopenRequested = false;

        this->openStream_();
        this->updateStreamState_();

        NOTIFICATION_ADDOBSERVERMETHOD_THIS( NOTIFICATOR_PLATFORM_UPDATE, &AAudioSoundSystem::notifyPlatformUpdate_, MENGINE_DOCUMENT_FACTORABLE );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void AAudioSoundSystem::_stopService()
    {
        NOTIFICATION_REMOVEOBSERVER_THIS( NOTIFICATOR_PLATFORM_UPDATE );

        this->closeStream_();
    }
    //////////////////////////////////////////////////////////////////////////
    void AAudioSoundSystem::update()
    {
        //Empty
    }
    //////////////////////////////////////////////////////////////////////////
    bool AAudioSoundSystem::isSilent() const
    {
        if( m_stream != nullptr )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool AAudioSoundSystem::isOutputReady() const
    {
        if( m_mixer->isOutputReady() == false )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    SoundSourceInterfacePtr AAudioSoundSystem::createSoundSource( bool _isHeadMode, const SoundBufferInterfacePtr & _buffer, const DocumentInterfacePtr & _doc )
    {
        AAudioSoundSourcePtr source = m_factorySoundSource->createObject( _doc );

        MENGINE_ASSERTION_MEMORY_PANIC( source, "invalid sound source create" );

        source->setHeadMode( _isHeadMode );
        source->setSoundBuffer( _buffer );

        if( source->initialize() == false )
        {
            return nullptr;
        }

        return source;
    }
    //////////////////////////////////////////////////////////////////////////
    SoundBufferInterfacePtr AAudioSoundSystem::createSoundBuffer( const SoundDecoderInterfacePtr & _decoder, bool _streamable, const DocumentInterfacePtr & _doc )
    {
        MixerSoundBufferBasePtr buffer;

        if( _streamable == false )
        {
            buffer = m_factorySoundBuffer->createObject( _doc );
        }
        else if( SERVICE_IS_INITIALIZE( ThreadServiceInterface ) == false )
        {
            buffer = m_factorySoundBuffer->createObject( _doc );
        }
        else
        {
            buffer = m_factorySoundBufferStream->createObject( _doc );
        }

        MENGINE_ASSERTION_MEMORY_PANIC( buffer, "invalid sound buffer create" );

        buffer->setOutputFrequency( OUTPUT_FREQUENCY );

        if( buffer->load( _decoder ) == false )
        {
            return nullptr;
        }

        return buffer;
    }
    //////////////////////////////////////////////////////////////////////////
    bool AAudioSoundSystem::acquireSourceBus( const SoundSourceInterfacePtr & _source, uint32_t _frequency, uint32_t _channels, float _gain, uint32_t * const _busIndex )
    {
        if( _frequency != OUTPUT_FREQUENCY )
        {
            return false;
        }

        if( _channels == 0 )
        {
            return false;
        }

        if( _channels > AAUDIO_MIXER_OUTPUT_CHANNEL_COUNT )
        {
            return false;
        }

        AAudioSoundSourcePtr source = AAudioSoundSourcePtr::from( _source );

        if( m_mixer->acquireSourceBus( source, _gain, _busIndex ) == false )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void AAudioSoundSystem::releaseSourceBus( uint32_t _busIndex )
    {
        m_mixer->releaseSourceBus( _busIndex );
    }
    //////////////////////////////////////////////////////////////////////////
    bool AAudioSoundSystem::setSourceBusVolume( uint32_t _busIndex, float _gain )
    {
        if( m_mixer->setSourceBusVolume( _busIndex, _gain ) == false )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool AAudioSoundSystem::enableSourceBus( uint32_t _busIndex, bool _enable )
    {
        if( m_mixer->enableSourceBus( _busIndex, _enable ) == false )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void AAudioSoundSystem::_onApplicationDidBecomeActive()
    {
        if( m_active == false )
        {
            m_reopenRequested = m_stream == nullptr;
        }

        m_active = true;
    }
    //////////////////////////////////////////////////////////////////////////
    void AAudioSoundSystem::_onApplicationWillEnterForeground()
    {
        this->_onApplicationDidBecomeActive();
    }
    //////////////////////////////////////////////////////////////////////////
    void AAudioSoundSystem::_onApplicationDidEnterBackground()
    {
        this->_onApplicationWillResignActive();
    }
    //////////////////////////////////////////////////////////////////////////
    void AAudioSoundSystem::_onApplicationWillResignActive()
    {
        m_active = false;

        m_mixer->setOutputReady( false );
    }
    //////////////////////////////////////////////////////////////////////////
    void AAudioSoundSystem::_onApplicationWillTerminate()
    {
        this->_onApplicationWillResignActive();
    }
    //////////////////////////////////////////////////////////////////////////
    void AAudioSoundSystem::notifyPlatformUpdate_()
    {
        aaudio_result_t error = m_mixer->takeError();

        if( error == AAUDIO_ERROR_DISCONNECTED )
        {
            LOGGER_WARNING( "AAudio output disconnected, reopening stream" );

            this->closeStream_();

            m_reopenRequested = true;
        }
        else if( error != AAUDIO_OK )
        {
            LOGGER_ERROR( "AAudio output error: %s, sound is off until the application becomes active"
                , AAudio_convertResultToText( error )
            );

            this->closeStream_();

            m_reopenRequested = false;
        }

        if( m_reopenRequested == true && m_active == true )
        {
            m_reopenRequested = false;

            this->openStream_();
        }

        this->updateStreamState_();
    }
    //////////////////////////////////////////////////////////////////////////
    void AAudioSoundSystem::openStream_()
    {
        AAudioStreamBuilder * builder = nullptr;
        aaudio_result_t result = AAudio_createStreamBuilder( &builder );

        if( result != AAUDIO_OK )
        {
            LOGGER_ERROR( "failed to create AAudio stream builder: %s"
                , AAudio_convertResultToText( result )
            );

            return;
        }

        AAudioSoundMixer * mixer = m_mixer.get();

        AAudioStreamBuilder_setDirection( builder, AAUDIO_DIRECTION_OUTPUT );
        AAudioStreamBuilder_setPerformanceMode( builder, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY );
        AAudioStreamBuilder_setSharingMode( builder, AAUDIO_SHARING_MODE_SHARED );
        AAudioStreamBuilder_setFormat( builder, AAUDIO_FORMAT_PCM_FLOAT );
        AAudioStreamBuilder_setChannelCount( builder, AAUDIO_MIXER_OUTPUT_CHANNEL_COUNT );
        AAudioStreamBuilder_setSampleRate( builder, OUTPUT_FREQUENCY );
        AAudioStreamBuilder_setDataCallback( builder, &Detail::dataCallback, mixer );
        AAudioStreamBuilder_setErrorCallback( builder, &Detail::errorCallback, mixer );

        result = AAudioStreamBuilder_openStream( builder, &m_stream );
        AAudioStreamBuilder_delete( builder );

        if( result != AAUDIO_OK )
        {
            LOGGER_ERROR( "failed to open AAudio output: %s"
                , AAudio_convertResultToText( result )
            );

            this->closeStream_();

            return;
        }

        int32_t sampleRate = AAudioStream_getSampleRate( m_stream );
        int32_t channelCount = AAudioStream_getChannelCount( m_stream );
        aaudio_format_t format = AAudioStream_getFormat( m_stream );

        if( sampleRate != OUTPUT_FREQUENCY )
        {
            LOGGER_ERROR( "invalid AAudio output sample rate: %d"
                , sampleRate
            );

            this->closeStream_();

            return;
        }

        if( channelCount != AAUDIO_MIXER_OUTPUT_CHANNEL_COUNT )
        {
            LOGGER_ERROR( "invalid AAudio output channel count: %d"
                , channelCount
            );

            this->closeStream_();

            return;
        }

        if( format != AAUDIO_FORMAT_PCM_FLOAT )
        {
            LOGGER_ERROR( "invalid AAudio output format: %d"
                , format
            );

            this->closeStream_();

            return;
        }

        m_mixer->setStream( m_stream );
        m_startRequested = false;

        LOGGER_MESSAGE( "AAudioSoundSystem initialized with %d Hz, %d channels"
            , sampleRate
            , channelCount
        );
    }
    //////////////////////////////////////////////////////////////////////////
    void AAudioSoundSystem::closeStream_()
    {
        m_mixer->setStream( nullptr );

        if( m_stream != nullptr )
        {
            AAudioStream_requestStop( m_stream );
            AAudioStream_close( m_stream );
            m_stream = nullptr;
        }

        m_startRequested = false;
    }
    //////////////////////////////////////////////////////////////////////////
    void AAudioSoundSystem::updateStreamState_()
    {
        if( m_stream == nullptr )
        {
            return;
        }

        bool active = m_active;

        if( active == m_startRequested )
        {
            if( active == false )
            {
                return;
            }

            if( m_mixer->isOutputReady() == true )
            {
                return;
            }
        }

        // Refresh asynchronous state transitions without blocking the engine thread.
        aaudio_stream_state_t state;
        aaudio_result_t result = AAudioStream_waitForStateChange( m_stream, AAUDIO_STREAM_STATE_UNKNOWN, &state, 0 );

        if( result != AAUDIO_OK )
        {
            AAudioStream * stream = m_stream;
            m_mixer->onAAudioSoundMixerAudioError( stream, result );

            return;
        }

        if( state == AAUDIO_STREAM_STATE_DISCONNECTED )
        {
            AAudioStream * stream = m_stream;
            m_mixer->onAAudioSoundMixerAudioError( stream, AAUDIO_ERROR_DISCONNECTED );

            return;
        }

        if( active == true )
        {
            if( m_startRequested == true )
            {
                if( state == AAUDIO_STREAM_STATE_STARTED )
                {
                    m_mixer->setOutputReady( true );
                }

                return;
            }

            if( state == AAUDIO_STREAM_STATE_STARTING )
            {
                return;
            }

            if( state == AAUDIO_STREAM_STATE_STOPPING )
            {
                return;
            }
        }

        result = active == true ? AAudioStream_requestStart( m_stream ) : AAudioStream_requestStop( m_stream );

        if( result != AAUDIO_OK )
        {
            AAudioStream * stream = m_stream;
            m_mixer->onAAudioSoundMixerAudioError( stream, result );

            return;
        }

        m_startRequested = active;
    }
    //////////////////////////////////////////////////////////////////////////
    void AAudioSoundSystem::onDestroySoundSource_( AAudioSoundSource * _source )
    {
        _source->finalize();
    }
    //////////////////////////////////////////////////////////////////////////
}
