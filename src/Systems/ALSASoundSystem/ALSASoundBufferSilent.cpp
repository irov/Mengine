#include "ALSASoundBufferSilent.h"

#include "Interface/SoundCodecInterface.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    bool ALSASoundBufferSilent::load( const SoundDecoderInterfacePtr & _soundDecoder )
    {
        const SoundCodecDataInfo * dataInfo = _soundDecoder->getCodecDataInfo();

        m_soundDecoder = _soundDecoder;
        m_duration = dataInfo->duration;

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool ALSASoundBufferSilent::updateSoundBuffer()
    {
        return true;
    }
    //////////////////////////////////////////////////////////////////////////
}
