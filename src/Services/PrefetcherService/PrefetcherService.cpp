#include "PrefetcherService.h"

#include "Interface/ConfigServiceInterface.h"
#include "Interface/OptionsServiceInterface.h"
#include "Interface/ThreadSystemInterface.h"
#include "Interface/ThreadServiceInterface.h"
#include "Interface/DataServiceInterface.h"

#include "ThreadTaskPrefetchImageDecoder.h"
#include "ThreadTaskPrefetchSoundDecoder.h"
#include "ThreadTaskPrefetchDataflow.h"
#include "ThreadTaskPrefetchStream.h"

#include "Kernel/FactoryPool.h"
#include "Kernel/AssertionFactory.h"
#include "Kernel/AssertionMemoryPanic.h"
#include "Kernel/Logger.h"
#include "Kernel/ConstStringHelper.h"
#include "Kernel/FileGroupHelper.h"
#include "Kernel/ConfigHelper.h"
#include "Kernel/OptionHelper.h"
#include "Kernel/Stringstream.h"

#include "Config/StdUtility.h"

//////////////////////////////////////////////////////////////////////////
SERVICE_FACTORY( PrefetcherService, Mengine::PrefetcherService );
//////////////////////////////////////////////////////////////////////////
namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    PrefetcherService::PrefetcherService()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    PrefetcherService::~PrefetcherService()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    const ServiceRequiredList & PrefetcherService::requiredServices() const
    {
        static const ServiceRequiredList required = {
            SERVICE_ID( ThreadServiceInterface ),
            SERVICE_ID( ThreadSystemInterface ),
            SERVICE_ID( ConfigServiceInterface ),
            SERVICE_ID( OptionsServiceInterface )
        };

        return required;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PrefetcherService::_availableService() const
    {
        if( THREAD_SYSTEM()
            ->isThreadSupported() == false )
        {
            return false;
        }

        bool Engine_PrefetcherServiceAvailable = CONFIG_VALUE_BOOLEAN( "Engine", "PrefetcherServiceAvailable", true );

        if( Engine_PrefetcherServiceAvailable == false )
        {
            return false;
        }

        if( HAS_OPTION( "noprefetch" ) == true )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PrefetcherService::_initializeService()
    {
        uint32_t PrefetcherService_ThreadCount = CONFIG_VALUE_INTEGER( "PrefetcherService", "ThreadCount", 2 );
        uint32_t PrefetcherService_PacketSize = CONFIG_VALUE_INTEGER( "PrefetcherService", "PacketSize", 64 );

        m_threadQueue = THREAD_SERVICE()
            ->createTaskQueue( PrefetcherService_PacketSize, MENGINE_DOCUMENT_FACTORABLE );

        for( uint32_t index = 0; index != PrefetcherService_ThreadCount; ++index )
        {
            Stringstream ss;
            ss << "PrefetcherService_" << index;
            ConstString processorName = Helper::stringizeString( ss.str() );

            THREAD_SERVICE()
                ->createThreadProcessor( processorName, MENGINE_THREAD_DESCRIPTION( "MNGPrefetcher" ), ETP_BELOW_NORMAL, MENGINE_DOCUMENT_FACTORABLE );

            m_threads.emplace_back( processorName );

            m_threadQueue->addThread( processorName );
        }

        m_factoryThreadTaskPrefetchImageDecoder = Helper::makeFactoryPoolWithMutex<ThreadTaskPrefetchImageDecoder, 16>( MENGINE_DOCUMENT_FACTORABLE );
        m_factoryThreadTaskPrefetchSoundDecoder = Helper::makeFactoryPoolWithMutex<ThreadTaskPrefetchSoundDecoder, 16>( MENGINE_DOCUMENT_FACTORABLE );
        m_factoryThreadTaskPrefetchDataflow = Helper::makeFactoryPoolWithMutex<ThreadTaskPrefetchDataflow, 16>( MENGINE_DOCUMENT_FACTORABLE );
        m_factoryThreadTaskPrefetchStream = Helper::makeFactoryPoolWithMutex<ThreadTaskPrefetchStream, 16>( MENGINE_DOCUMENT_FACTORABLE );

        m_factoryPrefetchReceiver = Helper::makeFactoryPoolWithMutex<PrefetchReceiver, 256>( MENGINE_DOCUMENT_FACTORABLE );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void PrefetcherService::_finalizeService()
    {
        if( this->isAvailableService() == false )
        {
            return;
        }

        MENGINE_ASSERTION_FACTORY_EMPTY( m_factoryThreadTaskPrefetchImageDecoder );
        MENGINE_ASSERTION_FACTORY_EMPTY( m_factoryThreadTaskPrefetchSoundDecoder );
        MENGINE_ASSERTION_FACTORY_EMPTY( m_factoryThreadTaskPrefetchDataflow );
        MENGINE_ASSERTION_FACTORY_EMPTY( m_factoryThreadTaskPrefetchStream );

        m_factoryThreadTaskPrefetchImageDecoder = nullptr;
        m_factoryThreadTaskPrefetchSoundDecoder = nullptr;
        m_factoryThreadTaskPrefetchDataflow = nullptr;
        m_factoryThreadTaskPrefetchStream = nullptr;

        MENGINE_ASSERTION_FACTORY_EMPTY( m_factoryPrefetchReceiver );

        m_factoryPrefetchReceiver = nullptr;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PrefetcherService::_activateService()
    {
        //Empty

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void PrefetcherService::_deactivateService()
    {
        if( this->isAvailableService() == false )
        {
            return;
        }

        for( const HashtablePrefetchReceiver::value_type & value : m_prefetchReceivers )
        {
            const PrefetchReceiverPtr & receiver = value.element;

            receiver->finalize();
        }

        m_prefetchReceivers.clear();

        ThreadQueueInterfacePtr threadQueue = StdUtility::move( m_threadQueue );

        if( threadQueue != nullptr )
        {
            THREAD_SERVICE()
                ->cancelTaskQueue( threadQueue );
        }

        for( const ConstString & threadName : m_threads )
        {
            THREAD_SERVICE()
                ->destroyThreadProcessor( threadName );
        }

        m_threads.clear();

        this->dispatchCancelledPrefetches_();
    }
    //////////////////////////////////////////////////////////////////////////
    void PrefetcherService::_preUpdate()
    {
        this->dispatchCancelledPrefetches_();
    }
    //////////////////////////////////////////////////////////////////////////
    void PrefetcherService::dispatchCancelledPrefetches_()
    {
        VectorPrefetchObservers cancelledObservers;
        cancelledObservers.swap( m_cancelledObservers );

        for( const PrefetcherObserverInterfacePtr & observer : cancelledObservers )
        {
            observer->onPrefetchCancel();
        }
    }
    //////////////////////////////////////////////////////////////////////////
    void PrefetcherService::cancelPrefetch_( const ThreadTaskPrefetchPtr & _prefetcher )
    {
        PrefetcherObserverInterfacePtr observer = _prefetcher->cancelAndTakeObserver();

        if( observer != nullptr )
        {
            m_cancelledObservers.emplace_back( StdUtility::move( observer ) );
        }
    }
    //////////////////////////////////////////////////////////////////////////
    bool PrefetcherService::addPrefetchTask( const ThreadTaskInterfacePtr & _task )
    {
        if( _task == nullptr )
        {
            return false;
        }

        if( m_threadQueue == nullptr )
        {
            return false;
        }

        if( m_threads.empty() == true )
        {
            return false;
        }

        m_threadQueue->addTask( _task );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PrefetcherService::prefetchImageDecoder( const ContentInterfacePtr & _content, const PrefetcherObserverInterfacePtr & _observer )
    {
        if( m_threadQueue == nullptr )
        {
            _observer->onPrefetchIgnored();

            return true;
        }

        if( m_threadQueue == nullptr )
        {
            _observer->onPrefetchIgnored();

            return true;
        }

        PrefetchReceiverPtr receiver;
        if( this->hasPrefetch_( _content, &receiver ) == true )
        {
            receiver->acquire();

            _observer->onPrefetchAlreadyExist();

            return true;
        }

        ThreadTaskPrefetchImageDecoderPtr task = m_factoryThreadTaskPrefetchImageDecoder->createObject( MENGINE_DOCUMENT_FACTORABLE );

        MENGINE_ASSERTION_MEMORY_PANIC( task, "invalid create task" );

        task->initialize( _content, _observer );

        PrefetchReceiverPtr new_receiver = m_factoryPrefetchReceiver->createObject( MENGINE_DOCUMENT_FACTORABLE );

        if( new_receiver->initialize( task ) == false )
        {
            return false;
        }

        const FileGroupInterfacePtr & fileGroup = _content->getFileGroup();
        const FilePath & filePath = _content->getFilePath();
        
        m_prefetchReceivers.emplace( fileGroup, filePath, new_receiver );

        m_threadQueue->addTask( task );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PrefetcherService::getImageDecoder( const ContentInterfacePtr & _content, ImageDecoderInterfacePtr * const _decoder )
    {
        if( this->isAvailableService() == false )
        {
            return false;
        }

        PrefetchReceiverPtr receiver;
        if( this->getPrefetch_( _content, &receiver ) == false )
        {
            return false;
        }

        const ThreadTaskPrefetchPtr & prefetcher = receiver->getPrefetcher();

        ThreadTaskPrefetchImageDecoderPtr prefetcherImageDecoder = ThreadTaskPrefetchImageDecoderPtr::from( prefetcher );

        const ImageDecoderInterfacePtr & prefetch_decoder = prefetcherImageDecoder->getDecoder();

        if( prefetch_decoder == nullptr )
        {
            return false;
        }

        *_decoder = prefetch_decoder;

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PrefetcherService::prefetchSoundDecoder( const ContentInterfacePtr & _content, const PrefetcherObserverInterfacePtr & _observer )
    {
        if( m_threadQueue == nullptr )
        {
            _observer->onPrefetchIgnored();

            return true;
        }

        if( m_threadQueue == nullptr )
        {
            _observer->onPrefetchIgnored();

            return true;
        }

        PrefetchReceiverPtr receiver;
        if( this->hasPrefetch_( _content, &receiver ) == true )
        {
            receiver->acquire();

            _observer->onPrefetchAlreadyExist();

            return true;
        }

        ThreadTaskPrefetchSoundDecoderPtr task = m_factoryThreadTaskPrefetchSoundDecoder->createObject( MENGINE_DOCUMENT_FACTORABLE );

        MENGINE_ASSERTION_MEMORY_PANIC( task, "invalid create task" );

        task->initialize( _content, _observer );

        PrefetchReceiverPtr new_receiver = m_factoryPrefetchReceiver->createObject( MENGINE_DOCUMENT_FACTORABLE );

        if( new_receiver->initialize( task ) == false )
        {
            return false;
        }

        const FileGroupInterfacePtr & fileGroup = _content->getFileGroup();
        const FilePath & filePath = _content->getFilePath();

        m_prefetchReceivers.emplace( fileGroup, filePath, new_receiver );

        m_threadQueue->addTask( task );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PrefetcherService::getSoundDecoder( const ContentInterfacePtr & _content, SoundDecoderInterfacePtr * const _decoder )
    {
        if( this->isAvailableService() == false )
        {
            return false;
        }

        PrefetchReceiverPtr receiver;
        if( this->getPrefetch_( _content, &receiver ) == false )
        {
            return false;
        }

        const ThreadTaskPrefetchPtr & prefetcher = receiver->getPrefetcher();

        ThreadTaskPrefetchSoundDecoderPtr prefetcherSoundDecoder = ThreadTaskPrefetchSoundDecoderPtr::from( prefetcher );

        const SoundDecoderInterfacePtr & prefetch_decoder = prefetcherSoundDecoder->getDecoder();

        if( prefetch_decoder == nullptr )
        {
            return false;
        }

        *_decoder = prefetch_decoder;

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PrefetcherService::prefetchData( const ContentInterfacePtr & _content, const DataflowContext * _context, const PrefetcherObserverInterfacePtr & _observer )
    {
        if( m_threadQueue == nullptr )
        {
            _observer->onPrefetchIgnored();

            return true;
        }

        if( m_threadQueue == nullptr )
        {
            _observer->onPrefetchIgnored();

            return true;
        }

        PrefetchReceiverPtr receiver;
        if( this->hasPrefetch_( _content, &receiver ) == true )
        {
            receiver->acquire();

            _observer->onPrefetchAlreadyExist();

            return true;
        }

        ThreadTaskPrefetchDataflowPtr task = m_factoryThreadTaskPrefetchDataflow->createObject( MENGINE_DOCUMENT_FACTORABLE );

        MENGINE_ASSERTION_MEMORY_PANIC( task, "invalid create task" );

        task->initialize( _content, _observer );

        task->setDataflowContext( *_context );

        PrefetchReceiverPtr new_receiver = m_factoryPrefetchReceiver->createObject( MENGINE_DOCUMENT_FACTORABLE );

        if( new_receiver->initialize( task ) == false )
        {
            return false;
        }

        const FileGroupInterfacePtr & fileGroup = _content->getFileGroup();
        const FilePath & filePath = _content->getFilePath();

        m_prefetchReceivers.emplace( fileGroup, filePath, new_receiver );

        m_threadQueue->addTask( task );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PrefetcherService::getData( const ContentInterfacePtr & _content, DataInterfacePtr * const _data )
    {
        if( this->isAvailableService() == false )
        {
            return false;
        }

        PrefetchReceiverPtr receiver;
        if( this->getPrefetch_( _content, &receiver ) == false )
        {
            return false;
        }

        const ThreadTaskPrefetchPtr & prefetcher = receiver->getPrefetcher();

        ThreadTaskPrefetchDataflowPtr prefetcherDataflow = ThreadTaskPrefetchDataflowPtr::from( prefetcher );

        const DataInterfacePtr & prefetch_data = prefetcherDataflow->getData();

        if( prefetch_data == nullptr )
        {
            return false;
        }

        *_data = prefetch_data;

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PrefetcherService::popData( const ContentInterfacePtr & _content, DataInterfacePtr * const _data )
    {
        if( this->isAvailableService() == false )
        {
            return false;
        }

        ThreadTaskPrefetchPtr prefetcher;
        if( this->popPrefetch_( _content, &prefetcher ) == false )
        {
            return false;
        }

        ThreadTaskPrefetchDataflowPtr prefetcherDataflow = ThreadTaskPrefetchDataflowPtr::from( prefetcher );

        const DataInterfacePtr & prefetch_data = prefetcherDataflow->getData();

        if( prefetch_data == nullptr )
        {
            return false;
        }

        *_data = prefetch_data;

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PrefetcherService::prefetchStream( const ContentInterfacePtr & _content, const ArchivatorInterfacePtr & _archivator, uint32_t _magicNumber, uint32_t _magicVersion, const PrefetcherObserverInterfacePtr & _observer )
    {
        if( m_threadQueue == nullptr )
        {
            _observer->onPrefetchIgnored();

            return true;
        }

        if( m_threadQueue == nullptr )
        {
            _observer->onPrefetchIgnored();

            return true;
        }

        PrefetchReceiverPtr receiver;
        if( this->hasPrefetch_( _content, &receiver ) == true )
        {
            receiver->acquire();

            _observer->onPrefetchAlreadyExist();

            return true;
        }

        ThreadTaskPrefetchStreamPtr task = m_factoryThreadTaskPrefetchStream->createObject( MENGINE_DOCUMENT_FACTORABLE );

        MENGINE_ASSERTION_MEMORY_PANIC( task, "invalid create task" );

        task->initialize( _content, _observer );

        task->setArchivator( _archivator );
        task->setMagicNumber( _magicNumber );
        task->setMagicVersion( _magicVersion );

        PrefetchReceiverPtr new_receiver = m_factoryPrefetchReceiver->createObject( MENGINE_DOCUMENT_FACTORABLE );

        if( new_receiver->initialize( task ) == false )
        {
            return false;
        }

        const FileGroupInterfacePtr & fileGroup = _content->getFileGroup();
        const FilePath & filePath = _content->getFilePath();

        m_prefetchReceivers.emplace( fileGroup, filePath, new_receiver );

        m_threadQueue->addTask( task );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PrefetcherService::getStream( const ContentInterfacePtr & _content, MemoryInterfacePtr * const _memory )
    {
        if( this->isAvailableService() == false )
        {
            return false;
        }

        PrefetchReceiverPtr receiver;
        if( this->getPrefetch_( _content, &receiver ) == false )
        {
            return false;
        }

        const ThreadTaskPrefetchPtr & prefetcher = receiver->getPrefetcher();

        ThreadTaskPrefetchStreamPtr prefetcherStream = ThreadTaskPrefetchStreamPtr::from( prefetcher );

        const MemoryInterfacePtr & prefetch_memory = prefetcherStream->getMemory();

        if( prefetch_memory == nullptr )
        {
            return false;
        }

        *_memory = prefetch_memory;

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PrefetcherService::unfetch( const ContentInterfacePtr & _content )
    {
        if( this->isAvailableService() == false )
        {
            return false;
        }

        const FileGroupInterfacePtr & fileGroup = _content->getFileGroup();
        const FilePath & filePath = _content->getFilePath();

        const PrefetchReceiverPtr & receiver = m_prefetchReceivers.find( fileGroup, filePath );

        if( receiver == nullptr )
        {
            return false;
        }

        if( receiver->release() == false )
        {
            return true;
        }

        ThreadTaskPrefetchPtr prefetcher = receiver->getPrefetcher();

        m_prefetchReceivers.erase( fileGroup, filePath );

        this->cancelPrefetch_( prefetcher );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void PrefetcherService::foreachPrefetches( const LambdaPrefetchTask & _lambda ) const
    {
        if( this->isAvailableService() == false )
        {
            return;
        }

        for( const HashtablePrefetchReceiver::value_type & value : m_prefetchReceivers )
        {
            const ThreadTaskPrefetchPtr & prefetcher = value.element->getPrefetcher();

            _lambda( prefetcher );
        }
    }
    //////////////////////////////////////////////////////////////////////////
    void PrefetcherService::visitPrefetches( Visitor * _visitor ) const
    {
        if( this->isAvailableService() == false )
        {
            return;
        }

        for( const HashtablePrefetchReceiver::value_type & value : m_prefetchReceivers )
        {
            const ThreadTaskPrefetchPtr & prefetcher = value.element->getPrefetcher();

            prefetcher->visit( _visitor );
        }
    }
    //////////////////////////////////////////////////////////////////////////
    bool PrefetcherService::hasPrefetch_( const ContentInterfacePtr & _content, PrefetchReceiverPtr * const _receiver ) const
    {
        const FileGroupInterfacePtr & fileGroup = _content->getFileGroup();
        const FilePath & filePath = _content->getFilePath();

        const PrefetchReceiverPtr & receiver = m_prefetchReceivers.find( fileGroup, filePath );

        if( receiver == nullptr )
        {
            return false;
        }

        *_receiver = receiver;

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PrefetcherService::getPrefetch_( const ContentInterfacePtr & _content, PrefetchReceiverPtr * const _receiver ) const
    {
        PrefetchReceiverPtr receiver;
        if( this->hasPrefetch_( _content, &receiver ) == false )
        {
            return false;
        }

        const ThreadTaskPrefetchPtr & prefetcher = receiver->getPrefetcher();

        if( prefetcher->isComplete() == false )
        {
            return false;
        }

        if( prefetcher->isSuccessful() == false )
        {
            return false;
        }

        *_receiver = receiver;

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PrefetcherService::popPrefetch_( const ContentInterfacePtr & _content, ThreadTaskPrefetchPtr * const _prefetch )
    {
        const FileGroupInterfacePtr & fileGroup = _content->getFileGroup();
        const FilePath & filePath = _content->getFilePath();

        const PrefetchReceiverPtr & receiver = m_prefetchReceivers.find( fileGroup, filePath );

        if( receiver == nullptr )
        {
            return false;
        }

        ThreadTaskPrefetchPtr prefetcher = receiver->getPrefetcher();

        bool successful = false;

        if( prefetcher->isComplete() == true )
        {
            successful = prefetcher->isSuccessful();
        }

        if( successful == false )
        {
            receiver->finalize();

            m_prefetchReceivers.erase( fileGroup, filePath );

            this->cancelPrefetch_( prefetcher );

            return false;
        }

        *_prefetch = prefetcher;

        if( receiver->release() == false )
        {
            return true;
        }

        m_prefetchReceivers.erase( fileGroup, filePath );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
}