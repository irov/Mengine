#import "iOSAdvertisementAttempts.h"

#import "Environment/Apple/AppleUserDefaults.h"

#import "Environment/iOS/iOSLog.h"

@implementation iOSAdvertisementAttempts {
    NSString * m_preferenceKey;
    NSInteger m_attempts;
}

- (instancetype)initWithPreferenceKey:(NSString *)_preferenceKey {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    m_preferenceKey = _preferenceKey;
    m_attempts = [AppleUserDefaults getIntegerForKey:m_preferenceKey defaultValue:0];

    return self;
}

- (NSInteger)getAttempts {
    @synchronized (self) {
        return m_attempts;
    }
}

- (NSInteger)incrementAttempts {
    @synchronized (self) {
        m_attempts++;

        return m_attempts;
    }
}

- (void)save {
    @synchronized (self) {
        if ([AppleUserDefaults setIntegerForKey:m_preferenceKey value:m_attempts] == NO) {
            IOS_LOGGER_WARNING(@"failed to save attempts '%@'", m_preferenceKey);
        }
    }
}

@end
