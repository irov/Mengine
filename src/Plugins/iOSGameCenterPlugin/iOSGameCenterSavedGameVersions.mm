#import "iOSGameCenterSavedGameVersions.h"

#import <CommonCrypto/CommonDigest.h>
#import <GameKit/GameKit.h>

@implementation iOSGameCenterSavedGameVersions {
    NSString * m_prefix;
    NSArray<NSString *> * m_names;
    NSArray<NSString *> * m_keys;
    NSDictionary<NSString *, NSData *> * m_saves;
}

+ (NSArray<GKSavedGame *> *)gamesForSlot:(NSString *)_name games:(NSArray<GKSavedGame *> *)_games {
    NSString * prefix = [_name stringByAppendingString:@".version."];
    NSMutableArray<GKSavedGame *> * matches = [NSMutableArray array];

    for (GKSavedGame * game in _games) {
        NSString * name = game.name;

        if ([name isEqualToString:_name] == YES) {
            [matches addObject:game];

            continue;
        }

        if ([name hasPrefix:prefix] == NO) {
            continue;
        }

        NSString * suffix = name.pathExtension;
        NSUUID * revision = [[NSUUID alloc] initWithUUIDString:suffix];

        if (revision != nil) {
            [matches addObject:game];
        }
    }

    return matches;
}

+ (NSString *)hashData:(NSData *)_data {
    unsigned char digest[CC_SHA256_DIGEST_LENGTH];
    CC_SHA256( _data.bytes, (CC_LONG)_data.length, digest );

    NSData * hash = [NSData dataWithBytes:digest length:sizeof(digest)];
    NSString * key = [hash base64EncodedStringWithOptions:0];

    return key;
}

- (instancetype)initWithSlot:(NSString *)_name games:(NSArray<GKSavedGame *> *)_games contents:(NSArray<NSData *> *)_contents {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    NSMutableSet<NSString *> * names = [NSMutableSet set];
    NSMutableDictionary<NSString *, NSData *> * original = [NSMutableDictionary dictionary];
    NSMutableDictionary<NSString *, NSData *> * versions = [NSMutableDictionary dictionary];

    for (NSUInteger index = 0; index != _games.count; ++index) {
        NSString * name = _games[index].name;
        NSData * data = _contents[index];

        if (data.length == 0) {
            continue;
        }

        NSString * key = [iOSGameCenterSavedGameVersions hashData:data];

        if ([name isEqualToString:_name] == YES) {
            original[key] = data;

            continue;
        }

        [names addObject:name];

        versions[key] = data;
    }

    m_prefix = [_name stringByAppendingString:@".version."];
    m_names = names.allObjects;

    if (original.count != 0) {
        [self includeOriginal:original versions:versions];
    }

    NSArray<NSString *> * hashes = versions.allKeys;
    m_keys = [hashes sortedArrayUsingSelector:@selector(compare:)];
    m_saves = versions;

    return self;
}

// Older clients can still replace the original file. Ignore only the exact contents already superseded.
- (void)includeOriginal:(NSDictionary<NSString *, NSData *> *)_original versions:(NSMutableDictionary<NSString *, NSData *> *)_versions {
    NSArray<NSString *> * hashes = _original.allKeys;
    NSArray<NSString *> * keys = [hashes sortedArrayUsingSelector:@selector(compare:)];
    NSString * fingerprint = [keys componentsJoinedByString:@","];
    NSData * data = [fingerprint dataUsingEncoding:NSUTF8StringEncoding];
    NSString * hash = [iOSGameCenterSavedGameVersions hashData:data];
    NSString * marker = [hash stringByReplacingOccurrencesOfString:@"/" withString:@"_"];
    m_prefix = [NSString stringWithFormat:@"%@%@.", m_prefix, marker];

    for (NSString * name in m_names) {
        if ([name hasPrefix:m_prefix] == YES) {
            return;
        }
    }

    [_versions addEntriesFromDictionary:_original];
}

- (NSString *)getFingerprint {
    NSString * fingerprint = [m_keys componentsJoinedByString:@","];

    return fingerprint;
}

- (NSArray<NSString *> *)getSaves {
    NSUInteger count = m_keys.count;
    NSMutableArray<NSString *> * saves = [NSMutableArray arrayWithCapacity:count];

    for (NSString * key in m_keys) {
        NSData * data = m_saves[key];
        NSString * text = [[NSString alloc] initWithData:data encoding:NSUTF8StringEncoding];

        if (text == nil) {
            return nil;
        }

        [saves addObject:text];
    }

    return saves;
}

- (NSString *)makeVersionName {
    NSUUID * revision = [NSUUID UUID];
    NSString * identifier = revision.UUIDString;
    NSString * name = [m_prefix stringByAppendingString:identifier];

    return name;
}

- (NSArray<NSString *> *)getVersionNames {
    return m_names;
}

@end
