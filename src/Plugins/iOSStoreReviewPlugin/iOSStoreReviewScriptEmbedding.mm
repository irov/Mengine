#include "iOSStoreReviewScriptEmbedding.h"

#include "Environment/Python/PythonIncluder.h"

#import "iOSStoreReviewPlugin.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    namespace Detail
    {
        //////////////////////////////////////////////////////////////////////////
        static void iOSStoreReviewPlugin_launchTheInAppReview( bool _eligibility )
        {
            [[iOSStoreReviewPlugin sharedInstance] launchTheInAppReview:_eligibility];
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

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void iOSStoreReviewScriptEmbedding::eject( pybind::kernel_interface * _kernel )
    {
        _kernel->remove_from_module( "iOSStoreReviewLaunchTheInAppReview", nullptr );
    }
    //////////////////////////////////////////////////////////////////////////
}
