#import "ApplePythonProvider.h"

@implementation ApplePythonProvider

- (instancetype)initWithCbs:(const pybind::dict &)_cbs args:(const pybind::args &)_args {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_cbs = _cbs;
    self.m_args = _args;
    
    return self;
}

- (pybind::object)getMethod:(NSString *)_method {
    const char * method_str = [_method UTF8String];
    
    pybind::object py_cb = self.m_cbs[method_str];
    
    return py_cb;
}

@end
