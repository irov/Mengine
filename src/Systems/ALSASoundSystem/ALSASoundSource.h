#pragma once

#include "Kernel/MixerSoundSource.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    class ALSASoundSource
        : public MixerSoundSource
    {
        DECLARE_FACTORABLE( ALSASoundSource );

    public:
        ALSASoundSource();
        ~ALSASoundSource() override;

    public:
        void initialize( const AtomicBool & _renderFailed );
        void enableSilentPlayback();

    public:
        bool play() override;
        void stop() override;
        void pause() override;
        bool resume() override;
        bool isFinished() const override;

    public:
        void setLoop( bool _loop ) override;
        bool setPosition( float _position ) override;
        float getPosition() const override;

    private:
        bool enableSilentPlaybackIfNeeded_();
        void startSilentPlayback_();
        void setSilentPosition_( double _position );
        double getSilentPosition_( double _duration ) const;

    private:
        const AtomicBool * m_renderFailed;
        bool m_silentPlayback;
        double m_silentPosition;
        double m_silentStartTime;
    };
    //////////////////////////////////////////////////////////////////////////
    typedef IntrusivePtr<ALSASoundSource, SoundSourceInterface> ALSASoundSourcePtr;
    //////////////////////////////////////////////////////////////////////////
}
