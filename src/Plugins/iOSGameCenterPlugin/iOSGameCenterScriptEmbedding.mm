#include "iOSGameCenterScriptEmbedding.h"

#include "Interface/ScriptServiceInterface.h"


#include "Environment/Python/PythonIncluder.h"
#include "Environment/Python/PythonTraceback.h"
#import "Environment/Python/ApplePythonProvider.h"

#import "iOSGameCenterPlugin.h"
#import "iOSGameCenterSavedGameOperation.h"

#include "Kernel/FactorableUnique.h"
#include "Kernel/ConstStringHelper.h"
#include "Kernel/DocumentHelper.h"
#include "Kernel/Logger.h"

@interface PythoniOSGameCenterConnectCallback : ApplePythonProvider<iOSGameCenterConnectCallbackInterface>
@end

@implementation PythoniOSGameCenterConnectCallback

- (void)oniOSGameCenterAuthenticate:(BOOL)_successful {
    pybind::object py_cb = [self getMethod:@"oniOSGameCenterAuthenticate"];

    if (py_cb.is_callable() == false) {
        return;
    }

    py_cb.call_args( _successful, self.m_args );
}

- (void)oniOSGameCenterSynchronize:(BOOL)_successful {
    pybind::object py_cb = [self getMethod:@"oniOSGameCenterSynchronize"];

    if (py_cb.is_callable() == false) {
        return;
    }

    py_cb.call_args( _successful, self.m_args );
}

@end

namespace Mengine
{
    namespace Detail
    {
        //////////////////////////////////////////////////////////////////////////
        static void iOSGameCenter_connect( const pybind::dict & _cbs, const pybind::args & _args )
        {
            id<iOSGameCenterConnectCallbackInterface> callback
                = [[PythoniOSGameCenterConnectCallback alloc] initWithCbs:_cbs args:_args];

            [[iOSGameCenterPlugin sharedInstance] connect:callback];
        }
        //////////////////////////////////////////////////////////////////////////
        static bool iOSGameCenter_isConnect()
        {
            bool successful = [[iOSGameCenterPlugin sharedInstance] isConnect];

            return successful;
        }
        //////////////////////////////////////////////////////////////////////////
        static NSString * iOSGameCenter_getPlayerId()
        {
            GKLocalPlayer * player = [GKLocalPlayer localPlayer];

            if( player.isAuthenticated == NO )
            {
                return @"";
            }

            if( [player scopedIDsArePersistent] == NO )
            {
                return @"";
            }

            NSString * playerId = player.gamePlayerID;

            return playerId;
        }
        //////////////////////////////////////////////////////////////////////////
        static iOSGameCenterSavedGameResult iOSGameCenter_savedGameResult( uint32_t _requestId, const pybind::callable & _cb )
        {
            pybind::callable callback = _cb;

            iOSGameCenterSavedGameResult result = ^(NSString * _status, NSString * _player, NSString * _fingerprint, NSArray<NSString *> * _saves) {
                NSArray * saves = _saves;

                callback.call( _requestId, _status, _player, _fingerprint, saves );
            };

            return result;
        }
        //////////////////////////////////////////////////////////////////////////
        static void iOSGameCenter_readSavedGame( NSString * _slot, uint32_t _requestId, NSString * _owner, bool _interactive, const pybind::callable & _cb )
        {
            iOSGameCenterSavedGameResult result = iOSGameCenter_savedGameResult( _requestId, _cb );
            iOSGameCenterSavedGameOperation * request = [[iOSGameCenterSavedGameOperation alloc] initWithSlot:_slot owner:_owner action:EGCSGA_READ result:result];

            [[iOSGameCenterPlugin sharedInstance] requestSavedGame:request interactive:_interactive];
        }
        //////////////////////////////////////////////////////////////////////////
        static void iOSGameCenter_writeSavedGame( NSString * _slot, uint32_t _requestId, NSString * _owner, NSString * _expectedFingerprint, NSString * _payload, const pybind::callable & _cb )
        {
            iOSGameCenterSavedGameResult result = iOSGameCenter_savedGameResult( _requestId, _cb );
            iOSGameCenterSavedGameOperation * request = [[iOSGameCenterSavedGameOperation alloc] initWithSlot:_slot owner:_owner payload:_payload expectedFingerprint:_expectedFingerprint result:result];

            [[iOSGameCenterPlugin sharedInstance] requestSavedGame:request interactive:NO];
        }
        //////////////////////////////////////////////////////////////////////////
        static void iOSGameCenter_deleteSavedGame( NSString * _slot, uint32_t _requestId, NSString * _owner, const pybind::callable & _cb )
        {
            iOSGameCenterSavedGameResult result = iOSGameCenter_savedGameResult( _requestId, _cb );
            iOSGameCenterSavedGameOperation * request = [[iOSGameCenterSavedGameOperation alloc] initWithSlot:_slot owner:_owner action:EGCSGA_DELETE result:result];

            [[iOSGameCenterPlugin sharedInstance] requestSavedGame:request interactive:YES];
        }
        //////////////////////////////////////////////////////////////////////////
        static bool iOSGameCenter_requestIdentityVerificationSignature( const pybind::callable & _cb, const pybind::args & _args )
        {
            pybind::callable copy_cb = _cb;
            pybind::args copy_args = _args;

            bool result = [[iOSGameCenterPlugin sharedInstance] requestIdentityVerificationSignature:^(NSError * _error, NSString * _playerId, NSURL * _publicKeyURL, NSData * _signature, NSData * _salt, uint64_t _timestamp) {
                if (_error != nil || _playerId == nil || _publicKeyURL == nil || _signature == nil || _salt == nil) {
                    copy_cb.call_args( false, @"", @"", @"", @"", @"", copy_args );

                    return;
                }

                NSString * signatureBase64 = [_signature base64EncodedStringWithOptions:0];
                NSString * saltBase64 = [_salt base64EncodedStringWithOptions:0];
                NSString * timestampString = [NSString stringWithFormat:@"%llu", (unsigned long long)_timestamp];

                copy_cb.call_args( true, _playerId, _publicKeyURL.absoluteString, signatureBase64, saltBase64, timestampString, copy_args );
            }];

            return result;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool iOSGameCenter_reportAchievement( NSString * _identifier, double _percent, const pybind::callable & _cb, const pybind::args & _args )
        {
            pybind::callable copy_cb = _cb;
            pybind::args copy_args = _args;

            bool result = [[iOSGameCenterPlugin sharedInstance] reportAchievement:_identifier
                                                                                         percent:_percent
                                                                                        response:^(BOOL _successful) {
                copy_cb.call_args( _successful, copy_args );
            }];

            return result;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool iOSGameCenter_checkAchievement( NSString * _identifier )
        {
            bool successful = [[iOSGameCenterPlugin sharedInstance] checkAchievement:_identifier];

            return successful;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool iOSGameCenter_resetAchievements( const pybind::callable & _cb, const pybind::args & _args )
        {
            pybind::callable copy_cb = _cb;
            pybind::args copy_args = _args;

            bool result = [[iOSGameCenterPlugin sharedInstance] resetAchievements:^(NSError * _error) {
                if (_error != nil) {
                    copy_cb.call_args( false, copy_args );
                } else {
                    copy_cb.call_args( true, copy_args );
                }
            }];

            return result;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool iOSGameCenter_reportScore( NSString * _identifier, int64_t _score, const pybind::callable & _cb, const pybind::args & _args )
        {
            pybind::callable copy_cb = _cb;
            pybind::args copy_args = _args;

            bool result = [[iOSGameCenterPlugin sharedInstance] reportScore:_identifier score:_score response:^(NSError * _error) {
                if (_error != nil) {
                    copy_cb.call_args( false, copy_args );
                } else {
                    copy_cb.call_args( true, copy_args );
                }
            }];

            return result;
        }
        //////////////////////////////////////////////////////////////////////////
    }
    //////////////////////////////////////////////////////////////////////////
    iOSGameCenterScriptEmbedding::iOSGameCenterScriptEmbedding()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    iOSGameCenterScriptEmbedding::~iOSGameCenterScriptEmbedding()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    bool iOSGameCenterScriptEmbedding::embed( pybind::kernel_interface * _kernel )
    {
        pybind::def_function_args( _kernel, "iOSGameCenterConnect", &Detail::iOSGameCenter_connect );
        pybind::def_function( _kernel, "iOSGameCenterIsConnect", &Detail::iOSGameCenter_isConnect );
        pybind::def_function( _kernel, "iOSGameCenterGetPlayerId", &Detail::iOSGameCenter_getPlayerId );
        pybind::def_function( _kernel, "iOSGameCenterReadSavedGame", &Detail::iOSGameCenter_readSavedGame );
        pybind::def_function( _kernel, "iOSGameCenterWriteSavedGame", &Detail::iOSGameCenter_writeSavedGame );
        pybind::def_function( _kernel, "iOSGameCenterDeleteSavedGame", &Detail::iOSGameCenter_deleteSavedGame );
        pybind::def_function_args( _kernel, "iOSGameCenterRequestIdentityVerificationSignature", &Detail::iOSGameCenter_requestIdentityVerificationSignature );
        pybind::def_function_args( _kernel, "iOSGameCenterReportAchievement", &Detail::iOSGameCenter_reportAchievement );
        pybind::def_function( _kernel, "iOSGameCenterCheckAchievement", &Detail::iOSGameCenter_checkAchievement );
        pybind::def_function_args( _kernel, "iOSGameCenterResetAchievements", &Detail::iOSGameCenter_resetAchievements );
        pybind::def_function_args( _kernel, "iOSGameCenterReportScore", &Detail::iOSGameCenter_reportScore );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void iOSGameCenterScriptEmbedding::eject( pybind::kernel_interface * _kernel )
    {
        _kernel->remove_from_module( "iOSGameCenterConnect", nullptr );
        _kernel->remove_from_module( "iOSGameCenterIsConnect", nullptr );
        _kernel->remove_from_module( "iOSGameCenterGetPlayerId", nullptr );
        _kernel->remove_from_module( "iOSGameCenterReadSavedGame", nullptr );
        _kernel->remove_from_module( "iOSGameCenterWriteSavedGame", nullptr );
        _kernel->remove_from_module( "iOSGameCenterDeleteSavedGame", nullptr );
        _kernel->remove_from_module( "iOSGameCenterRequestIdentityVerificationSignature", nullptr );
        _kernel->remove_from_module( "iOSGameCenterReportAchievement", nullptr );
        _kernel->remove_from_module( "iOSGameCenterCheckAchievement", nullptr );
        _kernel->remove_from_module( "iOSGameCenterResetAchievements", nullptr );
        _kernel->remove_from_module( "iOSGameCenterReportScore", nullptr );
    }
    //////////////////////////////////////////////////////////////////////////
}
