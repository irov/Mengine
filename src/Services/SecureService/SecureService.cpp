#include "SecureService.h"

#include "Interface/PrototypeServiceInterface.h"

#include "SecureUnsignedValue.h"
#include "SecureStringValue.h"

#include "Kernel/Logger.h"
#include "Kernel/SHA1.h"
#include "Kernel/DefaultPrototypeGenerator.h"
#include "Kernel/OptionHelper.h"
#include "Kernel/Ravingcode.h"
#include "Kernel/ReadHelper.h"
#include "Kernel/PrototypeHelper.h"

#include "Config/StdString.h"

#include "Configuration/SecureValue.h"

//////////////////////////////////////////////////////////////////////////
SERVICE_FACTORY( SecureService, Mengine::SecureService );
//////////////////////////////////////////////////////////////////////////
namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    SecureService::SecureService()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    SecureService::~SecureService()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    const ServiceRequiredList & SecureService::requiredServices() const
    {
        static const ServiceRequiredList required = {
            SERVICE_ID( PrototypeServiceInterface )
        };

        return required;
    }
    //////////////////////////////////////////////////////////////////////////
    bool SecureService::_initializeService()
    {
        const Char * secure = GET_OPTION_VALUE( "secure", MENGINE_SECURE_VALUE );

        size_t secureLength = StdString::strlen( secure );

        Helper::makeSHA1( secure, secureLength, m_secureHash, RGCD_SECURE_HASH_SIZE );

        if( PROTOTYPE_SERVICE()
            ->addPrototype( ConstString::none(), SecureUnsignedValue::getFactorableType(), Helper::makeDefaultPrototypeGenerator<SecureUnsignedValue, 64>( MENGINE_DOCUMENT_FACTORABLE ) ) == false )
        {
            return false;
        }

        if( PROTOTYPE_SERVICE()
            ->addPrototype( ConstString::none(), SecureStringValue::getFactorableType(), Helper::makeDefaultPrototypeGenerator<SecureStringValue, 64>( MENGINE_DOCUMENT_FACTORABLE ) ) == false )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void SecureService::_finalizeService()
    {
        Helper::removePrototype<SecureUnsignedValue>( ConstString::none() );
        Helper::removePrototype<SecureStringValue>( ConstString::none() );
    }
    //////////////////////////////////////////////////////////////////////////
    void SecureService::protectData( uint32_t _complexity, const void * _in, size_t _size, void * const _out ) const
    {
        MENGINE_ASSERTION_FATAL( _complexity == RGCD_COMPLEXITY, "complexity %u"
            , _complexity
        );

        Helper::ravingcode( m_secureHash, _complexity, _in, _size, _out );
    }
    //////////////////////////////////////////////////////////////////////////
    void SecureService::unprotectData( uint32_t _complexity, const void * _in, size_t _size, void * const _out ) const
    {
        MENGINE_ASSERTION_FATAL( _complexity == RGCD_COMPLEXITY, "complexity %u"
            , _complexity
        );

        Helper::ravingcode( m_secureHash, _complexity, _in, _size, _out );
    }
    //////////////////////////////////////////////////////////////////////////
    bool SecureService::hasProtectionHeader( const void * _buffer, size_t _size ) const
    {
        if( _size < MAGIC_NUMBER_SIZE )
        {
            return false;
        }

        magic_number_type magic;
        Helper::readUint32( _buffer, &magic );

        if( magic != MAGIC_RGCD )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
}
