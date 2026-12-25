#pragma once

#import "Environment/Apple/AppleIncluder.h"

#include "Environment/Python/PythonIncluder.h"

@interface iOSNativePythonCallbackDesc : NSObject {
@public
    pybind::object m_cb;
    pybind::args m_args;
}

- (instancetype)initWithCallback:(const pybind::object &)_cb
                            args:(const pybind::args &)_args;

@end
