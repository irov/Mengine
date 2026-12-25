#import "iOSNativePythonCallbackDesc.h"

@implementation iOSNativePythonCallbackDesc

- (instancetype)initWithCallback:(const pybind::object &)_cb
                            args:(const pybind::args &)_args {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    m_cb = _cb;
    m_args = _args;

    return self;
}

@end
