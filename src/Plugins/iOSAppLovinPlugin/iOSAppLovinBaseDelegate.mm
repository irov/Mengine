#import "iOSAppLovinBaseDelegate.h"

#import "Environment/Apple/AppleDetail.h"

#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSAnalytics.h"
#import "Environment/iOS/iOSLog.h"

@implementation iOSAppLovinBaseDelegate

- (instancetype _Nullable) initWithAdUnitIdentifier:(NSString * _Nonnull) _adUnitId
                                           adFormat:(MAAdFormat * _Nonnull) _adFormat
                                      advertisement:(id<iOSAdvertisementInterface> _Nonnull)_advertisement {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_adUnitId = _adUnitId;
    self.m_adFormat = _adFormat;

    self.m_requestAttempt = 0;
    self.m_enumeratorRequest = 0;
    self.m_requestId = 0;
    self.m_requestTimestamp = 0.0;

    return self;
}

- (NSDictionary *) getMAAdParams:(MAAd *) _ad {
    NSMutableDictionary * params = [NSMutableDictionary dictionary];

    [params setObject:_ad.format.label forKey:@"format"];
    [params setObject:@[@(_ad.size.width), @(_ad.size.height)] forKey:@"size"];
    [params setObject:_ad.adUnitIdentifier forKey:@"adUnitIdentifier"];
    [params setObject:_ad.networkName forKey:@"networkName"];
    [params setObject:_ad.networkPlacement forKey:@"networkPlacement"];
    [params setObject:@(_ad.revenue) forKey:@"revenue"];
    [params setObject:_ad.revenuePrecision forKey:@"revenuePrecision"];

    if (_ad.creativeIdentifier != nil) {
        [params setObject:_ad.creativeIdentifier forKey:@"creativeIdentifier"];
    }

    if (_ad.placement != nil) {
        [params setObject:_ad.placement forKey:@"placement"];
    }

    if (_ad.DSPName != nil) {
        [params setObject:_ad.DSPName forKey:@"DSPName"];
    }

    if (_ad.DSPIdentifier != nil) {
        [params setObject:_ad.DSPIdentifier forKey:@"DSPIdentifier"];
    }

    return params;
}

- (NSDictionary * _Nonnull) getMAErrorParams:(MAError * _Nonnull) _error {
    NSDictionary * params = @{
        @"code": @(_error.code),
        @"message": _error.message,
        @"mediatedNetworkErrorCode": @(_error.mediatedNetworkErrorCode),
        @"mediatedNetworkErrorMessage": _error.mediatedNetworkErrorMessage,
        @"requestLatency": @(_error.requestLatency)
    };

    return params;
}

- (NSDictionary * _Nonnull) getMARewardParams:(MAReward * _Nonnull) _reward {
    NSDictionary * params = @{
        @"label": _reward.label,
        @"amount": @(_reward.amount)
    };

    return params;
}

- (void) log:(NSString * _Nonnull) _method {
    IOS_LOGGER_INFO(@"applovin", @"[%@] %@: adUnitId: %@ request: %ld"
        , self.m_adFormat.label
        , _method
        , self.m_adUnitId
        , self.m_requestId
    );
}


- (void) log:(NSString * _Nonnull) _method withParams:(NSDictionary * _Nonnull) _params {
    IOS_LOGGER_INFO(@"applovin", @"[%@] %@: adUnitId: %@ request: %ld %@"
        , self.m_adFormat.label
        , _method
        , self.m_adUnitId
        , self.m_requestId
        , [NSString stringWithFormat:@"%@", _params]
    );
}

- (void) log:(NSString * _Nonnull) _method withMAAd:(MAAd *) _ad {
    IOS_LOGGER_INFO(@"applovin", @"[%@] %@: adUnitId: %@ request: %ld ad: %@"
        , self.m_adFormat.label
        , _method
        , self.m_adUnitId
        , self.m_requestId
        , [NSString stringWithFormat:@"%@", [self getMAAdParams:_ad]]
    );
}

- (void) log:(NSString * _Nonnull) _method withMAAd:(MAAd * _Nonnull) _ad withMAError:(MAError * _Nonnull) _error {
    IOS_LOGGER_INFO(@"applovin", @"[%@] %@: adUnitId: %@ request: %ld ad: %@ with error: %@"
        , _ad.format.label
        , _method
        , _ad.adUnitIdentifier
        , self.m_requestId
        , [NSString stringWithFormat:@"%@", [self getMAAdParams:_ad]]
        , [NSString stringWithFormat:@"%@", [self getMAErrorParams:_error]]
    );
}

- (void) log:(NSString * _Nonnull) _method withMAError:(MAError * _Nonnull) _error {
    IOS_LOGGER_INFO(@"applovin", @"[%@] %@: adUnitId: %@ request: %ld with error: %@"
        , self.m_adFormat.label
        , _method
        , self.m_adUnitId
        , self.m_requestId
        , [NSString stringWithFormat:@"%@", [self getMAErrorParams:_error]]
    );
}

- (void) log:(NSString * _Nonnull) _method withMAAd:(MAAd * _Nonnull) _ad withMAReward:(MAReward * _Nonnull) _reward {
    IOS_LOGGER_INFO(@"applovin", @"[%@] %@: adUnitId: %@ request: %ld with reward lable: %@ amount: %ld"
        , _ad.format.label
        , _method
        , _ad.adUnitIdentifier
        , self.m_requestId
        , _reward.label
        , _reward.amount
    );
}

- (void) loadAd {
    //Empty

    [AppleDetail raisePureVirtualMethodException:[self class] selector:_cmd];
}

- (void) retryLoadAd {
    self.m_requestAttempt++;

    NSTimeInterval seconds = pow(2, MIN(6, self.m_requestAttempt));

    __weak iOSAppLovinBaseDelegate * weakSelf = self;

    [AppleDetail addMainQueueOperation:^{
        [weakSelf loadAd];
    } afterSeconds:seconds];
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

- (void) eventRevenue:(MAAd * _Nonnull) _ad {
    iOSAdRevenueParam * revenue = [[iOSAdRevenueParam alloc] init];

    revenue.REVENUE_PLATFORM = @"AppLovin";
    revenue.REVENUE_COUNTRY_CODE = [ALSdk shared].configuration.countryCode;
    revenue.REVENUE_PLACEMENT = _ad.placement;
    revenue.REVENUE_NETWORK_PLACEMENT = _ad.networkPlacement;
    revenue.REVENUE_SOURCE = _ad.networkName;
    revenue.REVENUE_FORMAT = _ad.format.label;
    revenue.REVENUE_UNIT = _ad.adUnitIdentifier;
    revenue.REVENUE_CURRENCY = @"USD";
    revenue.REVENUE_VALUE = [NSNumber numberWithDouble:_ad.revenue];

    [iOSDetail adRevenue:revenue];
}

- (void) setAdFreeze:(BOOL)_freeze {
    [self.m_advertisement setAdFreeze:self.m_adUnitId freeze:_freeze];
}

@end
