#include "SilentSoundSource.h"

#include "Interface/TimelineServiceInterface.h"

#include "Kernel/AssertionMath.h"
#include "Kernel/AssertionMemoryPanic.h"
#include "Kernel/Logger.h"

#include "Config/StdAlgorithm.h"
#include "Config/StdMath.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    SilentSoundSource::SilentSoundSource()
        : m_headMode( true )
        , m_playing( false )
        , m_pausing( false )
        , m_volume( 1.f )
        , m_loop( false )
        , m_position( 0.0 )
        , m_startTime( 0.0 )
    {
    }
    //////////////////////////////////////////////////////////////////////////
    SilentSoundSource::~SilentSoundSource()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    bool SilentSoundSource::play()
    {
        if( m_playing == true )
        {
            return true;
        }

        MENGINE_ASSERTION_MEMORY_PANIC( m_soundBuffer, "invalid sound buffer" );

        this->setPlaybackPosition_( m_position );

        m_playing = true;
        m_pausing = false;

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void SilentSoundSource::pause()
    {
        if( m_playing == false )
        {
            return;
        }

        double duration = m_soundBuffer->getTimeDuration();
        double position = this->getPlaybackPosition_( duration );

        m_position = position;
        m_playing = false;
        m_pausing = true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool SilentSoundSource::resume()
    {
        if( m_playing == true )
        {
            return true;
        }

        if( m_pausing == false )
        {
            return false;
        }

        if( this->play() == false )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void SilentSoundSource::stop()
    {
        m_playing = false;
        m_pausing = false;
        m_position = 0.0;
    }
    //////////////////////////////////////////////////////////////////////////
    bool SilentSoundSource::isPlay() const
    {
        return m_playing;
    }
    //////////////////////////////////////////////////////////////////////////
    bool SilentSoundSource::isPause() const
    {
        return m_pausing;
    }
    //////////////////////////////////////////////////////////////////////////
    bool SilentSoundSource::isFinished() const
    {
        if( m_playing == false )
        {
            return false;
        }

        if( m_loop == true )
        {
            return false;
        }

        double duration = m_soundBuffer->getTimeDuration();
        double position = this->getPlaybackPosition_( duration );

        if( position < duration )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void SilentSoundSource::setVolume( float _volume )
    {
        m_volume = _volume;
    }
    //////////////////////////////////////////////////////////////////////////
    float SilentSoundSource::getVolume() const
    {
        return m_volume;
    }
    //////////////////////////////////////////////////////////////////////////
    void SilentSoundSource::setLoop( bool _loop )
    {
        if( m_loop == _loop )
        {
            return;
        }

        if( m_soundBuffer != nullptr )
        {
            double duration = m_soundBuffer->getTimeDuration();
            double position = this->getPlaybackPosition_( duration );

            this->setPlaybackPosition_( position );
        }

        m_loop = _loop;
    }
    //////////////////////////////////////////////////////////////////////////
    bool SilentSoundSource::getLoop() const
    {
        return m_loop;
    }
    //////////////////////////////////////////////////////////////////////////
    float SilentSoundSource::getDuration() const
    {
        if( m_soundBuffer == nullptr )
        {
            LOGGER_ASSERTION( "invalid sound buffer" );

            return 0.f;
        }

        float ms = m_soundBuffer->getTimeDuration();

        return ms;
    }
    //////////////////////////////////////////////////////////////////////////
    float SilentSoundSource::getPosition() const
    {
        float duration = this->getDuration();
        double position = this->getPlaybackPosition_( duration );

        return (float)position;
    }
    //////////////////////////////////////////////////////////////////////////
    bool SilentSoundSource::setPosition( float _position )
    {
        MENGINE_ASSERTION_ISINFINITE( _position, "invalid sound position %f"
            , _position
        );

        MENGINE_ASSERTION_MEMORY_PANIC( m_soundBuffer, "invalid sound buffer" );

        float duration = m_soundBuffer->getTimeDuration();

        if( _position > duration )
        {
            LOGGER_ASSERTION( "pos %f total %f"
                , _position
                , duration
            );

            return false;
        }

        float position = StdAlgorithm::max( _position, 0.f );

        this->setPlaybackPosition_( position );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void SilentSoundSource::setSoundBuffer( const SoundBufferInterfacePtr & _soundBuffer )
    {
        this->stop();

        m_soundBuffer = SilentSoundBufferPtr::from( _soundBuffer );
    }
    //////////////////////////////////////////////////////////////////////////
    void SilentSoundSource::setHeadMode( bool _headMode )
    {
        m_headMode = _headMode;
    }
    //////////////////////////////////////////////////////////////////////////
    bool SilentSoundSource::getHeadMode() const
    {
        return m_headMode;
    }
    //////////////////////////////////////////////////////////////////////////
    const SoundBufferInterfacePtr & SilentSoundSource::getSoundBuffer() const
    {
        return m_soundBuffer;
    }
    //////////////////////////////////////////////////////////////////////////
    double SilentSoundSource::getPlaybackPosition_( double _duration ) const
    {
        double position = m_position;

        if( m_playing == true )
        {
            UpdateContext context;
            TIMELINE_SERVICE()
                ->getTotalContext( &context );

            position += context.current - m_startTime;
        }

        if( position < _duration )
        {
            return position;
        }

        if( m_loop == false )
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
    void SilentSoundSource::setPlaybackPosition_( double _position )
    {
        UpdateContext context;
        TIMELINE_SERVICE()
            ->getTotalContext( &context );

        m_position = _position;
        m_startTime = context.current;
    }
    //////////////////////////////////////////////////////////////////////////
}
