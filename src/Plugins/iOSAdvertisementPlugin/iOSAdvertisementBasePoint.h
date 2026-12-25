#pragma once

#import "Environment/Apple/AppleIncluder.h"

#import "iOSAdvertisementAttempts.h"
#import "iOSAdvertisementCooldown.h"

@interface iOSAdvertisementBasePoint : NSObject

- (instancetype)initWithName:(NSString *)_name withJson:(NSDictionary *)_json;

- (NSString *)getName;
- (NSInteger)getId;
- (BOOL)isEnabled;

- (void)setAttempts:(iOSAdvertisementAttempts *)_attempts;
- (iOSAdvertisementAttempts *)getAttempts;

- (void)setCooldown:(iOSAdvertisementCooldown *)_cooldown;
- (iOSAdvertisementCooldown *)getCooldown;

- (NSString *)getCooldownGroupName;

- (BOOL)parseAdPointBoolean:(NSDictionary *)_json key:(NSString *)_key required:(BOOL)_required defaultValue:(BOOL)_defaultValue;
// Bounds are inclusive; nil disables the corresponding bound.
- (NSInteger)parseAdPointInteger:(NSDictionary *)_json key:(NSString *)_key required:(BOOL)_required defaultValue:(NSInteger)_defaultValue minValue:(NSNumber *)_minValue maxValue:(NSNumber *)_maxValue;
// JSON, default value and bounds are seconds; the result is milliseconds.
- (NSInteger)parseAdPointTimeInterval:(NSDictionary *)_json key:(NSString *)_key required:(BOOL)_required defaultValue:(NSInteger)_defaultValue minValue:(NSNumber *)_minValue maxValue:(NSNumber *)_maxValue;
- (NSString *)parseAdPointString:(NSDictionary *)_json key:(NSString *)_key required:(BOOL)_required defaultValue:(NSString *)_defaultValue;

- (void)showAd;

@property (nonatomic, strong) NSString * m_name;

@property (nonatomic) NSInteger m_id;
@property (nonatomic) BOOL m_enabled;

@property (nonatomic, strong) NSString * m_cooldownGroupName;

@property (nonatomic, strong) iOSAdvertisementAttempts * m_attempts;
@property (nonatomic, strong) iOSAdvertisementCooldown * m_cooldown;

@property (nonatomic) NSInteger m_lastShowTime;

@end
