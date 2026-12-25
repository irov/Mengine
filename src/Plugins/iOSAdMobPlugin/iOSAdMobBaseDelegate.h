#pragma once

#import "iOSAdMobInterface.h"

#import "Environment/Apple/AppleIncluder.h"
#import "Environment/iOS/iOSAdRevenueParam.h"

#import "Plugins/iOSAdvertisementPlugin/iOSAdvertisementInterface.h"

#import <GoogleMobileAds/GoogleMobileAds.h>

@interface iOSAdMobBaseDelegate : NSObject

- (instancetype _Nullable) initWithAdUnitIdentifier:(NSString * _Nonnull)_adUnitId
                                           adFormat:(NSString * _Nonnull)_adFormat
                                      advertisement:(id<iOSAdvertisementInterface> _Nonnull)_advertisement;

- (void) loadAd;
- (void) requestAd;
- (BOOL) canRequestAds;
- (void) onConsentChanged;
- (void) retryLoadAd;
- (NSInteger) increaseRequestId;
- (NSInteger) getRequestTimeMillisec;

- (NSDictionary * _Nonnull) getGADResponseInfoParams:(GADResponseInfo * _Nullable) _responseInfo;
- (NSDictionary * _Nonnull) getGADAdErrorParams:(NSError * _Nonnull) _error;

- (void) log:(NSString * _Nonnull) _callback;
- (void) log:(NSString * _Nonnull) _callback withParams:(NSDictionary * _Nonnull) _params;
- (void) log:(NSString * _Nonnull) _callback withError:(NSError * _Nonnull) _error;

- (void) event:(NSString * _Nonnull)_name params:(NSDictionary<NSString*, id> * _Nonnull)_params;

- (void) eventRevenue:(GADAdValue * _Nonnull)_adValue responseInfo:(GADResponseInfo * _Nullable)_responseInfo placement:(NSString * _Nullable)_placement format:(NSString * _Nonnull)_format;

- (GADRequest * _Nonnull) createAdRequest;

- (void) setAdFreeze:(BOOL)_freeze;

@property (nonatomic, strong) NSString * _Nonnull m_adUnitId;
@property (nonatomic, strong) NSString * _Nonnull m_adFormat;
@property (nonatomic, strong) id<iOSAdvertisementInterface> _Nonnull m_advertisement;

@property (nonatomic, assign) NSInteger m_enumeratorRequest;
@property (nonatomic, assign) NSInteger m_requestId;
@property (nonatomic, assign) NSInteger m_requestAttempt;
@property (nonatomic, assign) NSTimeInterval m_requestTimestamp;

@end
