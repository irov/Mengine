#pragma once

#include "Interface/ResourceServiceInterface.h"
#include "Interface/ThreadMutexInterface.h"
#include "Interface/FactoryInterface.h"

#include "ResourceBank.h"

#include "Kernel/Resource.h"
#include "Kernel/ServiceBase.h"
#include "Kernel/IntrusivePtrView.h"
#include "Kernel/Hashtable.h"
#include "Kernel/Vector.h"
#include "Kernel/Pair.h"
#include "Kernel/Map.h"

namespace Mengine
{
    class ResourceService
        : public ServiceBase<ResourceServiceInterface>
    {
        DECLARE_FACTORABLE( ResourceService );

    public:
        ResourceService();
        ~ResourceService() override;

    public:
        const ServiceRequiredList & requiredServices() const override;
        bool _initializeService() override;
        void _finalizeService() override;
        bool _activateService() override;
        void _deactivateService() override;

    public:
        ResourceBankInterfacePtr createResourceBank( uint32_t _reserved, const DocumentInterfacePtr & _doc ) override;

    public:
        ResourcePointer createResource( const ResourceCook & _cook, const DocumentInterfacePtr & _doc ) override;
        void removeResource( const ResourcePtr & _resource ) override;

    public:
        const ResourcePtr & getResourceReference( const ConstString & _groupName, const ConstString & _name ) const override;
        const ResourcePtr & getResourceReference( const ResourceUID & _uid ) const override;
        bool hasResource( const ConstString & _groupName, const ConstString & _name, bool _onlyGroup, ResourcePtr * const _resource ) const override;
        bool hasResource( const ResourceUID & _uid, ResourcePtr * const _resource ) const override;

    public:
        void foreachResources( const LambdaResource & _lambda ) const override;
        void foreachGroupResources( const ConstString & _groupName, const LambdaResource & _lambda ) const override;
        void foreachTagsResources( const Tags & _tags, const LambdaResource & _lambda ) const override;

    public:
        void visitResources( Visitor * _visitor ) const override;
        void visitGroupResources( const ConstString & _groupName, Visitor * _visitor ) const override;

    protected:
        void notifyEngineFinalize_();

    protected:
        ThreadMutexInterfacePtr m_mutex;

        ResourceBankPtr m_globalBank;

        typedef IntrusivePtrView<Resource> ResourcePtrView;
        typedef Vector<ResourcePtrView> VectorResources;
        typedef Map<ConstString, VectorResources> MapResourceCache;
        MapResourceCache m_resourcesCache;

        FactoryInterfacePtr m_factoryResourceBank;
    };
}
