#pragma once

#include "Interface/SecureServiceInterface.h"

#include "Kernel/Ravingcode.h"
#include "Kernel/ServiceBase.h"

namespace Mengine
{
    class SecureService
        : public ServiceBase<SecureServiceInterface>
    {
        DECLARE_FACTORABLE( SecureService );

    public:
        SecureService();
        ~SecureService() override;

    public:
        const ServiceRequiredList & requiredServices() const override;
        bool _initializeService() override;
        void _finalizeService() override;

    public:
        void protectData( uint32_t _complexity, const void * _in, size_t _size, void * const _out ) const override;
        void unprotectData( uint32_t _complexity, const void * _in, size_t _size, void * const _out ) const override;

    public:
        bool hasProtectionHeader( const void * _buffer, size_t _size ) const override;

    protected:
        uint8_t m_secureHash[RGCD_SECURE_HASH_SIZE] = {};
    };
};
