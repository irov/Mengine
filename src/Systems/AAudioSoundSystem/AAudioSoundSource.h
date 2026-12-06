#pragma once

#include "Kernel/MixerSoundSource.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    class AAudioSoundSource
        : public MixerSoundSource
    {
        DECLARE_FACTORABLE( AAudioSoundSource );

    public:
        AAudioSoundSource();
        ~AAudioSoundSource() override;

    public:
        void setLoop( bool _loop ) override;
        bool setPosition( float _position ) override;
        float getPosition() const override;

    public:
        bool play() override;
        void stop() override;
        void pause() override;
        bool resume() override;
        bool isFinished() const override;

    public:
        bool setSilentPlayback( bool _silent );
        void renderOutputFrames( uint32_t _frames, uint32_t _channels, float * _samples, float _gain );

    private:
        bool playSilent_();
        bool setSilentPlayback_( const MixerSoundBufferBasePtr & _soundBuffer, bool _silent );
        bool canResumeStream_() const;
        double getPlaybackPosition_( const MixerSoundBufferBasePtr & _soundBuffer, double _duration ) const;
        double getSilentElapsedTime_() const;
        void setSilentPosition_( double _position );

    private:
        AtomicBool m_silentPlayback;
        bool m_resumeStream;
        double m_silentStartTime;
        double m_silentPosition;
    };
    //////////////////////////////////////////////////////////////////////////
    typedef IntrusivePtr<AAudioSoundSource, SoundSourceInterface> AAudioSoundSourcePtr;
    //////////////////////////////////////////////////////////////////////////
}
