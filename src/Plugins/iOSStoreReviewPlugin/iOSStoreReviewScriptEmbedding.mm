#include "iOSStoreReviewScriptEmbedding.h"

#include "Environment/Python/PythonIncluder.h"

#import "iOSStoreReviewPlugin.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    namespace Detail
    {
        //////////////////////////////////////////////////////////////////////////
        static void iOSStoreReviewPlugin_launchTheInAppReview()
        {
            [[iOSStoreReviewPlugin sharedInstance] launchTheInAppReview];
        }
        //////////////////////////////////////////////////////////////////////////
        static void iOSStoreReviewPlugin_requestReviewIfEligible()
        {
            [[iOSStoreReviewPlugin sharedInstance] requestReviewIfEligible];
        }
        //////////////////////////////////////////////////////////////////////////
    }
    //////////////////////////////////////////////////////////////////////////
    iOSStoreReviewScriptEmbedding::iOSStoreReviewScriptEmbedding()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    iOSStoreReviewScriptEmbedding::~iOSStoreReviewScriptEmbedding()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    bool iOSStoreReviewScriptEmbedding::embed( pybind::kernel_interface * _kernel )
    {
        pybind::def_function( _kernel, "iOSStoreReviewLaunchTheInAppReview", &Detail::iOSStoreReviewPlugin_launchTheInAppReview );
        pybind::def_function( _kernel, "iOSStoreReviewRequestIfEligible", &Detail::iOSStoreReviewPlugin_requestReviewIfEligible );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void iOSStoreReviewScriptEmbedding::eject( pybind::kernel_interface * _kernel )
    {
        _kernel->remove_from_module( "iOSStoreReviewLaunchTheInAppReview", nullptr );
        _kernel->remove_from_module( "iOSStoreReviewRequestIfEligible", nullptr );
    }
    //////////////////////////////////////////////////////////////////////////
}
