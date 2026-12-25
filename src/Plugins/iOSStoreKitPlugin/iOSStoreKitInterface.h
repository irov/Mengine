#pragma once

#import "Environment/Apple/AppleIncluder.h"

@protocol iOSStoreKitProviderInterface <NSObject>

- (void)onStoreKitProductsResponse:(NSArray<NSDictionary *> *)_products;
- (void)onStoreKitProductsFailed;
- (void)onStoreKitTransaction:(NSDictionary *)_transaction;
- (void)onStoreKitTransactionFinished:(NSString *)_productIdentifier transactionIdentifier:(NSString *)_transactionIdentifier;
- (void)onStoreKitRestoreResult:(NSArray<NSDictionary *> *)_transactions successful:(BOOL)_successful;
- (void)onStoreKitPurchaseCancelled:(NSString *)_productIdentifier;
- (void)onStoreKitPurchasePending:(NSString *)_productIdentifier;
- (void)onStoreKitPurchaseFailed:(NSString *)_productIdentifier;
- (void)onStoreKitEntitlementChanged:(NSString *)_productIdentifier owned:(BOOL)_owned;
- (void)onStoreKitSubscriptionStatus:(NSString *)_productIdentifier status:(NSDictionary *)_status;

@end

@protocol iOSStoreKitInterface <NSObject>

+ (instancetype)sharedInstance;

- (void)setProvider:(id<iOSStoreKitProviderInterface>)_provider;
- (id<iOSStoreKitProviderInterface>)getProvider;

- (BOOL)canMakePayments;
- (void)requestProducts:(NSArray<NSString *> *)_consumableIdentifiers nonConsumableIdentifiers:(NSArray<NSString *> *)_nonConsumableIdentifiers;
- (BOOL)purchaseProduct:(NSString *)_productIdentifier accountToken:(NSString *)_accountToken;
- (void)completeTransactionDelivery:(NSString *)_transactionIdentifier successful:(BOOL)_successful;
- (void)restorePurchases;
- (BOOL)isOwnedProduct:(NSString *)_productIdentifier;
- (void)querySubscriptionStatus:(NSString *)_productIdentifier;
- (BOOL)showManageSubscriptions;

@end
