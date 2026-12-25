#import "AppleKeyChain.h"

#import "Environment/Apple/AppleLog.h"

@implementation AppleKeyChain

+ (BOOL)setDataForKey:(NSString *)_key data:(NSData *)_data {
    NSString * tag = [[NSBundle mainBundle] objectForInfoDictionaryKey:@"CFBundleIdentifier"];
    
    NSDictionary * query = @{
        (__bridge id)kSecClass:(__bridge id)kSecClassGenericPassword,
        (__bridge id)kSecAttrService:tag,
        (__bridge id)kSecAttrAccount:_key
    };
    
    OSStatus status_matching = ::SecItemCopyMatching((__bridge CFDictionaryRef)query, NULL);
    
    if (status_matching == errSecSuccess) {
        NSDictionary * attributesToUpdate = @{(__bridge id)kSecValueData:_data};
        
        OSStatus status_update = ::SecItemUpdate((__bridge CFDictionaryRef)query, (__bridge CFDictionaryRef)attributesToUpdate);
        
        if (status_update != errSecSuccess) {
            CFStringRef errorMessage = ::SecCopyErrorMessageString(status_update, NULL);
            
            [AppleLog withFormat:@"Keychain %@ [setDataForKey] update failed: %@ (status code: %d)", _key, errorMessage, (int)status_update];
            
            if (errorMessage) {
                ::CFRelease(errorMessage);
            }
            
            return NO;
        }
        
        return YES;
    }
    
    if (status_matching != errSecItemNotFound) {
        CFStringRef errorMessage = ::SecCopyErrorMessageString(status_matching, NULL);
        
        [AppleLog withFormat:@"Keychain %@ [setDataForKey] matching failed: %@ (status code: %d)", _key, errorMessage, (int)status_matching];
        
        if (errorMessage) {
            ::CFRelease(errorMessage);
        }
        
        return NO;
    }
    
    NSDictionary * newItem = @{
        (__bridge id)kSecClass:(__bridge id)kSecClassGenericPassword,
        (__bridge id)kSecAttrService:tag,
        (__bridge id)kSecAttrAccount:_key,
        (__bridge id)kSecValueData:_data
    };

    OSStatus status_add = ::SecItemAdd((__bridge CFDictionaryRef)newItem, NULL);
    
    if (status_add != errSecSuccess) {
        CFStringRef errorMessage = ::SecCopyErrorMessageString(status_add, NULL);
        
        [AppleLog withFormat:@"Keychain %@ [setDataForKey] add failed: %@ (status code: %d)", _key, errorMessage, (int)status_add];
        
        if (errorMessage) {
            ::CFRelease(errorMessage);
        }
        
        return NO;
    }
    
    return YES;
}

+ (NSData *)getDataForKey:(NSString *)_key {
    NSString * tag = [[NSBundle mainBundle] objectForInfoDictionaryKey:@"CFBundleIdentifier"];
    
    NSDictionary * query = @{
        (__bridge id)kSecClass: (__bridge id)kSecClassGenericPassword,
        (__bridge id)kSecAttrService:tag,
        (__bridge id)kSecAttrAccount:_key,
        (__bridge id)kSecReturnData:@YES,
        (__bridge id)kSecMatchLimit:(__bridge id)kSecMatchLimitOne
    };
    
    CFTypeRef result = NULL;
    OSStatus status_matching = ::SecItemCopyMatching((__bridge CFDictionaryRef)query, &result);
    
    if (status_matching == errSecItemNotFound) {
        return nil;
    }
    
    if (status_matching != errSecSuccess) {
        CFStringRef errorMessage = ::SecCopyErrorMessageString(status_matching, NULL);
        
        [AppleLog withFormat:@"Keychain %@ [getDataForKey] matching failed: %@ (status code: %d)", _key, errorMessage, (int)status_matching];
        
        if (errorMessage) {
            ::CFRelease(errorMessage);
        }
        
        return nil;
    }
     
    NSData * data = (__bridge_transfer NSData *)result;
    
    return data;
}

+ (BOOL)setStringForKey:(NSString *)_key value:(NSString *)_value {
    NSData * data = [_value dataUsingEncoding:NSUTF8StringEncoding];
    
    BOOL successful = [AppleKeyChain setDataForKey:_key data:data];
    
    return successful;
}

+ (NSString *)getStringForKey:(NSString *)_key defaultValue:(NSString *)_defaultValue {
    NSData * data = [AppleKeyChain getDataForKey:_key];
    
    if (data == nil) {
        return _defaultValue;
    }
    
    NSString * value = [[NSString alloc] initWithData:data encoding:NSUTF8StringEncoding];
    
    return value;
}

+ (BOOL)setBooleanForKey:(NSString *)_key value:(BOOL)_value {
    NSData * data = [NSData dataWithBytes:&_value length:sizeof(BOOL)];
    
    BOOL successful = [AppleKeyChain setDataForKey:_key data:data];
    
    return successful;
}

+ (BOOL)getBooleanForKey:(NSString *)_key defaultValue:(BOOL)_defaultValue {
    NSData * data = [AppleKeyChain getDataForKey:_key];
    
    if (data == nil) {
        return _defaultValue;
    }
    
    if (data.length != sizeof(BOOL)) {
        return _defaultValue;
    }
    
    BOOL value;
    [data getBytes:&value length:sizeof(BOOL)];

    return value;
}

+ (BOOL)setIntegerForKey:(NSString *)_key value:(NSInteger)_value {
    NSData * data = [NSData dataWithBytes:&_value length:sizeof(NSInteger)];
    
    BOOL successful = [AppleKeyChain setDataForKey:_key data:data];
    
    return successful;
}

+ (NSInteger)getIntegerForKey:(NSString *)_key defaultValue:(NSInteger)_defaultValue {
    NSData * data = [AppleKeyChain getDataForKey:_key];
    
    if (data == nil) {
        return _defaultValue;
    }
    
    if (data.length != sizeof(NSInteger)) {
        return _defaultValue;
    }
    
    NSInteger value;
    [data getBytes:&value length:sizeof(NSInteger)];

    return value;
}

+ (BOOL)setDoubleForKey:(NSString *)_key value:(double)_value {
    NSData * data = [NSData dataWithBytes:&_value length:sizeof(double)];
    
    BOOL successful = [AppleKeyChain setDataForKey:_key data:data];
    
    return successful;
}

+ (double)getDoubleForKey:(NSString *)_key defaultValue:(double)_defaultValue {
    NSData * data = [AppleKeyChain getDataForKey:_key];
    
    if (data == nil) {
        return _defaultValue;
    }
    
    if (data.length != sizeof(double)) {
        return _defaultValue;
    }
    
    double value;
    [data getBytes:&value length:sizeof(double)];

    return value;
}

+ (BOOL)setTimeIntervalForKey:(NSString *)_key value:(NSTimeInterval)_value {
    NSData * data = [NSData dataWithBytes:&_value length:sizeof(NSTimeInterval)];
    
    if (data == nil) {
        return NO;
    }
    
    BOOL successful = [AppleKeyChain setDataForKey:_key data:data];
    
    return successful;
}

+ (NSTimeInterval)getTimeIntervalForKey:(NSString *)_key defaultValue:(NSTimeInterval)_defaultValue {
    NSData * data = [AppleKeyChain getDataForKey:_key];
    
    if (data == nil) {
        return _defaultValue;
    }
    
    if (data.length != sizeof(NSTimeInterval)) {
        return _defaultValue;
    }
    
    NSTimeInterval value;
    [data getBytes:&value length:sizeof(NSTimeInterval)];

    return value;
}

+ (BOOL)setSetForKey:(NSString *)_key value:(NSSet *)_value {
    NSError * error = nil;
    NSData * data = [NSKeyedArchiver archivedDataWithRootObject:_value
                                          requiringSecureCoding:NO
                                                          error:&error];
    
    if (data == nil) {
        [AppleLog withFormat:@"AppleKeyChain setSetForKey: %@ value: %@ archive failed: %@", _key, _value, error];
        
        return NO;
    }
    
    BOOL successful = [AppleKeyChain setDataForKey:_key data:data];
    
    return successful;
}

+ (NSSet *)getSetForKey:(NSString *)_key {
    NSData *data = [AppleKeyChain getDataForKey:_key];
    
    if (data == nil) {
        return nil;
    }
    
    NSError * error = nil;
    NSSet * result = [NSKeyedUnarchiver unarchivedObjectOfClass:[NSSet class]
                                                       fromData:data
                                                          error:&error];
    
    if (result == nil) {
        [AppleLog withFormat:@"AppleKeyChain getSetForKey: %@ unarchive failed: %@", _key, error];
        
        return nil;
    }
    
    return result;
}

+ (BOOL)hasKey:(NSString *)_key {
    NSString * tag = [[NSBundle mainBundle] objectForInfoDictionaryKey:@"CFBundleIdentifier"];
    
    NSDictionary * query = @{
        (__bridge id)kSecClass:(__bridge id)kSecClassGenericPassword,
        (__bridge id)kSecAttrService:tag,
        (__bridge id)kSecAttrAccount:_key,
        (__bridge id)kSecReturnData:@NO,
        (__bridge id)kSecMatchLimit:(__bridge id)kSecMatchLimitOne
    };
    
    OSStatus status_matching = ::SecItemCopyMatching((__bridge CFDictionaryRef)query, NULL);
    
    if (status_matching == errSecSuccess) {
        return YES;
    }
    
    if (status_matching == errSecItemNotFound) {
        return NO;
    }
    
    CFStringRef errorMessage = ::SecCopyErrorMessageString(status_matching, NULL);
    
    [AppleLog withFormat:@"Keychain %@ [hasKey] matching failed: %@ (status code: %d)", _key, errorMessage, (int)status_matching];
    
    if (errorMessage) {
        ::CFRelease(errorMessage);
    }
    
    return NO;
}

+ (BOOL)removeKey:(NSString *)_key {
    NSString * tag = [[NSBundle mainBundle] objectForInfoDictionaryKey:@"CFBundleIdentifier"];
    
    NSDictionary * query = @{
        (__bridge id)kSecClass: (__bridge id)kSecClassGenericPassword,
        (__bridge id)kSecAttrService:tag,
        (__bridge id)kSecAttrAccount:_key
    };
    
    OSStatus status = ::SecItemDelete((__bridge CFDictionaryRef)query);
    
    if (status == errSecSuccess) {
        return YES;
    }
    
    if (status == errSecItemNotFound) {
        return YES;
    }
    
    CFStringRef errorMessage = ::SecCopyErrorMessageString(status, NULL);
    [AppleLog withFormat:@"Keychain %@ [removeKey] delete failed: %@ (status code: %d)", _key, errorMessage, (int)status];
    
    if (errorMessage) {
        ::CFRelease(errorMessage);
    }
    
    return NO;
}

+ (BOOL)clear {
    NSString * tag = [[NSBundle mainBundle] objectForInfoDictionaryKey:@"CFBundleIdentifier"];
    
    NSDictionary * query = @{
        (__bridge id)kSecClass:(__bridge id)kSecClassGenericPassword,
        (__bridge id)kSecAttrService:tag
    };
    
    OSStatus status = ::SecItemDelete((__bridge CFDictionaryRef)query);
    
    if (status == errSecSuccess) {
        return YES;
    }
    
    if (status == errSecItemNotFound) {
        return YES;
    }
    
    CFStringRef errorMessage = ::SecCopyErrorMessageString(status, NULL);
    [AppleLog withFormat:@"Keychain [clear] delete failed: %@ (status code: %d)", errorMessage, (int)status];
        
    if (errorMessage) {
        ::CFRelease(errorMessage);
    }
        
    return NO;
}

@end
