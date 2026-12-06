#include "SilentSoundBuffer.h"

#include "Interface/SoundCodecInterface.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    SilentSoundBuffer::SilentSoundBuffer()
        : m_duration( 0.f )
    {
    }
    //////////////////////////////////////////////////////////////////////////
    SilentSoundBuffer::~SilentSoundBuffer()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    bool SilentSoundBuffer::acquireSoundBuffer()
    {
        //Empty

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void SilentSoundBuffer::releaseSoundBuffer()
    {
        //Empty
    }
    //////////////////////////////////////////////////////////////////////////
    bool SilentSoundBuffer::updateSoundBuffer()
    {
        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    const SoundDecoderInterfacePtr & SilentSoundBuffer::getDecoder() const
    {
        return m_soundDecoder;
    }
    //////////////////////////////////////////////////////////////////////////
    void SilentSoundBuffer::load( const SoundDecoderInterfacePtr & _soundDecoder )
    {
        m_soundDecoder = _soundDecoder;

        const SoundCodecDataInfo * dataInfo = m_soundDecoder->getCodecDataInfo();
        m_duration = dataInfo->duration;
    }
    //////////////////////////////////////////////////////////////////////////
    float SilentSoundBuffer::getTimeDuration() const
    {
        return m_duration;
    }
    //////////////////////////////////////////////////////////////////////////
}
