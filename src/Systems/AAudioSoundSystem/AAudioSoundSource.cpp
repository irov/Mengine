#include "AAudioSoundSource.h"

#include "Interface/TimelineServiceInterface.h"

#include "AAudioSoundSystem.h"

#include "Kernel/AssertionMath.h"
#include "Kernel/AssertionMemoryPanic.h"
#include "Kernel/Logger.h"

#include "Config/StdAlgorithm.h"
#include "Config/StdMath.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    namespace Detail
    {
        //////////////////////////////////////////////////////////////////////////
        static bool isOutputReady()
        {
            const AAudioSoundSystem * soundSystem = static_cast<const AAudioSoundSystem *>(SOUND_SYSTEM());

            if( soundSystem->isOutputReady() == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static double getPlaybackDuration( const MixerSoundBufferBasePtr & _soundBuffer )
        {
            uint32_t frameCount = _soundBuffer->getFrameCount();

            if( frameCount == 0 )
            {
                double duration = _soundBuffer->getTimeDuration();

                return duration;
            }

            uint32_t frequency = _soundBuffer->getFrequency();

            MENGINE_ASSERTION_FATAL( frequency != 0, "invalid sound buffer frequency" );

            double duration = (double)frameCount * 1000.0 / frequency;

            return duration;
        }
        //////////////////////////////////////////////////////////////////////////
    }
    //////////////////////////////////////////////////////////////////////////
    AAudioSoundSource::AAudioSoundSource()
        : m_silentPlayback( false )
        , m_resumeStream( false )
        , m_silentStartTime( 0.0 )
        , m_silentPosition( 0.0 )
    {
    }
    //////////////////////////////////////////////////////////////////////////
    AAudioSoundSource::~AAudioSoundSource()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    void AAudioSoundSource::setLoop( bool _loop )
    {
        if( m_silentPlayback.load() == false && Detail::isOutputReady() == true )
        {
            MixerSoundSource::setLoop( _loop );

            return;
        }

        MixerSoundBufferBasePtr soundBuffer = this->getSoundBuffer_();

        if( soundBuffer == nullptr )
        {
            MixerSoundSource::setLoop( _loop );

            return;
        }

        double duration = Detail::getPlaybackDuration( soundBuffer );
        double position = this->getPlaybackPosition_( soundBuffer, duration );

        m_resumeStream = _loop == m_loop.load() && this->canResumeStream_() == true;

        this->setSilentPosition_( position );

        m_loop = _loop;
        m_silentPlayback = true;

        if( _loop == true )
        {
            m_finished = false;
        }
    }
    //////////////////////////////////////////////////////////////////////////
    bool AAudioSoundSource::setPosition( float _position )
    {
        if( m_silentPlayback.load() == false && Detail::isOutputReady() == true )
        {
            if( MixerSoundSource::setPosition( _position ) == false )
            {
                return false;
            }

            return true;
        }

        MENGINE_ASSERTION_ISINFINITE( _position, "invalid sound position %f"
            , _position
        );

        MixerSoundBufferBasePtr soundBuffer = this->getSoundBuffer_();

        if( soundBuffer == nullptr )
        {
            LOGGER_ASSERTION( "invalid sound buffer" );

            return false;
        }

        float duration = soundBuffer->getTimeDuration();

        if( _position > duration )
        {
            LOGGER_ASSERTION( "pos %f total %f"
                , _position
                , duration
            );

            return false;
        }

        double position = _position < 0.f ? 0.0 : (double)_position;

        if( _position == duration )
        {
            position = Detail::getPlaybackDuration( soundBuffer );
        }

        this->setSilentPosition_( position );

        m_resumeStream = false;
        m_finished = false;
        m_silentPlayback = true;

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    float AAudioSoundSource::getPosition() const
    {
        if( m_silentPlayback.load() == false )
        {
            float position = MixerSoundSource::getPosition();

            return position;
        }

        MixerSoundBufferBasePtr soundBuffer = this->getSoundBuffer_();

        MENGINE_ASSERTION_MEMORY_PANIC( soundBuffer, "invalid sound buffer" );

        double duration = Detail::getPlaybackDuration( soundBuffer );
        double position = this->getPlaybackPosition_( soundBuffer, duration );
        float reportedDuration = soundBuffer->getTimeDuration();
        float reportedPosition = StdAlgorithm::min( (float)position, reportedDuration );

        return reportedPosition;
    }
    //////////////////////////////////////////////////////////////////////////
    bool AAudioSoundSource::play()
    {
        if( m_pausing.load() == true )
        {
            if( this->resume() == false )
            {
                return false;
            }

            return true;
        }

        if( m_playing.load() == true )
        {
            return true;
        }

        if( Detail::isOutputReady() == false )
        {
            if( this->playSilent_() == false )
            {
                return false;
            }

            return true;
        }

        if( m_silentPlayback.load() == true )
        {
            MixerSoundBufferBasePtr soundBuffer = this->getSoundBuffer_();

            MENGINE_ASSERTION_MEMORY_PANIC( soundBuffer, "invalid sound buffer" );

            uint32_t frameCount = soundBuffer->getFrameCount();

            // Streamed buffers seek to getPosition() in MixerSoundSource::play().
            if( frameCount != 0 )
            {
                this->setSilentPlayback_( soundBuffer, false );
            }
        }

        if( MixerSoundSource::play() == false )
        {
            return false;
        }

        m_silentPlayback = false;

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void AAudioSoundSource::stop()
    {
        MixerSoundSource::stop();

        m_resumeStream = false;
        m_silentPlayback = false;
    }
    //////////////////////////////////////////////////////////////////////////
    void AAudioSoundSource::pause()
    {
        if( m_pausing.load() == true )
        {
            return;
        }

        if( m_silentPlayback.load() == true )
        {
            MixerSoundBufferBasePtr soundBuffer = this->getSoundBuffer_();

            MENGINE_ASSERTION_MEMORY_PANIC( soundBuffer, "invalid sound buffer" );

            double duration = Detail::getPlaybackDuration( soundBuffer );
            double position = this->getPlaybackPosition_( soundBuffer, duration );

            m_resumeStream = this->canResumeStream_();

            this->setSilentPosition_( position );
        }

        MixerSoundSource::pause();
    }
    //////////////////////////////////////////////////////////////////////////
    bool AAudioSoundSource::resume()
    {
        if( m_pausing.load() == false )
        {
            return false;
        }

        if( Detail::isOutputReady() == false )
        {
            if( this->playSilent_() == false )
            {
                return false;
            }

            return true;
        }

        if( this->setSilentPlayback( false ) == false )
        {
            return false;
        }

        if( MixerSoundSource::resume() == false )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool AAudioSoundSource::isFinished() const
    {
        if( m_finished.load() == true )
        {
            return true;
        }

        if( m_silentPlayback.load() == false )
        {
            return false;
        }

        if( m_loop.load() == true )
        {
            return false;
        }

        MixerSoundBufferBasePtr soundBuffer = this->getSoundBuffer_();

        MENGINE_ASSERTION_MEMORY_PANIC( soundBuffer, "invalid sound buffer" );

        // The rounded time can equal the duration with a PCM frame still queued.
        if( this->canResumeStream_() == true )
        {
            if( soundBuffer->isEndOfStream() == false )
            {
                return false;
            }

            return true;
        }

        double duration = Detail::getPlaybackDuration( soundBuffer );
        double position = this->getPlaybackPosition_( soundBuffer, duration );

        if( position < duration )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool AAudioSoundSource::setSilentPlayback( bool _silent )
    {
        if( m_silentPlayback.load() == _silent )
        {
            return true;
        }

        MixerSoundBufferBasePtr soundBuffer = this->getSoundBuffer_();

        MENGINE_ASSERTION_MEMORY_PANIC( soundBuffer, "invalid sound buffer" );

        if( this->setSilentPlayback_( soundBuffer, _silent ) == false )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool AAudioSoundSource::setSilentPlayback_( const MixerSoundBufferBasePtr & _soundBuffer, bool _silent )
    {
        double duration = Detail::getPlaybackDuration( _soundBuffer );
        double position = this->getPlaybackPosition_( _soundBuffer, duration );

        if( _silent == true )
        {
            this->setSilentPosition_( position );

            uint32_t frameCount = _soundBuffer->getFrameCount();

            _soundBuffer->pauseSource();
            m_resumeStream = frameCount == 0;
            m_silentPlayback = true;

            return true;
        }

        // Keep the queued samples and resampler phase when playback did not advance.
        if( this->canResumeStream_() == true )
        {
            if( m_pausing.load() == false )
            {
                _soundBuffer->resumeSource();
            }

            m_resumeStream = false;
            m_silentPlayback = false;

            return true;
        }

        m_resumeStream = false;

        uint32_t frameCount = _soundBuffer->getFrameCount();
        bool loop = m_loop.load();

        if( frameCount != 0 )
        {
            if( position >= duration )
            {
                m_framePosition = frameCount;
            }
            else
            {
                uint32_t frequency = _soundBuffer->getFrequency();
                double framePosition = position * frequency / 1000.0;
                double roundedFrame = StdMath::round( framePosition );
                double clampedFrame = StdAlgorithm::min( roundedFrame, (double)(frameCount - 1) );

                m_framePosition = (uint32_t)clampedFrame;
            }
        }
        else
        {
            float streamPosition = (float)position;

            if( _soundBuffer->playSource( loop, streamPosition ) == false )
            {
                LOGGER_ERROR( "failed to restore streamed sound at position %f"
                    , position
                );

                m_silentPosition = position;
                m_finished = true;

                return false;
            }

            if( m_pausing.load() == true )
            {
                _soundBuffer->pauseSource();
            }
        }

        if( loop == false && position >= duration )
        {
            m_finished = true;
        }

        m_silentPlayback = false;

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void AAudioSoundSource::renderOutputFrames( uint32_t _frames, uint32_t _channels, float * _samples, float _gain )
    {
        if( m_silentPlayback.load() == true )
        {
            return;
        }

        if( m_finished.load() == true )
        {
            return;
        }

        MixerSoundSource::renderMixerFrames( _frames, _channels, _samples, _gain );
    }
    //////////////////////////////////////////////////////////////////////////
    bool AAudioSoundSource::playSilent_()
    {
        MixerSoundBufferBasePtr soundBuffer = this->getSoundBuffer_();

        MENGINE_ASSERTION_MEMORY_PANIC( soundBuffer, "invalid sound buffer" );

        float volume = m_volume.load();
        float gain = StdMath::powf( volume, 2.f );
        uint32_t frequency = soundBuffer->getFrequency();
        uint32_t channels = soundBuffer->getChannels();

        if( this->acquireSourceBus_( frequency, channels, gain ) == false )
        {
            LOGGER_ASSERTION( "invalid acquire source bus" );

            return false;
        }

        double duration = Detail::getPlaybackDuration( soundBuffer );
        double position = this->getPlaybackPosition_( soundBuffer, duration );

        if( m_silentPlayback.load() == false )
        {
            uint32_t frameCount = soundBuffer->getFrameCount();
            m_resumeStream = frameCount == 0 && m_pausing.load() == true;
        }

        this->setSilentPosition_( position );

        soundBuffer->pauseSource();
        m_silentPlayback = true;
        m_finished = false;
        m_pausing = false;
        m_playing = true;

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool AAudioSoundSource::canResumeStream_() const
    {
        if( m_resumeStream == false )
        {
            return false;
        }

        double elapsedTime = this->getSilentElapsedTime_();

        if( elapsedTime != 0.0 )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    double AAudioSoundSource::getPlaybackPosition_( const MixerSoundBufferBasePtr & _soundBuffer, double _duration ) const
    {
        if( m_silentPlayback.load() == false )
        {
            uint32_t frameCount = _soundBuffer->getFrameCount();

            if( frameCount == 0 )
            {
                float position;
                if( _soundBuffer->getTimePosition( &position ) == false )
                {
                    LOGGER_ASSERTION( "invalid get time position (play %u)"
                        , m_playing.load()
                    );

                    return 0.0;
                }

                return position;
            }

            uint32_t frequency = _soundBuffer->getFrequency();
            uint32_t framePosition = m_framePosition.load();
            double position = (double)framePosition * 1000.0 / frequency;
            double clampedPosition = StdAlgorithm::min( position, _duration );

            return clampedPosition;
        }

        double elapsedTime = this->getSilentElapsedTime_();
        double position = m_silentPosition + elapsedTime;

        if( position < _duration )
        {
            return position;
        }

        if( m_loop.load() == false )
        {
            return _duration;
        }

        if( _duration <= 0.0 )
        {
            return _duration;
        }

        double loopPosition = StdMath::fmod( position, _duration );

        return loopPosition;
    }
    //////////////////////////////////////////////////////////////////////////
    double AAudioSoundSource::getSilentElapsedTime_() const
    {
        if( m_playing.load() == false )
        {
            return 0.0;
        }

        if( m_pausing.load() == true )
        {
            return 0.0;
        }

        if( m_finished.load() == true )
        {
            return 0.0;
        }

        // Scheduler callbacks temporarily shift getTotalTime().
        UpdateContext context;
        TIMELINE_SERVICE()
            ->getTotalContext( &context );

        double elapsedTime = context.current - m_silentStartTime;

        return elapsedTime;
    }
    //////////////////////////////////////////////////////////////////////////
    void AAudioSoundSource::setSilentPosition_( double _position )
    {
        UpdateContext context;
        TIMELINE_SERVICE()
            ->getTotalContext( &context );

        m_silentPosition = _position;
        m_silentStartTime = context.current;
    }
    //////////////////////////////////////////////////////////////////////////
}
