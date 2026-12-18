#include "YouTubePlayablesScriptEmbedding.h"

#include "Environment/Python/PythonIncluder.h"

#include "Kernel/MemoryAllocator.h"

//////////////////////////////////////////////////////////////////////////
typedef void (*YouTubeDataCallback)( void *, uint32_t, const char * );
typedef void (*YouTubeDataCleanup)( void * );
//////////////////////////////////////////////////////////////////////////

extern "C"
{
    void mengineYouTubeSetDataRequestsEnabled( bool _enabled );
    void mengineYouTubeLoadData( uint32_t _requestId, void * _context, YouTubeDataCallback _callback, YouTubeDataCleanup _cleanup );
    void mengineYouTubeSaveData( uint32_t _requestId, const char * _data, void * _context, YouTubeDataCallback _callback, YouTubeDataCleanup _cleanup );
    void mengineYouTubeCancelDataRequest( uint32_t _requestId );
    void mengineYouTubeSendScore( int32_t _score );
    void mengineYouTubeGameReady();
}

namespace Mengine
{
    namespace Detail
    {
        //////////////////////////////////////////////////////////////////////////
        struct YouTubeDataContext
        {
            pybind::callable callback;
            pybind::args args;
        };
        //////////////////////////////////////////////////////////////////////////
        static YouTubeDataContext * makeYouTubeDataContext( const pybind::callable & _callback, const pybind::args & _args )
        {
            if( _callback.is_none() == true )
            {
                return nullptr;
            }

            return Helper::newT<YouTubeDataContext>( _callback, _args );
        }
        //////////////////////////////////////////////////////////////////////////
        static void mengineYouTubeDataResult( void * _context, uint32_t _requestId, const char * _data )
        {
            const YouTubeDataContext * context = static_cast<const YouTubeDataContext *>(_context);

            bool successful = _data != nullptr;
            const char * data = successful == true ? _data : "";
            context->callback.call_args( _requestId, successful, data, context->args );
        }
        //////////////////////////////////////////////////////////////////////////
        static void mengineYouTubeDataCleanup( void * _context )
        {
            YouTubeDataContext * context = static_cast<YouTubeDataContext *>(_context);

            Helper::deleteT( context );
        }
        //////////////////////////////////////////////////////////////////////////
        static void youTubeLoadData( uint32_t _requestId, const pybind::callable & _callback, const pybind::args & _args )
        {
            YouTubeDataContext * context = Detail::makeYouTubeDataContext( _callback, _args );

            mengineYouTubeLoadData( _requestId, context, &Detail::mengineYouTubeDataResult, &Detail::mengineYouTubeDataCleanup );
        }
        //////////////////////////////////////////////////////////////////////////
        static void youTubeSaveData( uint32_t _requestId, const char * _data, const pybind::callable & _callback, const pybind::args & _args )
        {
            YouTubeDataContext * context = Detail::makeYouTubeDataContext( _callback, _args );

            mengineYouTubeSaveData( _requestId, _data, context, &Detail::mengineYouTubeDataResult, &Detail::mengineYouTubeDataCleanup );
        }
        //////////////////////////////////////////////////////////////////////////
    }
    //////////////////////////////////////////////////////////////////////////
    bool YouTubePlayablesScriptEmbedding::embed( pybind::kernel_interface * _kernel )
    {
        mengineYouTubeSetDataRequestsEnabled( true );

        pybind::def_function_args( _kernel, "youTubeLoadData", &Detail::youTubeLoadData );
        pybind::def_function_args( _kernel, "youTubeSaveData", &Detail::youTubeSaveData );
        pybind::def_function( _kernel, "youTubeCancelDataRequest", &mengineYouTubeCancelDataRequest );
        pybind::def_function( _kernel, "youTubeSendScore", &mengineYouTubeSendScore );
        pybind::def_function( _kernel, "youTubeGameReady", &mengineYouTubeGameReady );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void YouTubePlayablesScriptEmbedding::eject( pybind::kernel_interface * _kernel )
    {
        _kernel->remove_from_module( "youTubeLoadData", nullptr );
        _kernel->remove_from_module( "youTubeSaveData", nullptr );
        _kernel->remove_from_module( "youTubeCancelDataRequest", nullptr );
        _kernel->remove_from_module( "youTubeSendScore", nullptr );
        _kernel->remove_from_module( "youTubeGameReady", nullptr );

        mengineYouTubeSetDataRequestsEnabled( false );
    }
    //////////////////////////////////////////////////////////////////////////
}
