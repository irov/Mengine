#import "iOSMARSDKDelegate.h"

#import "Environment/Apple/AppleDetail.h"
#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSLog.h"

@implementation iOSMARSDKDelegate

#pragma mark -

- (instancetype _Nonnull)initWithMARSDK:(id<iOSMARSDKInterface>)_marsdk {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_marsdk = _marsdk;

    return self;
}

- (UIView *)GetView {
    UIView * view = [self GetViewController].view;

    return view;
}

- (UIViewController *)GetViewController {
    UIViewController * rootViewController = Mengine::Helper::iOSGetRootViewController();

    return rootViewController;
}

- (void) OnPlatformInit: (NSDictionary *)_params {
    IOS_LOGGER_MESSAGE( @"OnPlatformInit params: %s"
        , [[NSString stringWithFormat:@"%@", _params] UTF8String]
    );

    id<iOSMARSDKProviderInterface> provider = [self.m_marsdk getProvider];

    if (provider == nil) {
        return;
    }

    [AppleDetail addMainQueueOperation:^{
        [provider onPlatformInit:_params];
    }];
}

- (void) OnRealName:(NSDictionary*)_params {
    IOS_LOGGER_MESSAGE( @"OnRealName params: %s"
        , [[NSString stringWithFormat:@"%@", _params] UTF8String]
    );

    id<iOSMARSDKProviderInterface> provider = [self.m_marsdk getProvider];

    if (provider == nil) {
        return;
    }

    [AppleDetail addMainQueueOperation:^{
        [provider onRealName:_params];
    }];
}

- (void) OnEventWithCode:(int)_code msg: (NSString*)_msg {
    IOS_LOGGER_MESSAGE( @"OnEventWithCode code:%d msg:%s"
        , _code
        , [_msg UTF8String]
    );

    id<iOSMARSDKProviderInterface> provider = [self.m_marsdk getProvider];

    if (provider == nil) {
        return;
    }

    [AppleDetail addMainQueueOperation:^{
        [provider onEventWithCode:_code msg:_msg];
    }];
}

- (void) OnEventCustom:(NSString*)_eventName params:(NSDictionary*)_params {
    IOS_LOGGER_MESSAGE( @"OnEventCustom event:%s params:%s"
        , [_eventName UTF8String]
        , [[NSString stringWithFormat:@"%@", _params] UTF8String]
    );

    id<iOSMARSDKProviderInterface> provider = [self.m_marsdk getProvider];

    if (provider == nil) {
        return;
    }

    [AppleDetail addMainQueueOperation:^{
        [provider onEventCustom:_eventName params:_params];
    }];
}

- (void) OnUserLogin: (NSDictionary *)_params {
    IOS_LOGGER_MESSAGE( @"OnUserLogin params:%s"
        , [[NSString stringWithFormat:@"%@", _params] UTF8String]
    );

    id<iOSMARSDKProviderInterface> provider = [self.m_marsdk getProvider];

    if (provider == nil) {
        return;
    }

    [AppleDetail addMainQueueOperation:^{
        [provider onUserLogin:_params];
    }];
}

- (void) OnUserLogout: (NSDictionary *)_params {
    IOS_LOGGER_MESSAGE( @"OnUserLogout params:%s"
        , [[NSString stringWithFormat:@"%@", _params] UTF8String]
    );

    id<iOSMARSDKProviderInterface> provider = [self.m_marsdk getProvider];

    if (provider == nil) {
        return;
    }

    [AppleDetail addMainQueueOperation:^{
        [provider onUserLogout:_params];
    }];
}

- (void) OnPayPaid: (NSDictionary *)_params {
    IOS_LOGGER_MESSAGE( @"OnPayPaid params:%s"
        , [[NSString stringWithFormat:@"%@", _params] UTF8String]
    );

    id<iOSMARSDKProviderInterface> provider = [self.m_marsdk getProvider];

    if (provider == nil) {
        return;
    }

    [AppleDetail addMainQueueOperation:^{
        [provider onPayPaid:_params];
    }];
}

@end
