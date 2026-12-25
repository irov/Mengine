#include "iOSOpButtonScriptEmbedding.h"

#import "iOSOpButtonPlugin.h"

#include "Plugins/iOSNativePythonPlugin/iOSNativePythonTypeCast.h"

#include "Environment/Python/PythonIncluder.h"

@import OpButtonSDK;

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    namespace Detail
    {
        //////////////////////////////////////////////////////////////////////////
        static bool opButtonIsInitialized()
        {
            if( [OpButtonBridge isInitialized] == NO )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool opButtonAddButton( NSString * _tab, NSString * _identifier, NSString * _title, const pybind::callable & _cb, const pybind::args & _args )
        {
            pybind::callable callback = _cb;
            pybind::args args = _args;
            void (^handler)(void) = ^{
                callback.call_args( args );
            };

            if( [[iOSOpButtonPlugin sharedInstance] addCommandButton:_tab identifier:_identifier title:_title handler:handler] == NO )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static void opButtonRemoveTab( NSString * _tab )
        {
            [[iOSOpButtonPlugin sharedInstance] removeCommandTab:_tab];
        }
        //////////////////////////////////////////////////////////////////////////
        static bool opButtonSetTab( NSString * _tab, NSString * _layout, const pybind::callable & _cb, const pybind::args & _args )
        {
            pybind::callable callback = _cb;
            pybind::args args = _args;

            if( [iOSOpButtonPlugin.sharedInstance setCommandTab:_tab layout:_layout handler:^(NSString * _identifier, id _value) {
                callback.call_args( _identifier, _value, args );
            }] == NO )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
    }
    //////////////////////////////////////////////////////////////////////////
    iOSOpButtonScriptEmbedding::iOSOpButtonScriptEmbedding()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    iOSOpButtonScriptEmbedding::~iOSOpButtonScriptEmbedding()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    bool iOSOpButtonScriptEmbedding::embed( pybind::kernel_interface * _kernel )
    {
        pybind::def_function( _kernel, "opButtonIsInitialized", &Detail::opButtonIsInitialized );
        pybind::def_function_args( _kernel, "opButtonAddButton", &Detail::opButtonAddButton );
        pybind::def_function_args( _kernel, "opButtonSetTab", &Detail::opButtonSetTab );
        pybind::def_function( _kernel, "opButtonRemoveTab", &Detail::opButtonRemoveTab );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void iOSOpButtonScriptEmbedding::eject( pybind::kernel_interface * _kernel )
    {
        _kernel->remove_from_module( "opButtonIsInitialized", nullptr );
        _kernel->remove_from_module( "opButtonAddButton", nullptr );
        _kernel->remove_from_module( "opButtonSetTab", nullptr );
        _kernel->remove_from_module( "opButtonRemoveTab", nullptr );
    }
    //////////////////////////////////////////////////////////////////////////
}
