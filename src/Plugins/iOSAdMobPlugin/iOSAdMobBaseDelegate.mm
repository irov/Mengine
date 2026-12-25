#import "iOSAdMobBaseDelegate.h"

#import "Environment/Apple/AppleDetail.h"

#import "Environment/iOS/iOSApplication.h"
#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSAnalytics.h"
#import "Environment/iOS/iOSLog.h"

@implementation iOSAdMobBaseDelegate {
    BOOL m_loadPending;
}

- (instancetype _Nullable) initWithAdUnitIdentifier:(NSString * _Nonnull)_adUnitId
                                           adFormat:(NSString * _Nonnull)_adFormat
                                      advertisement:(id<iOSAdvertisementInterface> _Nonnull)_advertisement {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_adUnitId = _adUnitId;
    self.m_adFormat = _adFormat;
    self.m_advertisement = _advertisement;

    self.m_requestAttempt = 0;
    self.m_enumeratorRequest = 0;
    self.m_requestId = 0;
    self.m_requestTimestamp = 0.0;

    return self;
}

- (NSDictionary * _Nonnull) getGADResponseInfoParams:(GADResponseInfo * _Nullable) _responseInfo {
    NSMutableDictionary * params = [NSMutableDictionary dictionary];

    if (_responseInfo != nil) {
        if (_responseInfo.responseIdentifier != nil) {
            [params setObject:_responseInfo.responseIdentifier forKey:@"responseIdentifier"];
        }
        if (_responseInfo.loadedAdNetworkResponseInfo != nil) {
            GADAdNetworkResponseInfo * loadedInfo = _responseInfo.loadedAdNetworkResponseInfo;
            if (loadedInfo.adNetworkClassName != nil) {
                [params setObject:loadedInfo.adNetworkClassName forKey:@"adNetworkClassName"];
            }
            NSDictionary<NSString *, id> * dictionaryRepresentation = loadedInfo.dictionaryRepresentation;
            if (dictionaryRepresentation != nil) {
                [params setObject:dictionaryRepresentation forKey:@"dictionaryRepresentation"];
            }
        }
    }

    return params;
}

- (NSDictionary * _Nonnull) getGADAdErrorParams:(NSError * _Nonnull) _error {
    NSMutableDictionary * params = [NSMutableDictionary dictionary];

    [params setObject:@(_error.code) forKey:@"code"];

    if (_error.localizedDescription != nil) {
        [params setObject:_error.localizedDescription forKey:@"message"];
    }

    if (_error.userInfo != nil) {
        NSDictionary * userInfo = _error.userInfo;

        if (userInfo[@"NSUnderlyingError"] != nil) {
            NSError * underlyingError = userInfo[@"NSUnderlyingError"];
            [params setObject:@(underlyingError.code) forKey:@"underlyingErrorCode"];
            if (underlyingError.localizedDescription != nil) {
                [params setObject:underlyingError.localizedDescription forKey:@"underlyingErrorMessage"];
            }
        }
    }

    return params;
}

- (void) log:(NSString * _Nonnull) _method {
    IOS_LOGGER_INFO(@"admob", @"[AdMob] %@: %@ adUnitId: %@ request: %ld attempt: %ld"
        , _method
        , self.m_adFormat
        , self.m_adUnitId
        , self.m_requestId
        , self.m_requestAttempt
    );
}

- (void) log:(NSString * _Nonnull) _method withParams:(NSDictionary * _Nonnull) _params {
    IOS_LOGGER_INFO(@"admob", @"[AdMob] %@: %@ adUnitId: %@ request: %ld attempt: %ld %@"
        , _method
        , self.m_adFormat
        , self.m_adUnitId
        , self.m_requestId
        , self.m_requestAttempt
        , _params
    );
}

- (void) log:(NSString * _Nonnull) _method withError:(NSError * _Nonnull) _error {
#if defined(MENGINE_DEBUG)
    NSDictionary * errorParams = [self getGADAdErrorParams:_error];

    IOS_LOGGER_INFO(@"admob", @"[AdMob] %@: %@ adUnitId: %@ request: %ld attempt: %ld with error: %@"
        , _method
        , self.m_adFormat
        , self.m_adUnitId
        , self.m_requestId
        , self.m_requestAttempt
        , errorParams
    );
#endif
}

- (BOOL) canRequestAds {
    iOSTransparencyConsentParam * consent = [iOSApplication.sharedInstance getTransparencyConsent];

    if ([consent canRequestAds] == NO) {
        return NO;
    }

    return YES;
}

- (void) loadAd {
    if ([self canRequestAds] == NO) {
        m_loadPending = YES;

        return;
    }

    m_loadPending = NO;
    [self requestAd];
}

- (void) requestAd {
    [AppleDetail raisePureVirtualMethodException:[self class] selector:_cmd];
}

- (void) onConsentChanged {
    if (m_loadPending == YES) {
        [self loadAd];
    }
}

- (void) retryLoadAd {
    self.m_requestAttempt++;

    NSTimeInterval delaySec = pow(2, MIN(6, self.m_requestAttempt));

    __weak iOSAdMobBaseDelegate * weakSelf = self;

    [AppleDetail addMainQueueOperation:^{
        [weakSelf loadAd];
    } afterSeconds:delaySec];
}

- (NSInteger) increaseRequestId {
    self.m_requestId = self.m_enumeratorRequest++;
    self.m_requestTimestamp = [[NSDate date] timeIntervalSince1970];

    return self.m_requestId;
}

- (NSInteger) getRequestTimeMillisec {
    NSTimeInterval timestamp = [[NSDate date] timeIntervalSince1970];
    NSTimeInterval requestTime = timestamp - self.m_requestTimestamp;

    NSInteger requestTimeMillisec = (NSInteger)(requestTime * 1000.0);

    return requestTimeMillisec;
}

- (void) event:(NSString * _Nonnull)_name params:(NSDictionary<NSString*, id> * _Nonnull)_params {
    NSInteger requestTimeMillisec = [self getRequestTimeMillisec];

    NSMutableDictionary<NSString*, id> * total_params = [@{
        @"ad_unit_id": self.m_adUnitId,
        @"request_id": @(self.m_requestId),
        @"request_time": @(requestTimeMillisec),
        @"request_attempt": @(self.m_requestAttempt)
    } mutableCopy];

    [total_params addEntriesFromDictionary:_params];

    [iOSAnalytics eventSystem:_name params:total_params];
}

- (void) eventRevenue:(GADAdValue * _Nonnull)_adValue responseInfo:(GADResponseInfo * _Nullable)_responseInfo placement:(NSString * _Nullable)_placement format:(NSString * _Nonnull)_format {
    GADAdNetworkResponseInfo * loadedInfo = _responseInfo.loadedAdNetworkResponseInfo;

    NSString * revenueSource = @"AdMob";
    NSString * revenueNetworkPlacement = @"";

    if (loadedInfo != nil) {
        if (loadedInfo.adSourceName != nil) {
            revenueSource = loadedInfo.adSourceName;
        } else if (loadedInfo.adNetworkClassName != nil) {
            revenueSource = loadedInfo.adNetworkClassName;
        }

        if (loadedInfo.adSourceInstanceName != nil) {
            revenueNetworkPlacement = loadedInfo.adSourceInstanceName;
        }
    }

    iOSAdRevenueParam * revenue = [[iOSAdRevenueParam alloc] init];
    revenue.REVENUE_PLATFORM = @"AdMob";
    revenue.REVENUE_COUNTRY_CODE = @"";
    revenue.REVENUE_PLACEMENT = _placement;
    revenue.REVENUE_NETWORK_PLACEMENT = revenueNetworkPlacement;
    revenue.REVENUE_SOURCE = revenueSource;
    revenue.REVENUE_FORMAT = _format;
    revenue.REVENUE_UNIT = self.m_adUnitId;
    revenue.REVENUE_CURRENCY = _adValue.currencyCode;
    revenue.REVENUE_VALUE = _adValue.value;

    [iOSDetail adRevenue:revenue];
}

- (GADRequest *) createAdRequest {
    GADRequest * request = [GADRequest request];
    request.requestAgent = @"Mengine";

    return request;
}

- (void) setAdFreeze:(BOOL)_freeze {
    [self.m_advertisement setAdFreeze:self.m_adUnitId freeze:_freeze];
}

@end
