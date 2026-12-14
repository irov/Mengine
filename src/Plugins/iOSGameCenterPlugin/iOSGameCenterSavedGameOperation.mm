#import "iOSGameCenterSavedGameOperation.h"
#import "iOSGameCenterSavedGameVersions.h"

#import "Environment/Apple/AppleDetail.h"

#import "Environment/iOS/iOSLog.h"
#import "Environment/iOS/iOSNetwork.h"

#import <GameKit/GameKit.h>

@implementation iOSGameCenterSavedGameOperation {
    NSString * m_slot;
    NSString * m_owner;
    iOSGameCenterSavedGameResult m_result;

    EiOSGameCenterSavedGameAction m_action;
    NSString * m_expectedFingerprint;
    NSString * m_payload;

    NSString * m_playerId;
    NSString * m_name;
    id<NSObject, NSCoding> m_identity;
    BOOL m_verifying;
}

- (instancetype)initWithSlot:(NSString *)_slot owner:(NSString *)_owner action:(EiOSGameCenterSavedGameAction)_action result:(iOSGameCenterSavedGameResult)_result {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    m_slot = _slot;
    m_owner = _owner;
    m_action = _action;
    m_result = [_result copy];

    return self;
}

- (instancetype)initWithSlot:(NSString *)_slot owner:(NSString *)_owner payload:(NSString *)_payload expectedFingerprint:(NSString *)_expectedFingerprint result:(iOSGameCenterSavedGameResult)_result {
    self = [self initWithSlot:_slot owner:_owner action:EGCSGA_WRITE result:_result];

    if (self == nil) {
        return nil;
    }

    m_payload = _payload;
    m_expectedFingerprint = _expectedFingerprint;

    return self;
}

- (void)finish:(NSString *)_status player:(NSString *)_player fingerprint:(NSString *)_fingerprint saves:(NSArray<NSString *> *)_saves {
    if (m_result == nil) {
        return;
    }

    iOSGameCenterSavedGameResult result = m_result;
    m_result = nil;

    result( _status, _player, _fingerprint, _saves );
}

- (void)fail:(NSString *)_status {
    [self finish:_status player:@"" fingerprint:@"" saves:@[]];
}

- (void)complete:(NSString *)_status {
    [self finish:_status player:m_playerId fingerprint:@"" saves:@[]];
}

- (BOOL)checkResult:(NSError *)_error {
    if (m_result == nil) {
        return NO;
    }

    BOOL online = [[iOSNetwork sharedInstance] isNetworkAvailable];

    if (_error != nil) {
        IOS_LOGGER_ERROR( @"Game Center saved game '%@' failed: %@", m_slot, _error );

        NSString * status = online == YES ? @"error" : @"offline";

        [self fail:status];

        return NO;
    }

    if (online == NO) {
        [self fail:@"offline"];

        return NO;
    }

    GKLocalPlayer * player = [GKLocalPlayer localPlayer];

    if (player.isAuthenticated == NO) {
        [self fail:@"account_changed"];

        return NO;
    }

    NSString * playerId = player.gamePlayerID;

    if ([m_playerId isEqualToString:playerId] == NO) {
        [self fail:@"account_changed"];

        return NO;
    }

    id identity = [NSFileManager defaultManager].ubiquityIdentityToken;

    if ([m_identity isEqual:identity] == NO) {
        [self fail:@"account_changed"];

        return NO;
    }

    return YES;
}

- (void)onResult:(NSError *)_error success:(dispatch_block_t)_success {
    [AppleDetail addMainQueueOperation:^{
        if ([self checkResult:_error] == NO) {
            return;
        }

        _success();
    }];
}

// A Game Center player can switch iCloud accounts between requests, even across launches.
- (BOOL)checkBinding:(BOOL)_hasSave {
    NSUserDefaults * defaults = [NSUserDefaults standardUserDefaults];
    NSString * key = [@"Mengine.GameCenter.iCloud." stringByAppendingString:m_name];
    NSData * stored = m_owner.length == 0 ? nil : [defaults dataForKey:key];

    if (stored != nil) {
        NSError * error = nil;
        NSKeyedUnarchiver * decoder = [[NSKeyedUnarchiver alloc] initForReadingFromData:stored error:&error];

        if (decoder == nil) {
            IOS_LOGGER_ERROR( @"Unable to read saved game account: %@", error );

            [self fail:@"error"];

            return NO;
        }

        // FileManager guarantees NSCoding for the opaque identity token.
        decoder.requiresSecureCoding = NO;
        id bound = [decoder decodeObjectForKey:NSKeyedArchiveRootObjectKey];

        [decoder finishDecoding];

        if ([m_identity isEqual:bound] == NO) {
            [self fail:@"account_changed"];

            return NO;
        }

        return YES;
    }

    // A pre-existing link needs its original slot before we can bind it to iCloud.
    if (m_owner.length != 0) {
        if (_hasSave == NO) {
            [self fail:@"account_changed"];

            return NO;
        }
    }

    NSError * error = nil;
    NSData * data = [NSKeyedArchiver archivedDataWithRootObject:m_identity requiringSecureCoding:NO error:&error];

    if (data == nil) {
        IOS_LOGGER_ERROR( @"Unable to store saved game account: %@", error );

        [self fail:@"error"];

        return NO;
    }

    [defaults setObject:data forKey:key];

    return YES;
}

- (void)start {
    GKLocalPlayer * player = [GKLocalPlayer localPlayer];
    NSString * playerId = player.gamePlayerID;

    if (playerId.length == 0) {
        [self fail:@"account_changed"];

        return;
    }

    if (m_owner.length == 0) {
        if (m_action != EGCSGA_READ) {
            [self fail:@"account_changed"];

            return;
        }
    } else if ([m_owner isEqualToString:playerId] == NO) {
        [self fail:@"account_changed"];

        return;
    }

    m_playerId = playerId;
    m_identity = [NSFileManager defaultManager].ubiquityIdentityToken;

    if (m_identity == nil) {
        [self fail:@"icloud_off"];

        return;
    }

    NSData * identity = [m_playerId dataUsingEncoding:NSUTF8StringEncoding];
    NSString * encoded = [identity base64EncodedStringWithOptions:0];
    NSString * suffix = [encoded stringByReplacingOccurrencesOfString:@"/" withString:@"_"];
    m_name = [NSString stringWithFormat:@"%@-%@", m_slot, suffix];

    [self fetchGamesWithRetry:YES];
}

- (void)fetchGamesWithRetry:(BOOL)_retry {
    [[GKLocalPlayer localPlayer] fetchSavedGamesWithCompletionHandler:^(NSArray<GKSavedGame *> * _games, NSError * _error) {
        [self onResult:_error success:^{
            [self onFetch:_games retryIfEmpty:_retry];
        }];
    }];
}

- (void)onFetch:(NSArray<GKSavedGame *> *)_games retryIfEmpty:(BOOL)_retry {
    if (_games == nil) {
        IOS_LOGGER_ERROR( @"Game Center returned no saved game list" );

        [self fail:@"error"];

        return;
    }

    NSArray<GKSavedGame *> * matches = [iOSGameCenterSavedGameVersions gamesForSlot:m_name games:_games];
    BOOL hasSave = matches.count != 0;

    if (hasSave == NO) {
        if (_retry == YES) {
            [self fetchGamesWithRetry:NO];

            return;
        }
    }

    if (m_verifying == NO) {
        if ([self checkBinding:hasSave] == NO) {
            return;
        }
    }

    if (m_action == EGCSGA_DELETE) {
        [self deleteGames:matches];

        return;
    }

    NSMutableArray<NSData *> * contents = [NSMutableArray array];

    [self loadGames:matches contents:contents];
}

- (void)loadGames:(NSArray<GKSavedGame *> *)_games contents:(NSMutableArray<NSData *> *)_contents {
    NSUInteger index = _contents.count;

    if (index == _games.count) {
        [self onLoad:_games contents:_contents];

        return;
    }

    GKSavedGame * game = _games[index];

    [game loadDataWithCompletionHandler:^(NSData * _data, NSError * _error) {
        [self onResult:_error success:^{
            if (_data == nil) {
                IOS_LOGGER_ERROR( @"Game Center returned no saved game data" );

                [self fail:@"error"];

                return;
            }

            [_contents addObject:_data];

            [self loadGames:_games contents:_contents];
        }];
    }];
}

- (void)onLoad:(NSArray<GKSavedGame *> *)_games contents:(NSArray<NSData *> *)_contents {
    [AppleDetail addUtilityQueueOperation:^{
        iOSGameCenterSavedGameVersions * versions = [[iOSGameCenterSavedGameVersions alloc] initWithSlot:m_name games:_games contents:_contents];
        NSString * fingerprint = [versions getFingerprint];
        NSArray<NSString *> * saves = m_action == EGCSGA_READ ? [versions getSaves] : nil;

        [self onResult:nil success:^{
            [self onVersions:versions fingerprint:fingerprint saves:saves];
        }];
    }];
}

- (void)onVersions:(iOSGameCenterSavedGameVersions *)_versions fingerprint:(NSString *)_fingerprint saves:(NSArray<NSString *> *)_saves {
    if (m_action == EGCSGA_READ) {
        if (_saves == nil) {
            IOS_LOGGER_ERROR( @"Saved game data is not valid UTF-8" );

            [self fail:@"error"];

            return;
        }

        [self finish:@"ok" player:m_playerId fingerprint:_fingerprint saves:_saves];

        return;
    }

    if ([m_expectedFingerprint isEqualToString:_fingerprint] == NO) {
        [self complete:@"changed"];

        return;
    }

    if (m_verifying == YES) {
        [self complete:@"ok"];

        return;
    }

    [self writeVersion:_versions];
}

- (void)writeVersion:(iOSGameCenterSavedGameVersions *)_versions {
    // GameKit overwrites by name. Retire only the immutable versions included in the comparison.
    NSString * name = [_versions makeVersionName];
    NSArray<NSString *> * previous = [_versions getVersionNames];
    NSData * data = [m_payload dataUsingEncoding:NSUTF8StringEncoding];

    [[GKLocalPlayer localPlayer] saveGameData:data withName:name completionHandler:^(GKSavedGame * _game, NSError * _error) {
        [self onResult:_error success:^{
            if ([_game.name isEqualToString:name] == NO) {
                IOS_LOGGER_ERROR( @"Game Center did not confirm the new saved game" );

                [self fail:@"error"];

                return;
            }

            m_expectedFingerprint = [iOSGameCenterSavedGameVersions hashData:data];

            [self deleteFiles:previous index:0];
        }];
    }];
}

- (void)deleteGames:(NSArray<GKSavedGame *> *)_games {
    if (_games.count == 0) {
        [self complete:@"ok"];

        return;
    }

    if (m_verifying == YES) {
        // A concurrent save must survive, and the caller must keep its local data for a retry.
        [self fail:@"error"];

        return;
    }

    NSMutableOrderedSet<NSString *> * names = [NSMutableOrderedSet orderedSet];

    for (GKSavedGame * game in _games) {
        NSString * name = game.name;

        [names addObject:name];
    }

    NSArray<NSString *> * files = names.array;

    [self deleteFiles:files index:0];
}

- (void)deleteFiles:(NSArray<NSString *> *)_names index:(NSUInteger)_index {
    if (_index == _names.count) {
        m_verifying = YES;

        [self fetchGamesWithRetry:YES];

        return;
    }

    NSString * name = _names[_index];

    [[GKLocalPlayer localPlayer] deleteSavedGamesWithName:name completionHandler:^(NSError * _error) {
        [self onResult:_error success:^{
            [self deleteFiles:_names index:_index + 1];
        }];
    }];
}

@end
