#pragma once

#import "Environment/Apple/AppleIncluder.h"

@protocol iOSMARSDKProviderInterface <NSObject>

- (void)onPlatformInit:(NSDictionary *)_params;
- (void)onRealName:(NSDictionary *)_params;
- (void)onEventWithCode:(NSInteger)_code msg:(NSString *)_msg;
- (void)onEventCustom:(NSString *)_eventName params:(NSDictionary *)_params;

- (void)onUserLogin:(NSDictionary *)_params;
- (void)onUserLogout:(NSDictionary *)_params;
- (void)onPayPaid:(NSDictionary *)_params;

- (void)onPropComplete:(NSString *)_orderId;
- (void)onPropError:(NSString *)_orderId;

- (void)onPurchasedNonConsumable:(NSArray<NSString *> *)_purchased;

- (void)onAdRewardedDidFailed;
- (void)onAdRewardedDidLoaded;
- (void)onAdRewardedDidShow;
- (void)onAdRewardedDidShowFailed;
- (void)onAdRewardedDidClicked;
- (void)onAdRewardedDidClosed;
- (void)onAdRewardedDidSkipped;
- (void)onAdRewardedDidFinished:(NSString *)_itemName itemNum:(NSUInteger)_itemNum;

@end

@protocol iOSMARSDKInterface <NSObject>

+ (instancetype)sharedInstance;

- (void)setProvider:(id<iOSMARSDKProviderInterface>)_provider;
- (id<iOSMARSDKProviderInterface>)getProvider;

- (BOOL)login;
- (BOOL)logout;
- (BOOL)switchAccount;

- (void)requestNonConsumablePurchased;

- (void)submitExtendedData:(NSString *)_data;
- (void)submitPaymentData:(NSString *)_data;

- (void)propComplete:(NSString *)_productId;

- (void)showRewardVideoAd:(NSString *)_itemName itemNum:(NSUInteger)_itemNum;

- (NSInteger)getInternetDate;

@end
