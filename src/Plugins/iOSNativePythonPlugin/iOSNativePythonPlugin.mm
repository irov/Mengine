#import "iOSNativePythonPlugin.h"

#import "Environment/iOS/iOSLog.h"
#import "iOSNativePythonCallbackDesc.h"

#import "Environment/Apple/AppleSemaphoreListenerNSProxy.h"
#import "Environment/Apple/AppleSemaphoreService.h"

#include "Kernel/ScriptEmbeddingHelper.h"

#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
#   include "iOSNativePythonScriptEmbedding.h"
#endif

typedef NSMutableArray<iOSNativePythonCallbackDesc *> iOSNativePythonCallbacks;
typedef NSMutableDictionary<NSString *, iOSNativePythonCallbacks *> iOSNativePythonMethods;
typedef NSMutableDictionary<NSString *, iOSNativePythonMethods *> iOSNativePythonCallbacksMap;

@implementation iOSNativePythonPlugin {
    iOSNativePythonCallbacksMap * m_callbacks;
}

+ (instancetype)sharedInstance {
    static iOSNativePythonPlugin * sharedInstance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        sharedInstance = [[iOSNativePythonPlugin alloc] init];
    });

    return sharedInstance;
}

- (instancetype)init {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    m_callbacks = [NSMutableDictionary dictionary];

    return self;
}

- (BOOL)application:(UIApplication *)_application didFinishLaunchingWithOptions:(NSDictionary *)_launchOptions {
    (void)_application;
    (void)_launchOptions;

    return YES;
}

- (void)onFinalize {
    [AppleSemaphoreService.sharedInstance clearSemaphores];
    [m_callbacks removeAllObjects];
}

#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
- (void)onRunBegin {
    Mengine::Helper::addScriptEmbedding<Mengine::iOSNativePythonScriptEmbedding>( MENGINE_DOCUMENT_FUNCTION );
}

- (void)onStopEnd {
    Mengine::Helper::removeScriptEmbedding<Mengine::iOSNativePythonScriptEmbedding>();

    [AppleSemaphoreService.sharedInstance clearSemaphores];
    [m_callbacks removeAllObjects];
}
#endif

- (pybind::object)addAppleCallback:(NSString *)_plugin
                             method:(NSString *)_method
                           callback:(const pybind::object &)_cb
                               args:(const pybind::args &)_args {
    if (_plugin == nil) {
        _plugin = @"";
    }

    if (_method == nil) {
        _method = @"";
    }

    iOSNativePythonMethods * pluginMethods = m_callbacks[_plugin];

    if (pluginMethods == nil) {
        pluginMethods = [NSMutableDictionary dictionary];
        m_callbacks[_plugin] = pluginMethods;
    }

    iOSNativePythonCallbacks * callbacks = pluginMethods[_method];

    if (callbacks == nil) {
        callbacks = [NSMutableArray array];
        pluginMethods[_method] = callbacks;
    }

    iOSNativePythonCallbackDesc * desc = [[iOSNativePythonCallbackDesc alloc] initWithCallback:_cb args:_args];
    [callbacks addObject:desc];

    return _cb;
}

- (void)removeAppleCallback:(NSString *)_plugin
                     method:(NSString *)_method
                   callback:(const pybind::object &)_cb {
    if (_plugin == nil) {
        _plugin = @"";
    }

    if (_method == nil) {
        _method = @"";
    }

    iOSNativePythonMethods * pluginMethods = m_callbacks[_plugin];

    if (pluginMethods == nil) {
        IOS_LOGGER_ERROR( @"invalid remove iOS callback plugin '%@' method '%@' not found"
            , _plugin
            , _method
        );

        return;
    }

    iOSNativePythonCallbacks * callbacks = pluginMethods[_method];

    if (callbacks == nil) {
        IOS_LOGGER_ERROR( @"invalid remove iOS callback plugin '%@' method '%@' not found"
            , _plugin
            , _method
        );

        return;
    }

    NSUInteger index = NSNotFound;
    for (NSUInteger i = 0; i != callbacks.count; ++i) {
        iOSNativePythonCallbackDesc * desc = callbacks[i];

        if (desc->m_cb.ptr() == _cb.ptr()) {
            index = i;
            break;
        }
    }

    if (index == NSNotFound) {
        IOS_LOGGER_ERROR( @"invalid remove iOS callback plugin '%@' method '%@' not found [cb]"
            , _plugin
            , _method
        );

        return;
    }

    [callbacks removeObjectAtIndex:index];

    if (callbacks.count == 0) {
        [pluginMethods removeObjectForKey:_method];
    }

    if (pluginMethods.count == 0) {
        [m_callbacks removeObjectForKey:_plugin];
    }
}

- (void)activateSemaphore:(NSString * _Nonnull)_name withValue:(id _Nullable)_value {
    IOS_LOGGER_INFO( @"ios", @"activate semaphore '%@'"
        , _name
    );

    [AppleSemaphoreService.sharedInstance activateSemaphore:_name withValue:_value];
}

- (Mengine::AppleSemaphoreListenerInterfacePtr)waitSemaphore:(NSString * _Nonnull)_name
                                                    listener:(const Mengine::AppleSemaphoreListenerInterfacePtr &)_listener {
    IOS_LOGGER_INFO( @"ios", @"wait semaphore '%@'"
        , _name
    );

    AppleSemaphoreListenerNSProxy * proxy = [[AppleSemaphoreListenerNSProxy alloc] initWithListener:_listener];

    [AppleSemaphoreService.sharedInstance waitSemaphore:_name withListener:proxy];

    return _listener;
}

@end
