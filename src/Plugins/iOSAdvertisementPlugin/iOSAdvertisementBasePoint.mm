#import "iOSAdvertisementBasePoint.h"

#import "Environment/Apple/AppleDetail.h"

#import "Environment/iOS/iOSLog.h"

@implementation iOSAdvertisementBasePoint

- (instancetype)initWithName:(NSString *)_name withJson:(NSDictionary *)_json {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_name = _name;

    self.m_id = [self parseAdPointInteger:_json key:@"id" required:NO defaultValue:1 minValue:nil maxValue:nil];
    self.m_enabled = [self parseAdPointBoolean:_json key:@"enable" required:YES defaultValue:NO];

    self.m_cooldownGroupName = [self parseAdPointString:_json key:@"trigger_cooldown_group" required:NO defaultValue:nil];

    self.m_lastShowTime = 0;

    return self;
}

- (NSString *)getName {
    return self.m_name;
}

- (NSInteger)getId {
    return self.m_id;
}

- (BOOL)isEnabled {
    return self.m_enabled;
}

- (void)setAttempts:(iOSAdvertisementAttempts *)_attempts {
    self.m_attempts = _attempts;
}

- (iOSAdvertisementAttempts *)getAttempts {
    return self.m_attempts;
}

- (void)setCooldown:(iOSAdvertisementCooldown *)_cooldown {
    self.m_cooldown = _cooldown;
}

- (iOSAdvertisementCooldown *)getCooldown {
    return self.m_cooldown;
}

- (NSString *)getCooldownGroupName {
    return self.m_cooldownGroupName;
}

- (BOOL)parseAdPointBoolean:(NSDictionary *)_json key:(NSString *)_key required:(BOOL)_required defaultValue:(BOOL)_defaultValue {
    id value = [_json objectForKey:_key];

    if (value == nil) {
        if (_required) {
            IOS_LOGGER_ERROR(@"[iOSAdvertisementBasePoint] required key not found: %@", _key);
        }

        return _defaultValue;
    }

    if ([value isKindOfClass:[NSNumber class]] == NO) {
        IOS_LOGGER_ERROR(@"[iOSAdvertisementBasePoint] invalid key NSNumber type: %@, %@", _key, NSStringFromClass([value class]));

        return _defaultValue;
    }

    BOOL result = [value boolValue];

    return result;
}

- (NSInteger)parseAdPointInteger:(NSDictionary *)_json key:(NSString *)_key required:(BOOL)_required defaultValue:(NSInteger)_defaultValue minValue:(NSNumber *)_minValue maxValue:(NSNumber *)_maxValue {
    id value = [_json objectForKey:_key];

    if (value == nil) {
        if (_required) {
            IOS_LOGGER_ERROR(@"[iOSAdvertisementBasePoint] required key not found: %@", _key);
        }

        return _defaultValue;
    }

    if ([value isKindOfClass:[NSNumber class]] == NO) {
        Class valueClass = [value class];
        NSString * valueClassName = NSStringFromClass(valueClass);

        IOS_LOGGER_ERROR(@"[iOSAdvertisementBasePoint] invalid key NSNumber type: %@, %@", _key, valueClassName);

        return _defaultValue;
    }

    CFTypeID valueTypeId = CFGetTypeID((__bridge CFTypeRef)value);
    CFTypeID booleanTypeId = CFBooleanGetTypeID();

    if (valueTypeId == booleanTypeId) {
        Class valueClass = [value class];
        NSString * valueClassName = NSStringFromClass(valueClass);

        IOS_LOGGER_ERROR(@"[iOSAdvertisementBasePoint] invalid key integer type: %@, %@", _key, valueClassName);

        return _defaultValue;
    }

    if (_minValue != nil) {
        if ([value compare:_minValue] == NSOrderedAscending) {
            IOS_LOGGER_ERROR(@"%@ attribute %@ must be >= %@, but got %@; using default %ld"
                , self.m_name
                , _key
                , _minValue
                , value
                , (long)_defaultValue
            );

            return _defaultValue;
        }
    }

    if (_maxValue != nil) {
        if ([value compare:_maxValue] == NSOrderedDescending) {
            IOS_LOGGER_ERROR(@"%@ attribute %@ must be <= %@, but got %@; using default %ld"
                , self.m_name
                , _key
                , _maxValue
                , value
                , (long)_defaultValue
            );

            return _defaultValue;
        }
    }

    NSInteger result = [value integerValue];

    return result;
}

- (NSInteger)parseAdPointTimeInterval:(NSDictionary *)_json key:(NSString *)_key required:(BOOL)_required defaultValue:(NSInteger)_defaultValue minValue:(NSNumber *)_minValue maxValue:(NSNumber *)_maxValue {
    NSInteger resultSec = [self parseAdPointInteger:_json key:_key required:_required defaultValue:_defaultValue minValue:_minValue maxValue:_maxValue];

    NSInteger resultMillisec = resultSec * 1000;

    return resultMillisec;
}

- (NSString *)parseAdPointString:(NSDictionary *)_json key:(NSString *)_key required:(BOOL)_required defaultValue:(NSString *)_defaultValue {
    id value = [_json objectForKey:_key];

    if (value == nil) {
        if (_required) {
            IOS_LOGGER_ERROR(@"[iOSAdvertisementBasePoint] required key not found: %@", _key);
        }

        return _defaultValue;
    }

    if ([value isKindOfClass:[NSString class]] == NO) {
        IOS_LOGGER_ERROR(@"[iOSAdvertisementBasePoint] invalid key NSString type: %@, %@", _key, NSStringFromClass([value class]));

        return _defaultValue;
    }

    NSString * result = value;

    return result;
}

- (void)showAd {
    self.m_lastShowTime = [AppleDetail getTimestamp];

    [self.m_cooldown resetShownTimestamp];
}

@end
