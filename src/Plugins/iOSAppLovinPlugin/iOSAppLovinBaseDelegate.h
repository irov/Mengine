#pragma once

#import "iOSAppLovinInterface.h"

#import "Environment/Apple/AppleIncluder.h"

#import "Plugins/iOSAdvertisementPlugin/iOSAdvertisementInterface.h"

#import <AppLovinSDK/AppLovinSDK.h>

@interface iOSAppLovinBaseDelegate : NSObject

- (instancetype _Nullable) initWithAdUnitIdentifier:(NSString * _Nonnull) _adUnitId
                                           adFormat:(MAAdFormat * _Nonnull) _adFormat
                                      advertisement:(id<iOSAdvertisementInterface> _Nonnull)_advertisement;

- (void) loadAd;
- (void) retryLoadAd;
- (NSInteger) increaseRequestId;
- (NSInteger) getRequestTimeMillisec;

- (NSDictionary * _Nonnull) getMAAdParams:(MAAd * _Nonnull) _ad;
- (NSDictionary * _Nonnull) getMAErrorParams:(MAError * _Nonnull) _error;
- (NSDictionary * _Nonnull) getMARewardParams:(MAReward * _Nonnull) _reward;

- (void) log:(NSString * _Nonnull) _callback;
- (void) log:(NSString * _Nonnull) _callback withParams:(NSDictionary * _Nonnull) _params;
- (void) log:(NSString * _Nonnull) _callback withMAAd:(MAAd * _Nonnull) _ad;
- (void) log:(NSString * _Nonnull) _callback withMAAd:(MAAd * _Nonnull) _ad withMAError:(MAError * _Nonnull)_error;
- (void) log:(NSString * _Nonnull) _callback withMAError:(MAError * _Nonnull)_error;
- (void) log:(NSString * _Nonnull) _callback withMAAd:(MAAd * _Nonnull) _ad withMAReward:(MAReward * _Nonnull)_reward;

- (void) event:(NSString * _Nonnull)_name params:(NSDictionary<NSString*, id> * _Nonnull)_params;
- (void) eventRevenue:(MAAd * _Nonnull) _ad;

- (void) setAdFreeze:(BOOL)_freeze;

@property (nonatomic, strong) NSString * _Nonnull m_adUnitId;
@property (nonatomic, strong) id<iOSAdvertisementInterface> _Nonnull m_advertisement;
@property (nonatomic, strong) MAAdFormat * _Nonnull m_adFormat;

@property (nonatomic, assign) NSInteger m_enumeratorRequest;
@property (nonatomic, assign) NSInteger m_requestId;
@property (nonatomic, assign) NSInteger m_requestAttempt;
@property (nonatomic, assign) NSTimeInterval m_requestTimestamp;

@end
