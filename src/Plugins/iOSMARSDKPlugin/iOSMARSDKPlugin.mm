#import "iOSMARSDKPlugin.h"

#import "Environment/Apple/AppleDetail.h"

#import "Environment/Apple/AppleBundle.h"
#import "Environment/Apple/AppleString.h"
#import "Environment/Apple/AppleErrorHelper.h"
#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSLog.h"


#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
#   include "iOSMARSDKScriptEmbedding.h"
#endif

#import "MARSDKCore/MARSDKCore.h"
#import "MARSDKCore/MARAd.h"
#import "EPSDK/EP_AppStorePay.h"

@implementation iOSMARSDKPlugin

+ (instancetype)sharedInstance {
    static iOSMARSDKPlugin * sharedInstance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        sharedInstance = [[iOSMARSDKPlugin alloc] init];
    });

    return sharedInstance;
}

- (instancetype)init {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_provider = nil;
    self.m_delegate = [[iOSMARSDKDelegate alloc] initWithMARSDK:self];
    self.m_adRewardedDelegate = [[iOSMARSDKAdRewardedDelegate alloc] initWithMARSDK:self];

    return self;
}

#pragma mark - iOSPluginInterface

- (void)onFinalize {
    [[MARSDK sharedInstance] setDelegate:nil];

    self.m_provider = nil;
    self.m_delegate = nil;
    self.m_adRewardedDelegate = nil;
}

#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
- (void)onRunBegin {
    Mengine::Helper::addScriptEmbedding<Mengine::iOSMARSDKScriptEmbedding>( MENGINE_DOCUMENT_FACTORABLE );
}

- (void)onStopEnd {
    Mengine::Helper::removeScriptEmbedding<Mengine::iOSMARSDKScriptEmbedding>();
}
#endif

- (BOOL)application:(UIApplication *)_application didFinishLaunchingWithOptions:(NSDictionary *)_launchOptions {
    [[MARSDK sharedInstance] setDelegate:self.m_delegate];

    NSDictionary * MARSDKConfig = Mengine::Helper::AppleGetBundlePluginConfig(@"MARSDK");
    [[MARSDK sharedInstance] initWithParams:MARSDKConfig];

#ifdef MENGINE_DEBUG
    [[MARSDK sharedInstance] openXcodeLog];
#endif

    [[MARSDK sharedInstance] application:_application didFinishLaunchingWithOptions:_launchOptions];

    return YES;
}

#pragma mark - UISceneSession lifecycle

- (void)applicationWillResignActive:(UIApplication *)_application {
    [[MARSDK sharedInstance] applicationWillResignActive:_application];
}

- (void)applicationDidEnterBackground:(UIApplication *)_application {
    [[MARSDK sharedInstance] applicationDidEnterBackground:_application];
}

- (void)applicationWillEnterForeground:(UIApplication *)_application {
    [[MARSDK sharedInstance] applicationWillEnterForeground:_application];
}

- (void)applicationDidBecomeActive:(UIApplication *)_application {
    [[MARSDK sharedInstance] applicationDidBecomeActive:_application];
}

- (void)applicationWillTerminate:(UIApplication *)_application {
    [[MARSDK sharedInstance] applicationWillTerminate:_application];
}

- (void)application:(UIApplication *)_application didRegisterForRemoteNotificationsWithDeviceToken:(NSData *)_deviceToken {
    [[MARSDK sharedInstance] application:_application didRegisterForRemoteNotificationsWithDeviceToken:_deviceToken];
}

- (void)application:(UIApplication *)_application didReceiveRemoteNotification:(NSDictionary *)_userInfo fetchCompletionHandler:(void(^)(UIBackgroundFetchResult)) _completionHandler {
    [[MARSDK sharedInstance] application:_application didReceiveRemoteNotification: _userInfo fetchCompletionHandler:_completionHandler];
}

- (BOOL)application:(UIApplication *)_application openURL:(NSURL *)_url options:(NSDictionary<NSString *,id> *)_options {
    BOOL result = [[MARSDK sharedInstance] application:_application openURL:_url options:_options];

    return result;
}

#pragma mark - iOSMARSDKInterface

- (void)setProvider:(id<iOSMARSDKProviderInterface>)_provider {
    self.m_provider = _provider;
}

- (id<iOSMARSDKProviderInterface>)getProvider {
    return self.m_provider;
}

- (BOOL)login {
    IOS_LOGGER_MESSAGE( @"login" );

    [[MARSDK sharedInstance] login];

    return YES;
}

- (BOOL)logout {
    IOS_LOGGER_MESSAGE( @"logout" );

    [[MARSDK sharedInstance] logout];

    return YES;
}

- (BOOL)switchAccount {
    IOS_LOGGER_MESSAGE( @"switchAccount" );

    [[MARSDK sharedInstance] switchAccount];

    return YES;
}

- (void)requestNonConsumablePurchased {
    IOS_LOGGER_MESSAGE( @"requestNonConsumablePurchased" );

    id<iOSMARSDKProviderInterface> provider = self.m_provider;

    [[EP_AppStorePay sharedInstance] setPurchasedNonConsumableArray:^(NSArray * _Nonnull _purchasedNonConsumableArray) {
        IOS_LOGGER_MESSAGE( @"onPurchasedNonConsumable: %@"
            , _purchasedNonConsumableArray
        );

        if (provider == nil) {
            IOS_LOGGER_ERROR( @"not setup MARSDK provider" );

            return;
        }

        [AppleDetail addMainQueueOperation:^{
            [provider onPurchasedNonConsumable:_purchasedNonConsumableArray];
        }];
    }];
}

- (void)submitExtendedData:(NSString *)_data {
    IOS_LOGGER_MESSAGE( @"submitExtendedData data: %@"
        , _data
    );

    MARUserExtraData * extraData = [MARUserExtraData dataFromJsonString:_data];

    [[MARSDK sharedInstance] submitExtraData:extraData];
}

- (void)submitPaymentData:(NSString *)_data {
    IOS_LOGGER_MESSAGE( @"submitPaymentData data: %@"
        , _data
    );

    MARProductInfo * productInfo = [MARProductInfo productFromJsonString:_data];

    if (productInfo == nil) {
        IOS_LOGGER_ERROR( @"invalid create product from data: %@"
            , _data
        );

        return;
    }

    [[MARSDK sharedInstance] pay:productInfo];
}

- (void)propComplete:(NSString *)_productId {
    IOS_LOGGER_MESSAGE( @"propComplete orderId: %@"
        , _productId
    );

    id<iOSMARSDKProviderInterface> provider = self.m_provider;
    NSString * orderId = [_productId copy];

    [[MARSDK sharedInstance] propComplete:orderId
                          responseHandler:^(NSURLResponse * _response, id _data, NSError * _connectionError) {
        (void)_response;

        if (_connectionError != nil) {
            IOS_LOGGER_ERROR( @"prop complete '%@' response failed data: %@ error: %@"
                , orderId
                , [AppleDetail NSIdToString:_data]
                , [AppleDetail getMessageFromNSError:_connectionError]
            );

            if (provider == nil) {
                IOS_LOGGER_ERROR( @"not setup MARSDK provider" );

                return;
            }

            [AppleDetail addMainQueueOperation:^{
                [provider onPropError:orderId];
            }];

            return;
        }

        IOS_LOGGER_MESSAGE( @"prop complete '%@' response successful data: %@"
            , orderId
            , _data
        );

        if (provider == nil) {
            IOS_LOGGER_ERROR( @"not setup MARSDK provider" );

            return;
        }

        [AppleDetail addMainQueueOperation:^{
            [provider onPropComplete:orderId];
        }];
    }];
}

- (void)showRewardVideoAd:(NSString *)_itemName itemNum:(NSUInteger)_itemNum {
    IOS_LOGGER_MESSAGE( @"showRewardVideoAd itemName: %@ itemNum: %u"
        , _itemName
        , (uint32_t)_itemNum
    );

    UIViewController * rootViewController = Mengine::Helper::iOSGetRootViewController();

    [[MARAd sharedInstance] showRewardVideoAd:rootViewController
                                     itemName:_itemName
                                      itemNum:(int)_itemNum
                                     delegate:self.m_adRewardedDelegate];
}

- (NSInteger)getInternetDate {
    NSInteger date = [[MARSDK sharedInstance] getInternetDate];

    return date;
}

@end
