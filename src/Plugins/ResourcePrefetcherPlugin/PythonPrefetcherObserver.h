#pragma once

#include "Interface/PrefetcherObserverInterface.h"

#include "Environment/Python/PythonCallbackProvider.h"

#include "Kernel/Factorable.h"

#include "Config/Atomic.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    class PythonPrefetcherObserver
        : public PrefetcherObserverInterface
        , public PythonCallbackProvider
        , public Factorable
    {
        DECLARE_FACTORABLE( PythonPrefetcherObserver );

    public:
        PythonPrefetcherObserver( const pybind::callable & _cb, const pybind::args & _args );
        ~PythonPrefetcherObserver() override;

    public:
        uint32_t getCount() const;

    protected:
        void onPrefetchIgnored() override;
        void onPrefetchAlreadyExist() override;
        void onPrefetchPreparation() override;
        bool onPrefetchRun() override;
        void onPrefetchCancel() override;
        void onPrefetchComplete( bool _successful ) override;

    protected:
        AtomicUInt32 m_count;
        AtomicBool m_successful;
    };
    //////////////////////////////////////////////////////////////////////////
    typedef IntrusivePtr<PythonPrefetcherObserver, PrefetcherObserverInterface> PythonPrefetcherObserverPtr;
    //////////////////////////////////////////////////////////////////////////
}
