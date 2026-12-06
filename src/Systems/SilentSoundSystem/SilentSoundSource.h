#pragma once

#include "Interface/SoundSourceInterface.h"

#include "SilentSoundBuffer.h"

#include "Kernel/Factorable.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    class SilentSoundSource
        : public SoundSourceInterface
        , public Factorable
    {
        DECLARE_FACTORABLE( SilentSoundSource );

    public:
        SilentSoundSource();
        ~SilentSoundSource() override;

    public:
        bool play() override;
        void stop() override;
        void pause() override;
        bool resume() override;

    public:
        bool isPlay() const override;
        bool isPause() const override;
        bool isFinished() const override;

    public:
        void setVolume( float _volume ) override;
        float getVolume() const override;

        void setLoop( bool _loop ) override;
        bool getLoop() const override;

        float getDuration() const override;
        float getPosition() const override;
        bool setPosition( float _position ) override;

    public:
        void setSoundBuffer( const SoundBufferInterfacePtr & _soundBuffer ) override;
        const SoundBufferInterfacePtr & getSoundBuffer() const override;

    public:
        void setHeadMode( bool _headMode );
        bool getHeadMode() const;

    private:
        double getPlaybackPosition_( double _duration ) const;
        void setPlaybackPosition_( double _position );

    private:
        bool m_headMode;
        bool m_playing;
        bool m_pausing;
        float m_volume;
        bool m_loop;

        double m_position;
        double m_startTime;

        SilentSoundBufferPtr m_soundBuffer;
    };
    //////////////////////////////////////////////////////////////////////////
    typedef IntrusivePtr<SilentSoundSource, SoundSourceInterface> SilentSoundSourcePtr;
    //////////////////////////////////////////////////////////////////////////
}
