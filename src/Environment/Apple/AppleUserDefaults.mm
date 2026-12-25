#import "AppleUserDefaults.h"

#import "AppleBundle.h"

@implementation AppleUserDefaults

+ (BOOL)setStringForKey:(NSString *)_key value:(NSString *)_value {
    NSUserDefaults *defaults = [NSUserDefaults standardUserDefaults];
    
    if (defaults == nil) {
        return NO;
    }
    
    [defaults setObject:_value forKey:_key];
    [defaults synchronize];
    
    return YES;
}

+ (NSString *)getStringForKey:(NSString *)_key defaultValue:(NSString *)_defaultValue {
    NSUserDefaults *defaults = [NSUserDefaults standardUserDefaults];
    
    if (defaults == nil) {
        return _defaultValue;
    }
    
    if ([defaults objectForKey:_key] == nil) {
        return _defaultValue;
    }
    
    NSString * value = [defaults stringForKey:_key];
    
    return value;
}

+ (BOOL)setBooleanForKey:(NSString *)_key value:(BOOL)_value {
    NSUserDefaults *defaults = [NSUserDefaults standardUserDefaults];
    
    if (defaults == nil) {
        return NO;
    }
    
    [defaults setBool:_value forKey:_key];
    [defaults synchronize];
    
    return YES;
}

+ (BOOL)getBooleanForKey:(NSString *)_key defaultValue:(BOOL)_defaultValue {
    NSUserDefaults *defaults = [NSUserDefaults standardUserDefaults];
    
    if (defaults == nil) {
        return _defaultValue;
    }
    
    if ([defaults objectForKey:_key] == nil) {
        return _defaultValue;
    }
    
    BOOL value = [defaults boolForKey:_key];
    
    return value;
}

+ (BOOL)setIntegerForKey:(NSString *)_key value:(NSInteger)_value {
    NSUserDefaults *defaults = [NSUserDefaults standardUserDefaults];
    
    if (defaults == nil) {
        return NO;
    }
    
    [defaults setInteger:_value forKey:_key];
    [defaults synchronize];
    
    return YES;
}

+ (NSInteger)getIntegerForKey:(NSString *)_key defaultValue:(NSInteger)_defaultValue {
    NSUserDefaults *defaults = [NSUserDefaults standardUserDefaults];
    
    if (defaults == nil) {
        return _defaultValue;
    }
    
    if ([defaults objectForKey:_key] == nil) {
        return _defaultValue;
    }
    
    NSInteger value = [defaults integerForKey:_key];
    
    return value;
}

+ (BOOL)addIntegerForKey:(NSString *)_key value:(NSInteger)_value {
    NSInteger currentValue = [self getIntegerForKey:_key defaultValue:0];
    NSInteger newValue = (NSInteger)((NSUInteger)currentValue + (NSUInteger)_value);

    if ([self setIntegerForKey:_key value:newValue] == NO) {
        return NO;
    }

    return YES;
}

+ (BOOL)hasKey:(NSString *)_key {
    NSUserDefaults *defaults = [NSUserDefaults standardUserDefaults];
    
    if (defaults == nil) {
        return NO;
    }
    
    if ([defaults objectForKey:_key] == nil) {
        return NO;
    }
    
    return YES;
}

+ (BOOL)removeKey:(NSString *)_key {
    NSUserDefaults *defaults = [NSUserDefaults standardUserDefaults];
    
    if (defaults == nil) {
        return NO;
    }

    [defaults removeObjectForKey:_key];
    [defaults synchronize];
    
    return YES;
}

+ (BOOL)clear {
    NSUserDefaults *defaults = [NSUserDefaults standardUserDefaults];
    
    if (defaults == nil) {
        return NO;
    }

    NSString * appDomain = [AppleBundle getIdentifier];
    
    [defaults removePersistentDomainForName:appDomain];
    [defaults synchronize];
    
    return YES;
}

@end
