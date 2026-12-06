#pragma once

#include "Interface/ServiceInterface.h"
#include "Interface/ServiceProviderInterface.h"

#include "Kernel/Observable.h"
#include "Kernel/BaseLifecycle.h"
#include "Kernel/AssertionObservable.h"
#include "Kernel/Assertion.h"

#include "Config/TypeTraits.h"

namespace Mengine
{
    template<class T>
    class ServiceBase
        : public T
        , public Observable
        , protected BaseLifecycle
    {
        static_assert(TypeTraits::is_base_of<ServiceInterface, T>, "T must derive from ServiceInterface");

    public:
        ServiceBase()
            : m_serviceProvider( nullptr )
            , m_availableService( false )
            , m_initializeService( false )
            , m_deactivatedService( false )
            , m_runService( false )
        {
        }

        ~ServiceBase() override
        {
            MENGINE_ASSERTION_OBSERVABLE( this, "service '%s'"
                , SERVICE_ID( T )
            );
        }

    protected:
        const ServiceRequiredList & requiredServices() const override
        {
            static ServiceRequiredList required = {};

            return required;
        }

    protected:
        bool registerService( const ServiceInterfacePtr & _service ) override
        {
            MENGINE_UNUSED( _service );

            //Empty

            return true;
        }

        void unregisterService( const ServiceInterfacePtr & _service ) override
        {
            MENGINE_UNUSED( _service );

            //Empty
        }

    private:
        bool availableService() override
        {
            m_availableService = this->_availableService();

            return m_availableService;
        }

        bool initializeService( ServiceProviderInterface * _serviceProvider ) override
        {
            m_serviceProvider = _serviceProvider;

            if( m_availableService == false )
            {
                return true;
            }

            if( m_initializeService == true )
            {
                return true;
            }

            this->_dependencyService();

            bool successful = this->_initializeService();

            m_initializeService = successful;

            return m_initializeService;
        }

        void finalizeService() override
        {
            if( m_initializeService == false )
            {
                return;
            }

            const Char * serviceId = this->getServiceId();

            m_serviceProvider->unlinkService( serviceId );

            m_initializeService = false;

            this->_finalizeService();

            m_serviceProvider = nullptr;
        }

        void replaceService() override
        {
            this->_replaceService();
        }

        bool activateService() override
        {
            if( this->_activateService() == false )
            {
                return false;
            }

            return true;
        }

        void deactivateService() override
        {
            MENGINE_ASSERTION_FATAL( m_runService == false, "service '%s' deactivate while running"
                , this->getServiceId()
            );

            if( m_initializeService == false )
            {
                return;
            }

            if( m_deactivatedService == true )
            {
                return;
            }

            m_deactivatedService = true;

            this->_deactivateService();
        }

        bool runService() override
        {
            MENGINE_ASSERTION_FATAL( m_runService == false, "service '%s' already run"
                , this->getServiceId()
            );

            if( this->_runService() == false )
            {
                return false;
            }

            m_runService = true;

            return true;
        }

        void stopService() override
        {
            if( m_runService == false )
            {
                return;
            }

            m_runService = false;

            this->_stopService();
        }

    public:
        bool isAvailableService() const override
        {
            return m_availableService;
        }

        bool isInitializeService() const override
        {
            return m_initializeService;
        }

        bool isDeactivatedService() const override
        {
            return m_deactivatedService;
        }

        bool isRunService() const override
        {
            return m_runService;
        }

    protected:
        virtual void _dependencyService()
        {
            //Empty
        }

        virtual bool _availableService() const
        {
            return true;
        }

        virtual bool _initializeService()
        {
            //Empty

            return true;
        }

        virtual void _finalizeService()
        {
            //Empty
        }

        virtual void _replaceService()
        {
            //Empty
        }

        virtual bool _activateService()
        {
            //Empty

            return true;
        }

        virtual void _deactivateService()
        {
            //Empty
        }

        virtual bool _runService()
        {
            //Empty

            return true;
        }

        virtual void _stopService()
        {
            //Empty
        }

    private:
        void destroy() override
        {
            this->_destroyService();
            this->_destroy();

            delete this;
        }

        virtual void _destroyService()
        {
            //Empty
        }

    protected:
        ServiceProviderInterface * m_serviceProvider;

        mutable bool m_availableService;
        bool m_initializeService;
        bool m_deactivatedService;
        bool m_runService;
    };
}