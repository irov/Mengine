#import "iOSGameCenterPlugin.h"
#import "iOSGameCenterSavedGameOperation.h"

#import "Environment/Apple/AppleDetail.h"

#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSLog.h"
#import "Environment/iOS/iOSNetwork.h"

#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
#   include "iOSGameCenterScriptEmbedding.h"
#endif

#include "Kernel/ScriptEmbeddingHelper.h"

@implementation iOSGameCenterPlugin {
    NSHashTable<iOSGameCenterSavedGameOperation *> * m_savedGames;
    iOSGameCenterSavedGameOperation * m_savedGameSignIn;
    UIViewController * m_signInController;
    id<iOSGameCenterConnectCallbackInterface> m_connectCallback;
    BOOL m_authenticationPending;
}

- (instancetype)init {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_gameCenterAuthenticate = NO;
    self.m_authenticateSuccess = NO;

    self.m_achievementsSynchronization = NO;
    self.m_achievementsComplete = [[NSMutableArray alloc] init];

    return self;
}

#pragma mark - iOSGameCenterInterface

+ (instancetype)sharedInstance {
    static iOSGameCenterPlugin * sharedInstance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        sharedInstance = [iOSDetail getPluginDelegateOfClass:[iOSGameCenterPlugin class]];
    });
    return sharedInstance;
}

- (void)connect:(id<iOSGameCenterConnectCallbackInterface>)_callback {
    m_connectCallback = _callback;

    __block BOOL authenticationCompleted = NO;

    [self login:^(NSError * _error) {
        if (authenticationCompleted == YES) {
            return;
        }

        authenticationCompleted = YES;

        if (_error != nil) {
            self.m_gameCenterAuthenticate = false;

            [self.m_achievementsComplete removeAllObjects];

            IOS_LOGGER_ERROR( @"login error: '%@'"
                , [AppleDetail getMessageFromNSError:_error]
            );

            [AppleDetail addMainQueueOperation:^{
                [_callback oniOSGameCenterAuthenticate:NO];
            }];

            return;
        }

        IOS_LOGGER_MESSAGE( @"connect success" );

        if (self.m_gameCenterAuthenticate == false) {
            self.m_gameCenterAuthenticate = true;

            [AppleDetail addMainQueueOperation:^{
                [_callback oniOSGameCenterAuthenticate:YES];
            }];
        }

        self.m_achievementsSynchronization = false;

        [self.m_achievementsComplete removeAllObjects];

        [AppleDetail addMainQueueOperation:^{
            [_callback oniOSGameCenterSynchronize:NO];
        }];

        [self loadCompletedAchievements:^(NSError * _error, NSArray * _completedAchievements) {
            if (_error != nil) {
                self.m_achievementsSynchronization = false;

                IOS_LOGGER_ERROR( @"load completed achievements error: '%@'"
                    , [AppleDetail getMessageFromNSError:_error]
                );

                [AppleDetail addMainQueueOperation:^{
                    [_callback oniOSGameCenterSynchronize:NO];
                }];

                return;
            }

            if (_completedAchievements != nil) {
                for (NSString * ach in _completedAchievements) {
                    IOS_LOGGER_MESSAGE( @"completed achievement: '%@'"
                        , ach
                    );

                    [self.m_achievementsComplete addObject:ach];
                }
            }

            self.m_achievementsSynchronization = true;

            if (_callback != nil) {
                [AppleDetail addMainQueueOperation:^{
                    [_callback oniOSGameCenterSynchronize:YES];
                }];
            }
        }] ;
    }];
}

- (BOOL)isConnect {
    return self.m_gameCenterAuthenticate;
}

- (BOOL)isSynchronized {
    return self.m_achievementsSynchronization;
}

- (BOOL)requestIdentityVerificationSignature:(void(^)(NSError *, NSString *, NSURL *, NSData *, NSData *, uint64_t))_handler {
    GKLocalPlayer * localPlayer = [GKLocalPlayer localPlayer];

    if (localPlayer.isAuthenticated == NO) {
        IOS_LOGGER_ERROR( @"request identity verification signature failed: player is not authenticated" );

        return NO;
    }

    [localPlayer fetchItemsForIdentityVerificationSignature:^(NSURL * _publicKeyURL, NSData * _signature, NSData * _salt, uint64_t _timestamp, NSError * _error) {
        NSString * playerId = localPlayer.teamPlayerID;

        [AppleDetail addMainQueueOperation:^{
            _handler( _error, playerId, _publicKeyURL, _signature, _salt, _timestamp );
        }];
    }];

    return YES;
}

- (BOOL)reportAchievement:(NSString *)_identifier percent:(double)_percent response:(void(^)(BOOL))_handler {
    IOS_LOGGER_MESSAGE( @"report achievement: '%@' [%lf]"
        , _identifier
        , _percent
    );

    BOOL result = [self reportAchievementIdentifier:_identifier percentComplete:_percent withBanner:YES response:^(NSError * _error) {
        if (_error != nil) {
            IOS_LOGGER_ERROR( @"response achievement '%@' percent: %lf error: %@"
               , _identifier
               , _percent
               , [AppleDetail getMessageFromNSError:_error]
            );

            [AppleDetail addMainQueueOperation:^{
                _handler( NO );
            }];

            return;
        }

        IOS_LOGGER_MESSAGE( @"response achievement '%@' percent: %lf success"
            , _identifier
            , _percent
        );

        if (_percent >= 100.0) {
            [self.m_achievementsComplete addObject:_identifier];
        }

        [AppleDetail addMainQueueOperation:^{
            _handler( YES );
        }];
    }];

    if (result == NO) {
        IOS_LOGGER_ERROR( @"invalid report achievement '%@' percent: %lf"
           , _identifier
           , _percent
        );

        return NO;
    }

    return YES;
}

- (BOOL)checkAchievement:(NSString *)_identifier {
    if ([self.m_achievementsComplete containsObject:_identifier] == NO) {
        return NO;
    }

    return YES;
}

- (BOOL)resetAchievements {
    BOOL result = [self resetAchievements:^(NSError * _error) {
        if (_error != nil) {
            IOS_LOGGER_ERROR( @"reset achievemnts error: %@"
                , [AppleDetail getMessageFromNSError:_error]
            );

            return;
        }

        IOS_LOGGER_MESSAGE( @"reset achievement success" );
    }] ;

    return result;
}

- (BOOL)login:(void(^)(NSError *))_handler {
    m_authenticationPending = YES;

    [[GKLocalPlayer localPlayer] setAuthenticateHandler:^(UIViewController * _controller, NSError * _error) {
        if (_error != nil) {
            self.m_authenticateSuccess = NO;

            [AppleDetail addMainQueueOperation:^{
                [self onSavedGameAuthentication:nil authenticated:NO];

                _handler( _error );
            }];

            return;
        }

        BOOL authenticated = [GKLocalPlayer localPlayer].isAuthenticated;

        self.m_authenticateSuccess = authenticated;

        [AppleDetail addMainQueueOperation:^{
            [self onSavedGameAuthentication:_controller authenticated:authenticated];

            if (authenticated == NO) {
                return;
            }

            _handler( nil );
        }];
    }];

    return YES;
}

- (void)onSavedGameAuthentication:(UIViewController *)_controller authenticated:(BOOL)_authenticated {
    if (m_savedGames == nil) {
        return;
    }

    m_signInController = _controller;

    if (_controller != nil) {
        [self presentSavedGameSignIn];

        return;
    }

    m_authenticationPending = NO;

    iOSGameCenterSavedGameOperation * request = m_savedGameSignIn;
    m_savedGameSignIn = nil;

    if (_authenticated == NO) {
        [request fail:@"signed_out"];

        return;
    }

    [request start];
}

- (void)presentSavedGameSignIn {
    iOSGameCenterSavedGameOperation * request = m_savedGameSignIn;

    if (request == nil) {
        return;
    }

    UIViewController * presenter = [iOSDetail getRootViewController];

    if (presenter == nil) {
        IOS_LOGGER_ERROR( @"Game Center sign-in requires a root view controller" );

        m_savedGameSignIn = nil;

        [request fail:@"signed_out"];

        return;
    }

    if (presenter.presentedViewController != nil) {
        IOS_LOGGER_WARNING( @"Another view controller is already presented during Game Center sign-in" );

        m_savedGameSignIn = nil;

        [request fail:@"signed_out"];

        return;
    }

    [presenter presentViewController:m_signInController animated:YES completion:nil];

    m_signInController = nil;
}

- (void)requestSavedGame:(iOSGameCenterSavedGameOperation *)_request interactive:(BOOL)_interactive {
    if (m_savedGames == nil) {
        [_request fail:@"error"];

        return;
    }

    [m_savedGames addObject:_request];

    if ([[iOSNetwork sharedInstance] isNetworkAvailable] == NO) {
        [_request fail:@"offline"];

        return;
    }

    GKLocalPlayer * player = [GKLocalPlayer localPlayer];

    if (player.isAuthenticated == YES) {
        [_request start];

        return;
    }

    if (_interactive == NO) {
        [_request fail:@"signed_out"];

        return;
    }

    if (m_savedGameSignIn != nil) {
        IOS_LOGGER_WARNING( @"Game Center sign-in is already in progress for a saved game" );

        [_request fail:@"signed_out"];

        return;
    }

    m_savedGameSignIn = _request;

    if (m_signInController != nil) {
        [self presentSavedGameSignIn];

        return;
    }

    if (m_authenticationPending == NO) {
        [self connect:m_connectCallback];
    }
}

- (BOOL)loadCompletedAchievements:(void(^)(NSError *, NSArray *))_handler {
    if (self.m_authenticateSuccess == NO) {
        return NO;
    }

    [GKAchievement loadAchievementsWithCompletionHandler:^(NSArray<GKAchievement *> * _achievements, NSError * _error) {
        if (_error != nil) {
            [AppleDetail addMainQueueOperation:^{
                _handler( _error, nil );
            }];

            return;
        }

        if (_achievements != nil) {
            [AppleDetail addMainQueueOperation:^{
                _handler( nil, nil );
            }];

            return;
        }

        NSMutableArray * cmpAch = [[NSMutableArray alloc] init];

        for (GKAchievement * ach in _achievements) {
            if ([ach isCompleted] == YES) {
                [cmpAch addObject:[ach identifier]];
            }
        }

        [AppleDetail addMainQueueOperation:^{
            _handler( nil, cmpAch );
        }];
    }];

    return YES;
}

- (BOOL)resetAchievements:(void(^)(NSError * _error))_handler {
    IOS_LOGGER_MESSAGE( @"try reset achievemnts" );

    if (self.m_authenticateSuccess == NO) {
        IOS_LOGGER_ERROR( @"invalid reset achievements" );

        return NO;
    }

    [GKAchievement resetAchievementsWithCompletionHandler:^(NSError * _error) {
        if (_error != nil) {
            IOS_LOGGER_ERROR( @"reset achievemnts error: '%@'"
                , [AppleDetail getMessageFromNSError:_error]
            );

            [AppleDetail addMainQueueOperation:^{
                _handler( _error );
            }];

            return;
        }

        IOS_LOGGER_MESSAGE( @"reset achievement success" );

        [AppleDetail addMainQueueOperation:^{
            _handler( nil );
        }];
    }];

    return YES;
}

- (BOOL)reportScore:(NSString *)_identifier score:(int64_t)_score response:(void(^)(NSError *))_handler {
    IOS_LOGGER_MESSAGE( @"report score: '%@' value: %lld"
        , _identifier
        , _score
    );

	if (self.m_authenticateSuccess == NO) {
        IOS_LOGGER_ERROR( @"invalid report score '%@' value: %lld [not authenticated]"
           , _identifier
           , _score
        );

        return NO;
    }

    if ([GKLocalPlayer localPlayer].isAuthenticated == NO) {
        IOS_LOGGER_ERROR( @"invalid report score '%@' value: %lld [local player not authenticated]"
            , _identifier
            , _score
        );

        return NO;
    }

    GKPlayer * player = [GKLocalPlayer localPlayer];

    [GKLeaderboard submitScore:_score
                       context:0
                        player:player
                leaderboardIDs:@[_identifier]
             completionHandler:^(NSError * _Nullable _error) {
        if (_error != nil) {
            IOS_LOGGER_ERROR(@"response score '%@' value: %lld error: %@"
                , _identifier
                , _score
                , [AppleDetail getMessageFromNSError:_error]);

            [AppleDetail addMainQueueOperation:^{
                _handler(_error);
            }];

            return;
        }

        IOS_LOGGER_MESSAGE( @"response score '%@' value: %lld successful"
            , _identifier
            , _score
        );

        [AppleDetail addMainQueueOperation:^{
            _handler(nil);
        }];
	}];

    return YES;
}

- (BOOL)reportAchievementIdentifier:(NSString *)_identifier percentComplete:(double)_percent withBanner:(BOOL)_banner response:(void(^)(NSError *))_handler {
    if (self.m_authenticateSuccess == NO) {
        return NO;
    }

    GKAchievement * achievement = [[GKAchievement alloc] initWithIdentifier:_identifier];
    [achievement setShowsCompletionBanner:_banner];
    [achievement setPercentComplete: _percent];

    [GKAchievement reportAchievements:@[achievement] withCompletionHandler:^(NSError * _error) {
        [AppleDetail addMainQueueOperation:^{
            _handler(_error);
        }];
    }];

    return YES;
}

#pragma mark - iOSPluginInterface

- (void)onRunBegin {
    m_savedGames = [NSHashTable weakObjectsHashTable];

#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    Mengine::Helper::addScriptEmbedding<Mengine::iOSGameCenterScriptEmbedding>( MENGINE_DOCUMENT_FUNCTION );
#endif
}

- (void)onStopEnd {
    NSArray<iOSGameCenterSavedGameOperation *> * requests = m_savedGames.allObjects;
    m_savedGames = nil;
    m_savedGameSignIn = nil;
    m_signInController = nil;
    m_connectCallback = nil;
    m_authenticationPending = NO;

    for (iOSGameCenterSavedGameOperation * request in requests) {
        [request fail:@"error"];
    }

#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    Mengine::Helper::removeScriptEmbedding<Mengine::iOSGameCenterScriptEmbedding>();
#endif
}

- (void)onFinalize {
    [[GKLocalPlayer localPlayer] setAuthenticateHandler:nil];
}

- (BOOL)application:(UIApplication *)_application didFinishLaunchingWithOptions:(NSDictionary *)_launchOptions {
    //ToDo

    return YES;
}

#pragma mark GKGameCenterControllerDelegate

- (void)gameCenterViewControllerDidFinish:(GKGameCenterViewController *)_gameCenterViewController {
    [_gameCenterViewController dismissViewControllerAnimated:YES completion:^{
        IOS_LOGGER_MESSAGE( @"game center view controller dismissed" );

        //ToDo
    }];
}

@end
