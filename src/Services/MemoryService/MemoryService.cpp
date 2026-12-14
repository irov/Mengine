#include "MemoryService.h"

#include "Interface/ApplicationLifecycleInterface.h"
#include "Interface/NotificationServiceInterface.h"
#include "Interface/ThreadSystemInterface.h"

#include "Kernel/EnumeratorHelper.h"
#include "Kernel/FactoryPool.h"
#include "Kernel/AssertionFactory.h"
#include "Kernel/AssertionMemoryPanic.h"
#include "Kernel/AssertionAllocator.h"
#include "Kernel/Logger.h"
#include "Kernel/NotificationHelper.h"
#include "Kernel/ThreadMutexScope.h"
#include "Kernel/ThreadMutexHelper.h"

#include "Config/StdAlgorithm.h"

//////////////////////////////////////////////////////////////////////////
SERVICE_FACTORY( MemoryService, Mengine::MemoryService );
//////////////////////////////////////////////////////////////////////////
namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    MemoryService::MemoryService()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    MemoryService::~MemoryService()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    const ServiceRequiredList & MemoryService::requiredServices() const
    {
        static const ServiceRequiredList required = {
            SERVICE_ID( ThreadSystemInterface ),
            SERVICE_ID( NotificationServiceInterface )
        };

        return required;
    }
    //////////////////////////////////////////////////////////////////////////
    bool MemoryService::_initializeService()
    {
        m_memoryCacheMutex = Helper::createThreadMutex( MENGINE_DOCUMENT_FACTORABLE );

        if( m_memoryCacheMutex == nullptr )
        {
            LOGGER_ERROR( "failed to create memory cache mutex" );

            return false;
        }

        m_factoryMemoryCacheBuffer = Helper::makeFactoryPoolWithMutex<MemoryCacheBuffer, 16>( MENGINE_DOCUMENT_FACTORABLE );
        m_factoryMemoryCacheInput = Helper::makeFactoryPoolWithMutex<MemoryCacheInput, 16>( MENGINE_DOCUMENT_FACTORABLE );
        m_factoryMemoryProxyInput = Helper::makeFactoryPoolWithMutex<MemoryProxyInput, 16>( MENGINE_DOCUMENT_FACTORABLE );
        m_factoryMemoryInput = Helper::makeFactoryPoolWithMutex<MemoryInput, 16>( MENGINE_DOCUMENT_FACTORABLE );
        m_factoryMemoryBuffer = Helper::makeFactoryPoolWithMutex<MemoryBuffer, 16>( MENGINE_DOCUMENT_FACTORABLE );
        m_factoryMemoryProxy = Helper::makeFactoryPoolWithMutex<MemoryProxy, 16>( MENGINE_DOCUMENT_FACTORABLE );

        NOTIFICATION_ADDOBSERVERMETHOD_THIS( NOTIFICATOR_APPLICATION_DID_RECEIVE_MEMORY_WARNING, &MemoryService::notifyApplicationDidReceiveMemoryWarning_, MENGINE_DOCUMENT_FACTORABLE );
        NOTIFICATION_ADDOBSERVERMETHOD_THIS( NOTIFICATOR_APPLICATION_DID_RECEIVE_TRIM_MEMORY, &MemoryService::notifyApplicationDidReceiveTrimMemory_, MENGINE_DOCUMENT_FACTORABLE );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void MemoryService::_finalizeService()
    {
        NOTIFICATION_REMOVEOBSERVER_THIS( NOTIFICATOR_APPLICATION_DID_RECEIVE_MEMORY_WARNING );
        NOTIFICATION_REMOVEOBSERVER_THIS( NOTIFICATOR_APPLICATION_DID_RECEIVE_TRIM_MEMORY );

        this->clearCacheBuffers();

        MENGINE_ASSERTION_FACTORY_EMPTY( m_factoryMemoryBuffer );
        MENGINE_ASSERTION_FACTORY_EMPTY( m_factoryMemoryProxy );
        MENGINE_ASSERTION_FACTORY_EMPTY( m_factoryMemoryCacheBuffer );
        MENGINE_ASSERTION_FACTORY_EMPTY( m_factoryMemoryCacheInput );
        MENGINE_ASSERTION_FACTORY_EMPTY( m_factoryMemoryProxyInput );
        MENGINE_ASSERTION_FACTORY_EMPTY( m_factoryMemoryInput );

        m_memoryCacheMutex = nullptr;

        m_factoryMemoryBuffer = nullptr;
        m_factoryMemoryProxy = nullptr;
        m_factoryMemoryCacheBuffer = nullptr;
        m_factoryMemoryCacheInput = nullptr;
        m_factoryMemoryProxyInput = nullptr;
        m_factoryMemoryInput = nullptr;

        MENGINE_ASSERTION_ALLOCATOR( "memory" );
    }
    //////////////////////////////////////////////////////////////////////////
    bool MemoryService::_activateService()
    {
        //Empty

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void MemoryService::_deactivateService()
    {
        this->clearCacheBuffers();
    }
    //////////////////////////////////////////////////////////////////////////
    UniqueId MemoryService::lockBuffer( size_t _size, void ** const _memory, const DocumentInterfacePtr & _doc )
    {        
        MENGINE_THREAD_MUTEX_SCOPE( m_memoryCacheMutex );

        UniqueId buffer_id =
            this->lockBufferNoMutex_( _size, _memory, _doc );

        return buffer_id;
    }
    //////////////////////////////////////////////////////////////////////////
    UniqueId MemoryService::lockBufferNoMutex_( size_t _size, void ** const _memory, const DocumentInterfacePtr & _doc )
    {
        MENGINE_UNUSED( _doc );

        size_t minSize = 0;
        size_t maxSize = MENGINE_UNKNOWN_SIZE;

        const VectorCacheBufferMemory::size_type invalidIndex = MENGINE_UNKNOWN_SIZE;

        VectorCacheBufferMemory::size_type minIndex = invalidIndex;
        VectorCacheBufferMemory::size_type maxIndex = invalidIndex;

        for( VectorCacheBufferMemory::size_type
            it = 0,
            it_end = m_buffers.size();
            it != it_end;
            ++it )
        {
            CacheBufferMemory & buffer = m_buffers[it];

            if( buffer.lock == true )
            {
                continue;
            }

            if( buffer.size > minSize && buffer.size <= _size )
            {
                minSize = buffer.size;
                minIndex = it;
            }

            if( buffer.size < maxSize && buffer.size >= _size )
            {
                maxSize = buffer.size;
                maxIndex = it;
            }
        }

        if( maxIndex != invalidIndex )
        {
            CacheBufferMemory & buffer = m_buffers[maxIndex];

            buffer.lock = true;

#if defined(MENGINE_DOCUMENT_ENABLE)
            buffer.doc = _doc;
#endif

            * _memory = buffer.memory;

            return buffer.id;
        }
        else if( minIndex != invalidIndex )
        {
            CacheBufferMemory & buffer = m_buffers[minIndex];

            Helper::deallocateMemory( buffer.memory, "memory" );

            void * memory = Helper::allocateMemory( _size, "memory" );

            MENGINE_ASSERTION_MEMORY_PANIC( memory, "invalid realloc %p memory %zu to %zu (doc: %s)"
                , buffer.memory
                , buffer.size
                , _size
                , MENGINE_DOCUMENT_STR( _doc )
            );

            buffer.memory = memory;
            buffer.size = _size;
            buffer.lock = true;

#if defined(MENGINE_DOCUMENT_ENABLE)
            buffer.doc = _doc;
#endif

            * _memory = buffer.memory;

            return buffer.id;
        }

        void * memory = Helper::allocateMemory( _size, "memory" );

        MENGINE_ASSERTION_MEMORY_PANIC( memory, "invalid malloc memory %zu (doc: %s)"
            , _size
            , MENGINE_DOCUMENT_STR( _doc )
        );

        UniqueId new_id = Helper::generateUniqueIdentity();

        CacheBufferMemory buffer;
        buffer.id = new_id;
        buffer.memory = memory;
        buffer.size = _size;
        buffer.lock = true;

#if defined(MENGINE_DOCUMENT_ENABLE)
        buffer.doc = _doc;
#endif

        m_buffers.emplace_back( buffer );

        *_memory = buffer.memory;

        return new_id;
    }
    //////////////////////////////////////////////////////////////////////////
    void MemoryService::unlockBuffer( UniqueId _bufferId )
    {
        MENGINE_THREAD_MUTEX_SCOPE( m_memoryCacheMutex );

        for( CacheBufferMemory & buffer : m_buffers )
        {
            if( buffer.id != _bufferId )
            {
                continue;
            }

            buffer.lock = false;

            break;
        }
    }
    //////////////////////////////////////////////////////////////////////////
    void MemoryService::clearCacheBuffers()
    {
        MENGINE_THREAD_MUTEX_SCOPE( m_memoryCacheMutex );

        StdAlgorithm::erase_if( m_buffers, []( const CacheBufferMemory & _buffer )
        {
            if( _buffer.lock == true )
            {
                return false;
            }

            Helper::deallocateMemory( _buffer.memory, "memory" );

            return true;
        } );
    }
    //////////////////////////////////////////////////////////////////////////
    MemoryBufferInterfacePtr MemoryService::createMemoryCacheBuffer( const DocumentInterfacePtr & _doc )
    {
        MemoryCacheBufferPtr memoryBuffer = m_factoryMemoryCacheBuffer->createObject( _doc );

        MENGINE_ASSERTION_MEMORY_PANIC( memoryBuffer, "invalid create memory cache buffer" );

        memoryBuffer->setMemoryService( this );

        return memoryBuffer;
    }
    //////////////////////////////////////////////////////////////////////////
    MemoryCacheInputInterfacePtr MemoryService::createMemoryCacheInput( const DocumentInterfacePtr & _doc )
    {
        MemoryCacheInputPtr memoryCache = m_factoryMemoryCacheInput->createObject( _doc );

        MENGINE_ASSERTION_MEMORY_PANIC( memoryCache, "invalid create memory cache input" );

        memoryCache->setMemoryService( this );

        return memoryCache;
    }
    //////////////////////////////////////////////////////////////////////////
    MemoryProxyInputInterfacePtr MemoryService::createMemoryProxyInput( const DocumentInterfacePtr & _doc )
    {
        MemoryProxyInputPtr memoryProxy = m_factoryMemoryProxyInput->createObject( _doc );

        MENGINE_ASSERTION_MEMORY_PANIC( memoryProxy, "invalid create memory proxy input" );

        return memoryProxy;
    }
    //////////////////////////////////////////////////////////////////////////
    MemoryInputInterfacePtr MemoryService::createMemoryInput( const DocumentInterfacePtr & _doc )
    {
        MemoryInputPtr memory = m_factoryMemoryInput->createObject( _doc );

        MENGINE_ASSERTION_MEMORY_PANIC( memory, "invalid create memory input" );

        return memory;
    }
    //////////////////////////////////////////////////////////////////////////
    MemoryBufferInterfacePtr MemoryService::createMemoryBuffer( const DocumentInterfacePtr & _doc )
    {
        MemoryPtr memory = m_factoryMemoryBuffer->createObject( _doc );

        MENGINE_ASSERTION_MEMORY_PANIC( memory, "invalid create memory buffer" );

        return memory;
    }
    //////////////////////////////////////////////////////////////////////////
    MemoryProxyInterfacePtr MemoryService::createMemoryProxy( const DocumentInterfacePtr & _doc )
    {
        MemoryProxyPtr memory = m_factoryMemoryProxy->createObject( _doc );

        MENGINE_ASSERTION_MEMORY_PANIC( memory, "invalid create memory proxy" );

        return memory;
    }
    //////////////////////////////////////////////////////////////////////////
    void MemoryService::notifyApplicationDidReceiveMemoryWarning_()
    {
        this->clearCacheBuffers();
    }
    //////////////////////////////////////////////////////////////////////////
    void MemoryService::notifyApplicationDidReceiveTrimMemory_( int32_t _level )
    {
        if( _level < TRIM_MEMORY_RUNNING_LOW )
        {
            return;
        }

        if( _level >= TRIM_MEMORY_UI_HIDDEN && _level < TRIM_MEMORY_BACKGROUND )
        {
            return;
        }

        this->clearCacheBuffers();
    }
    //////////////////////////////////////////////////////////////////////////
}
