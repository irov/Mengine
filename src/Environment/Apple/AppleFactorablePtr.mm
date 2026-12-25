#include "AppleFactorablePtr.h"

@implementation AppleFactorablePtr

- (instancetype)initWithValue:(const Mengine::FactorablePtr &)_factorable {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.value = _factorable;
    
    return self;
}

- (const Mengine::FactorablePtr &)value {
    return self.value;
}

@end