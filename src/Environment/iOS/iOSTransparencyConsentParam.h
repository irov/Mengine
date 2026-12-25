#pragma once

#import "Environment/iOS/iOSConsentFlowUserGeography.h"

typedef NS_ENUM(NSInteger, iOSTransparencyConsentState) {
    iOSTransparencyConsentStatePending,
    iOSTransparencyConsentStateNotRequired,
    iOSTransparencyConsentStateObtained,
    iOSTransparencyConsentStateNoProvider,
    iOSTransparencyConsentStateAdsOnly
};

typedef NS_ENUM(NSUInteger, iOSConsentPurpose) {
    iOSConsentPurposeAdStorage = 0,
    iOSConsentPurposeAdUserData = 1,
    iOSConsentPurposeAdPersonalization = 2,
    iOSConsentPurposeAnalyticsStorage = 3
};

typedef NS_ENUM(NSInteger, iOSConsentDecision) {
    iOSConsentDecisionUnknown,
    iOSConsentDecisionGranted,
    iOSConsentDecisionDenied
};

@interface iOSTransparencyConsentParam : NSObject

- (instancetype _Nonnull)init NS_UNAVAILABLE;
+ (instancetype _Nonnull)new NS_UNAVAILABLE;
- (instancetype _Nonnull)initWithState:(iOSTransparencyConsentState)_state previousGeography:(iOSConsentFlowUserGeography)_previous;

+ (iOSTransparencyConsentState)getTCFConsentState;
- (iOSTransparencyConsentState)getConsentState;
- (iOSConsentFlowUserGeography)getConsentFlowUserGeography;
- (BOOL)isPending;
- (BOOL)canRequestAds;
- (BOOL)getPurposeConsentArgument:(NSInteger)_index;
- (BOOL)isEEA;
- (iOSConsentDecision)getConsentDecision:(iOSConsentPurpose)_purpose;
- (BOOL)getConsentAdStorage;
- (BOOL)getConsentAnalyticsStorage;
- (BOOL)getConsentDiagnostics;
- (BOOL)getConsentAnalyticsWithTCF;
- (BOOL)getConsentAdPersonalization;
- (BOOL)getConsentAdUserData;
- (BOOL)getConsentAttribution;

@property (nonatomic, readonly) NSInteger TRANSPARENCYCONSENT_CMPSDKID;
@property (nonatomic, readonly) NSInteger TRANSPARENCYCONSENT_CMPSDKVERSION;
@property (nonatomic, readonly) NSInteger TRANSPARENCYCONSENT_POLICYVERSION;
@property (nonatomic, readonly) NSInteger TRANSPARENCYCONSENT_GDPRAPPLIES;
@property (nonatomic, readonly) NSString * _Nonnull TRANSPARENCYCONSENT_PUBLISHERCC;
@property (nonatomic, readonly) NSInteger TRANSPARENCYCONSENT_PURPOSEONETREATMENT;
@property (nonatomic, readonly) NSInteger TRANSPARENCYCONSENT_USENONSTANDARDSTACKS;
@property (nonatomic, readonly) NSString * _Nonnull TRANSPARENCYCONSENT_TCSTRING;
@property (nonatomic, readonly) NSString * _Nonnull TRANSPARENCYCONSENT_VENDORCONSENTS;
@property (nonatomic, readonly) NSString * _Nonnull TRANSPARENCYCONSENT_VENDORLEGITIMATEINTERESTS;
@property (nonatomic, readonly) NSString * _Nonnull TRANSPARENCYCONSENT_PURPOSECONSENTS;
@property (nonatomic, readonly) NSString * _Nonnull TRANSPARENCYCONSENT_PURPOSELEGITIMATEINTERESTS;
@property (nonatomic, readonly) NSString * _Nonnull TRANSPARENCYCONSENT_SPECIALFEATURESOPTINS;
@property (nonatomic, readonly) NSString * _Nonnull TRANSPARENCYCONSENT_PUBLISHERRESTRICTIONS;
@property (nonatomic, readonly) NSString * _Nonnull TRANSPARENCYCONSENT_PUBLISHERCONSENTS;
@property (nonatomic, readonly) NSString * _Nonnull TRANSPARENCYCONSENT_PUBLISHERLEGITIMATEINTERESTS;
@property (nonatomic, readonly) NSString * _Nonnull TRANSPARENCYCONSENT_PUBLISHERCUSTOMPURPOSESCONSENTS;
@property (nonatomic, readonly) NSString * _Nonnull TRANSPARENCYCONSENT_PUBLISHERCUSTOMPURPOSESLEGITIMATEINTERESTS;

@end
