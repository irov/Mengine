#include "ALSASoundSource.h"

#include "Interface/TimelineServiceInterface.h"

#include "Kernel/AssertionMath.h"
#include "Kernel/AssertionMemoryPanic.h"
#include "Kernel/Logger.h"

#include "Config/StdAlgorithm.h"
#include "Config/StdMath.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    ALSASoundSource::ALSASoundSource()
        : m_renderFailed( nullptr )
        , m_silentPlayback( false )
        , m_silentPosition( 0.0 )
        , m_silentStartTime( 0.0 )
    {
    }
    //////////////////////////////////////////////////////////////////////////
    ALSASoundSource::~ALSASoundSource()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    void ALSASoundSource::initialize( const AtomicBool & _renderFailed )
    {
        m_renderFailed = &_renderFailed;
    }
    //////////////////////////////////////////////////////////////////////////
    void ALSASoundSource::enableSilentPlayback()
    {
        if( m_silentPlayback == true )
        {
            return;
        }

        float position = MixerSoundSource::getPosition();
        MixerSoundBufferBasePtr soundBuffer = this->getSoundBuffer_();

        MENGINE_ASSERTION_MEMORY_PANIC( soundBuffer, "invalid sound buffer" );

        soundBuffer->pauseSource();
        this->releaseSourceBus_();
        this->setSilentPosition_( position );

        m_silentPlayback = true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool ALSASoundSource::play()
    {
        if( this->enableSilentPlaybackIfNeeded_() == false )
        {
            if( MixerSoundSource::play() == false )
            {
                return false;
            }

            return true;
        }

        if( m_playing.load() == true && m_pausing.load() == false )
        {
            return true;
        }

        this->startSilentPlayback_();

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void ALSASoundSource::stop()
    {
        MixerSoundSource::stop();

        if( m_silentPlayback == true )
        {
            m_silentPosition = 0.0;
            m_finished = false;
        }
    }
    //////////////////////////////////////////////////////////////////////////
    void ALSASoundSource::pause()
    {
        if( m_silentPlayback == false )
        {
            MixerSoundSource::pause();

            return;
        }

        if( m_playing.load() == false )
        {
            return;
        }

        if( m_pausing.load() == true )
        {
            return;
        }

        float duration = this->getDuration();
        m_silentPosition = this->getSilentPosition_( duration );
        m_pausing = true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool ALSASoundSource::resume()
    {
        if( this->enableSilentPlaybackIfNeeded_() == false )
        {
            if( MixerSoundSource::resume() == false )
            {
                return false;
            }

            return true;
        }

        if( m_playing.load() == false )
        {
            return false;
        }

        if( m_pausing.load() == false )
        {
            return false;
        }

        this->startSilentPlayback_();

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool ALSASoundSource::isFinished() const
    {
        if( m_finished.load() == true )
        {
            return true;
        }

        if( m_silentPlayback == false )
        {
            return false;
        }

        if( m_playing.load() == false )
        {
            return false;
        }

        if( m_loop.load() == true )
        {
            return false;
        }

        float duration = this->getDuration();
        double position = this->getSilentPosition_( duration );

        if( position < duration )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void ALSASoundSource::setLoop( bool _loop )
    {
        if( this->enableSilentPlaybackIfNeeded_() == false )
        {
            MixerSoundSource::setLoop( _loop );

            return;
        }

        if( m_loop.load() == _loop )
        {
            return;
        }

        float duration = this->getDuration();
        double position = this->getSilentPosition_( duration );

        this->setSilentPosition_( position );

        m_loop = _loop;
        m_finished = false;
    }
    //////////////////////////////////////////////////////////////////////////
    bool ALSASoundSource::setPosition( float _position )
    {
        if( this->enableSilentPlaybackIfNeeded_() == false )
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

        float duration = this->getDuration();

        if( _position > duration )
        {
            LOGGER_ASSERTION( "pos %f total %f"
                , _position
                , duration
            );

            return false;
        }

        float position = StdAlgorithm::max( _position, 0.f );

        this->setSilentPosition_( position );

        bool loop = m_loop.load();

        m_finished = loop == false && duration > 0.f && position >= duration;

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    float ALSASoundSource::getPosition() const
    {
        if( m_silentPlayback == false )
        {
            float position = MixerSoundSource::getPosition();

            return position;
        }

        float duration = this->getDuration();
        double position = this->getSilentPosition_( duration );

        return (float)position;
    }
    //////////////////////////////////////////////////////////////////////////
    bool ALSASoundSource::enableSilentPlaybackIfNeeded_()
    {
        MENGINE_ASSERTION_MEMORY_PANIC( m_renderFailed, "missing ALSA render status" );

        if( m_renderFailed->load() == false )
        {
            return false;
        }

        if( this->getSoundBuffer() == nullptr )
        {
            return false;
        }

        this->enableSilentPlayback();

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void ALSASoundSource::startSilentPlayback_()
    {
        this->setSilentPosition_( m_silentPosition );

        m_playing = true;
        m_pausing = false;
        m_finished = false;
    }
    //////////////////////////////////////////////////////////////////////////
    void ALSASoundSource::setSilentPosition_( double _position )
    {
        UpdateContext context;
        TIMELINE_SERVICE()
            ->getTotalContext( &context );

        m_silentPosition = _position;
        m_silentStartTime = context.current;
    }
    //////////////////////////////////////////////////////////////////////////
    double ALSASoundSource::getSilentPosition_( double _duration ) const
    {
        double position = m_silentPosition;

        if( m_playing.load() == true && m_pausing.load() == false && m_finished.load() == false )
        {
            UpdateContext context;
            TIMELINE_SERVICE()
                ->getTotalContext( &context );

            position += context.current - m_silentStartTime;
        }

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
}
