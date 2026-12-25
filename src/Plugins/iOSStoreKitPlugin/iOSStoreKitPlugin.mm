#import "iOSStoreKitPlugin.h"

#import "iOSStoreKitEntitlements.h"
#import "iOSStoreKitPlugin-Swift.h"

#import "Environment/Apple/AppleDetail.h"
#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSLog.h"

#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
#   include "Kernel/ScriptEmbeddingHelper.h"

#   include "iOSStoreKitScriptEmbedding.h"
#endif

@interface iOSStoreKitPlugin () <MengineStoreKitServiceDelegate>

@property (nonatomic, strong) MengineStoreKitService * m_service;
@property (nonatomic, strong) id<iOSStoreKitProviderInterface> m_provider;

@end

@implementation iOSStoreKitPlugin

+ (instancetype)sharedInstance {
    static iOSStoreKitPlugin * sharedInstance = nil;
    static dispatch_once_t onceToken;
    dispatch_once( &onceToken, ^{
        sharedInstance = [iOSDetail getPluginDelegateOfClass:iOSStoreKitPlugin.class];
    } );

    return sharedInstance;
}

- (instancetype)init {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_service = [[MengineStoreKitService alloc] init];
    self.m_service.delegate = self;

    return self;
}

- (void)performProvider:(void (^)(id<iOSStoreKitProviderInterface> _provider))_block {
    id<iOSStoreKitProviderInterface> provider = self.m_provider;

    if (provider == nil) {
        return;
    }

    __weak iOSStoreKitPlugin * weakSelf = self;
    __weak id<iOSStoreKitProviderInterface> weakProvider = provider;

    [AppleDetail addMainQueueOperation:^{
        iOSStoreKitPlugin * strongSelf = weakSelf;
        id<iOSStoreKitProviderInterface> currentProvider = weakProvider;

        if (strongSelf == nil || currentProvider == nil) {
            return;
        }

        if (strongSelf.m_provider != currentProvider) {
            return;
        }

        _block(currentProvider);
    }];
}

#pragma mark - iOSPluginInterface

- (BOOL)application:(UIApplication *)_application didFinishLaunchingWithOptions:(NSDictionary *)_launchOptions {
    MENGINE_UNUSED( _application );
    MENGINE_UNUSED( _launchOptions );

    return YES;
}

- (void)onRunBegin {
#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    Mengine::Helper::addScriptEmbedding<Mengine::iOSStoreKitScriptEmbedding>( MENGINE_DOCUMENT_FUNCTION );
#endif
}

- (void)onStopEnd {
    [self setProvider:nil];

#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    Mengine::Helper::removeScriptEmbedding<Mengine::iOSStoreKitScriptEmbedding>();
#endif
}

- (void)onFinalize {
    [self setProvider:nil];
}

#pragma mark - iOSStoreKitInterface

- (void)setProvider:(id<iOSStoreKitProviderInterface>)_provider {
    if (self.m_provider == _provider) {
        return;
    }

    self.m_provider = _provider;

    if (_provider == nil) {
        [self.m_service stop];

        return;
    }

    [self.m_service start];
}

- (id<iOSStoreKitProviderInterface>)getProvider {
    return self.m_provider;
}

- (BOOL)canMakePayments {
    if (self.m_service.canMakePayments == NO) {
        return NO;
    }

    return YES;
}

- (void)requestProducts:(NSArray<NSString *> *)_consumableIdentifiers nonConsumableIdentifiers:(NSArray<NSString *> *)_nonConsumableIdentifiers {
    IOS_LOGGER_MESSAGE( @"request products: %@ %@"
        , _consumableIdentifiers
        , _nonConsumableIdentifiers
    );

    [self.m_service requestProducts:_consumableIdentifiers nonConsumableIdentifiers:_nonConsumableIdentifiers];
}

- (BOOL)purchaseProduct:(NSString *)_productIdentifier accountToken:(NSString *)_accountToken {
    IOS_LOGGER_MESSAGE( @"purchaseProduct: %@"
        , _productIdentifier
    );

    if ([self.m_service purchase:_productIdentifier accountToken:_accountToken] == NO) {
        return NO;
    }

    return YES;
}

- (void)completeTransactionDelivery:(NSString *)_transactionIdentifier successful:(BOOL)_successful {
    [self.m_service completeTransactionDelivery:_transactionIdentifier successful:_successful];
}

- (void)restorePurchases {
    IOS_LOGGER_MESSAGE( @"restorePurchases" );

    [self.m_service restorePurchases];
}

- (BOOL)isOwnedProduct:(NSString *)_productIdentifier {
    if ([[iOSStoreKitEntitlements sharedInstance] isPurchased:_productIdentifier] == NO) {
        return NO;
    }

    return YES;
}

- (void)querySubscriptionStatus:(NSString *)_productIdentifier {
    [self.m_service querySubscriptionStatus:_productIdentifier];
}

- (BOOL)showManageSubscriptions {
    if ([self.m_service showManageSubscriptions] == NO) {
        return NO;
    }

    return YES;
}

#pragma mark - MengineStoreKitServiceDelegate

- (void)storeKitProductsResponse:(NSArray<NSDictionary *> *)_products invalidIdentifiers:(NSArray<NSString *> *)_invalidIdentifiers {
    IOS_LOGGER_MESSAGE( @"products response count: %lu"
        , (unsigned long)_products.count
    );

    if (_invalidIdentifiers.count != 0) {
        IOS_LOGGER_WARNING( @"StoreKit rejected product identifiers: %@"
            , _invalidIdentifiers
        );
    }

    if (_products.count == 0) {
        IOS_LOGGER_WARNING( @"StoreKit returned an empty catalog. Check Product IDs, storefront availability and Paid Apps agreement in App Store Connect." );
    }

    [self performProvider:^(id<iOSStoreKitProviderInterface> _provider) {
        [_provider onStoreKitProductsResponse:_products];
    }];
}

- (void)storeKitProductsFailed:(NSString *)_error {
    IOS_LOGGER_ERROR( @"products request failed: %@"
        , _error
    );

    [self performProvider:^(id<iOSStoreKitProviderInterface> _provider) {
        [_provider onStoreKitProductsFailed];
    }];
}

- (void)storeKitTransaction:(NSDictionary *)_transaction {
    IOS_LOGGER_MESSAGE( @"transaction: %@ product: %@"
        , _transaction[@"transactionId"]
        , _transaction[@"productId"]
    );

    [self performProvider:^(id<iOSStoreKitProviderInterface> _provider) {
        [_provider onStoreKitTransaction:_transaction];
    }];
}

- (void)storeKitTransactionFinished:(NSString *)_productIdentifier transactionIdentifier:(NSString *)_transactionIdentifier {
    IOS_LOGGER_MESSAGE( @"finished transaction: %@ product: %@"
        , _transactionIdentifier
        , _productIdentifier
    );

    [self performProvider:^(id<iOSStoreKitProviderInterface> _provider) {
        [_provider onStoreKitTransactionFinished:_productIdentifier transactionIdentifier:_transactionIdentifier];
    }];
}

- (void)storeKitRestoreResult:(NSArray<NSDictionary *> *)_transactions error:(NSString *)_error {
    if (_error != nil) {
        IOS_LOGGER_ERROR( @"restore purchases failed: %@"
            , _error
        );
    } else {
        IOS_LOGGER_MESSAGE( @"restore purchases finished" );
    }

    BOOL successful = _error == nil;

    [self performProvider:^(id<iOSStoreKitProviderInterface> _provider) {
        [_provider onStoreKitRestoreResult:_transactions successful:successful];
    }];
}

- (void)storeKitPurchaseCancelled:(NSString *)_productIdentifier {
    IOS_LOGGER_MESSAGE( @"purchase cancelled: %@"
        , _productIdentifier
    );

    [self performProvider:^(id<iOSStoreKitProviderInterface> _provider) {
        [_provider onStoreKitPurchaseCancelled:_productIdentifier];
    }];
}

- (void)storeKitPurchasePending:(NSString *)_productIdentifier {
    IOS_LOGGER_MESSAGE( @"purchase pending: %@"
        , _productIdentifier
    );

    [self performProvider:^(id<iOSStoreKitProviderInterface> _provider) {
        [_provider onStoreKitPurchasePending:_productIdentifier];
    }];
}

- (void)storeKitPurchaseFailed:(NSString *)_productIdentifier error:(NSString *)_error {
    IOS_LOGGER_ERROR( @"purchase failed: %@ error: %@"
        , _productIdentifier
        , _error
    );

    [self performProvider:^(id<iOSStoreKitProviderInterface> _provider) {
        [_provider onStoreKitPurchaseFailed:_productIdentifier];
    }];
}

- (void)storeKitEntitlements:(NSDictionary<NSString *, NSNumber *> *)_entitlements {
    iOSStoreKitEntitlements * storage = [iOSStoreKitEntitlements sharedInstance];

    for (NSString * productIdentifier in _entitlements) {
        BOOL owned = [_entitlements[productIdentifier] boolValue];

        if (owned == YES) {
            [storage add:productIdentifier];
        } else {
            [storage remove:productIdentifier];
        }

        [self performProvider:^(id<iOSStoreKitProviderInterface> _provider) {
            [_provider onStoreKitEntitlementChanged:productIdentifier owned:owned];
        }];
    }
}

- (void)storeKitSubscriptionStatus:(NSString *)_productIdentifier status:(NSDictionary *)_status {
    [self performProvider:^(id<iOSStoreKitProviderInterface> _provider) {
        [_provider onStoreKitSubscriptionStatus:_productIdentifier status:_status];
    }];
}

@end
