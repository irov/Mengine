#include "PythonPrefetcherObserver.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    PythonPrefetcherObserver::PythonPrefetcherObserver( const pybind::callable & _cb, const pybind::args & _args )
        : PythonCallbackProvider( _cb, _args )
        , m_count( 0 )
        , m_successful( true )
    {
    }
    //////////////////////////////////////////////////////////////////////////
    PythonPrefetcherObserver::~PythonPrefetcherObserver()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    uint32_t PythonPrefetcherObserver::getCount() const
    {
        return m_count;
    }
    //////////////////////////////////////////////////////////////////////////
    void PythonPrefetcherObserver::onPrefetchIgnored()
    {
        //Empty
    }
    //////////////////////////////////////////////////////////////////////////
    void PythonPrefetcherObserver::onPrefetchAlreadyExist()
    {
        //Empty
    }
    //////////////////////////////////////////////////////////////////////////
    void PythonPrefetcherObserver::onPrefetchPreparation()
    {
        ++m_count;
    }
    //////////////////////////////////////////////////////////////////////////
    bool PythonPrefetcherObserver::onPrefetchRun()
    {
        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void PythonPrefetcherObserver::onPrefetchCancel()
    {
        this->onPrefetchComplete( false );
    }
    //////////////////////////////////////////////////////////////////////////
    void PythonPrefetcherObserver::onPrefetchComplete( bool _successful )
    {
        if( _successful == false )
        {
            m_successful = false;
        }

        if( --m_count != 0 )
        {
            return;
        }

        bool successful = m_successful;

        this->call_cb( successful );
    }
    //////////////////////////////////////////////////////////////////////////
}
