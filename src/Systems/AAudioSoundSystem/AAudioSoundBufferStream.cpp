#include "AAudioSoundBufferStream.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    AAudioSoundBufferStream::AAudioSoundBufferStream()
        : m_playFailed( false )
    {
    }
    //////////////////////////////////////////////////////////////////////////
    AAudioSoundBufferStream::~AAudioSoundBufferStream()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    bool AAudioSoundBufferStream::playSource( bool _looped, float _position )
    {
        if( MixerSoundBufferStream::playSource( _looped, _position ) == false )
        {
            m_playFailed = true;

            return false;
        }

        m_playFailed = false;

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void AAudioSoundBufferStream::stopSource()
    {
        MixerSoundBufferStream::stopSource();

        m_playFailed = false;
    }
    //////////////////////////////////////////////////////////////////////////
    void AAudioSoundBufferStream::pauseSource()
    {
        MixerSoundBufferStream::pauseSource();

        m_playFailed = false;
    }
    //////////////////////////////////////////////////////////////////////////
    bool AAudioSoundBufferStream::updateSoundBuffer()
    {
        if( m_playFailed.load() == true )
        {
            return false;
        }

        if( MixerSoundBufferStream::updateSoundBuffer() == false )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
}
