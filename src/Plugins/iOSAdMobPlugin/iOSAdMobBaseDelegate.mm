#import "iOSAdMobBaseDelegate.h"

#import "Environment/Apple/AppleDetail.h"

#import "Environment/iOS/iOSApplication.h"
#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSAnalytics.h"
#import "Environment/iOS/iOSLog.h"

@implementation iOSAdMobBaseDelegate {
    BOOL m_loadPending;
}

- (instancetype _Nullable) initWithAdUnitIdentifier:(NSString * _Nonnull)adUnitId
                                           adFormat:(NSString * _Nonnull)adFormat
                                      advertisement:(id<iOSAdvertisementInterface> _Nonnull)advertisement {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_adUnitId = adUnitId;
    self.m_adFormat = adFormat;
    self.m_advertisement = advertisement;

    self.m_requestAttempt = 0;
    self.m_enumeratorRequest = 0;
    self.m_requestId = 0;
    self.m_requestTimestamp = 0.0;

    return self;
}

- (NSDictionary * _Nonnull) getGADResponseInfoParams:(GADResponseInfo * _Nullable) responseInfo {
    NSMutableDictionary * params = [NSMutableDictionary dictionary];

    if (responseInfo != nil) {
        if (responseInfo.responseIdentifier != nil) {
            [params setObject:responseInfo.responseIdentifier forKey:@"responseIdentifier"];
        }
        if (responseInfo.loadedAdNetworkResponseInfo != nil) {
            GADAdNetworkResponseInfo * loadedInfo = responseInfo.loadedAdNetworkResponseInfo;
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

- (NSDictionary * _Nonnull) getGADAdErrorParams:(NSError * _Nonnull) error {
    NSMutableDictionary * params = [NSMutableDictionary dictionary];

    [params setObject:@(error.code) forKey:@"code"];

    if (error.localizedDescription != nil) {
        [params setObject:error.localizedDescription forKey:@"message"];
    }

    if (error.userInfo != nil) {
        NSDictionary * userInfo = error.userInfo;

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

- (void) log:(NSString * _Nonnull) method {
    IOS_LOGGER_INFO(@"admob", @"[AdMob] %@: %@ adUnitId: %@ request: %ld attempt: %ld"
        , method
        , self.m_adFormat
        , self.m_adUnitId
        , self.m_requestId
        , self.m_requestAttempt
    );
}

- (void) log:(NSString * _Nonnull) method withParams:(NSDictionary * _Nonnull) params {
    IOS_LOGGER_INFO(@"admob", @"[AdMob] %@: %@ adUnitId: %@ request: %ld attempt: %ld %@"
        , method
        , self.m_adFormat
        , self.m_adUnitId
        , self.m_requestId
        , self.m_requestAttempt
        , params
    );
}

- (void) log:(NSString * _Nonnull) method withError:(NSError * _Nonnull) error {
#if defined(MENGINE_DEBUG)
    NSDictionary * errorParams = [self getGADAdErrorParams:error];

    IOS_LOGGER_INFO(@"admob", @"[AdMob] %@: %@ adUnitId: %@ request: %ld attempt: %ld with error: %@"
        , method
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

- (void) event:(NSString * _Nonnull)name params:(NSDictionary<NSString*, id> * _Nonnull)params {
    NSInteger requestTimeMillisec = [self getRequestTimeMillisec];

    NSMutableDictionary<NSString*, id> * total_params = [@{
        @"ad_unit_id": self.m_adUnitId,
        @"request_id": @(self.m_requestId),
        @"request_time": @(requestTimeMillisec),
        @"request_attempt": @(self.m_requestAttempt)
    } mutableCopy];

    [total_params addEntriesFromDictionary:params];

    [iOSAnalytics eventSystem:name params:total_params];
}

- (void) eventRevenue:(GADAdValue * _Nonnull)adValue responseInfo:(GADResponseInfo * _Nullable)responseInfo placement:(NSString * _Nullable)placement format:(NSString * _Nonnull)format {
    GADAdNetworkResponseInfo * loadedInfo = responseInfo.loadedAdNetworkResponseInfo;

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
    revenue.REVENUE_PLACEMENT = placement;
    revenue.REVENUE_NETWORK_PLACEMENT = revenueNetworkPlacement;
    revenue.REVENUE_SOURCE = revenueSource;
    revenue.REVENUE_FORMAT = format;
    revenue.REVENUE_UNIT = self.m_adUnitId;
    revenue.REVENUE_CURRENCY = adValue.currencyCode;
    revenue.REVENUE_VALUE = adValue.value;

    [iOSDetail adRevenue:revenue];
}

- (GADRequest *) createAdRequest {
    GADRequest * request = [GADRequest request];
    request.requestAgent = @"Mengine";

    return request;
}

- (void) setAdFreeze:(BOOL)freeze {
    [self.m_advertisement setAdFreeze:self.m_adUnitId freeze:freeze];
}

@end
