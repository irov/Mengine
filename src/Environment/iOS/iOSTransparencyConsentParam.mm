#import "iOSTransparencyConsentParam.h"

static NSInteger const TCF_PURPOSE_COUNT = 11;

@implementation iOSTransparencyConsentParam {
    iOSTransparencyConsentState m_consentState;
    NSString * m_consentModeValues;
    iOSConsentFlowUserGeography m_userGeography;
}

+ (NSString *)readConsentString:(NSUserDefaults *)_defaults key:(NSString *)_key {
    id value = [_defaults objectForKey:_key];

    if ([value isKindOfClass:NSString.class] == NO) {
        return @"";
    }

    return value;
}

+ (NSInteger)readConsentInteger:(NSUserDefaults *)_defaults key:(NSString *)_key {
    id value = [_defaults objectForKey:_key];

    if (value == nil) {
        return 0;
    }

    if ([value isKindOfClass:NSNumber.class] == NO) {
        return -1;
    }

    NSInteger number = [value integerValue];

    return number;
}

+ (NSString *)readConsentDigits:(NSUserDefaults *)_defaults key:(NSString *)_key digits:(NSString *)_digits {
    NSString * value = [iOSTransparencyConsentParam readConsentString:_defaults key:_key];
    NSCharacterSet * valid = [NSCharacterSet characterSetWithCharactersInString:_digits];
    NSCharacterSet * invalid = [valid invertedSet];
    NSRange range = [value rangeOfCharacterFromSet:invalid];

    if (range.location != NSNotFound) {
        return @"";
    }

    return value;
}

- (instancetype _Nonnull)initWithState:(iOSTransparencyConsentState)_state previousGeography:(iOSConsentFlowUserGeography)_previous {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    m_consentState = _state;

    NSUserDefaults * defaults = NSUserDefaults.standardUserDefaults;

    if ([defaults objectForKey:@"UMP_consentModeValues"] != nil) {
        NSString * values = [iOSTransparencyConsentParam readConsentDigits:defaults key:@"UMP_consentModeValues" digits:@"01234"];

        // An invalid signal is unresolved even when the provider does not require a form.
        m_consentModeValues = values.length == 4 ? values : @"0000";
    }

    _TRANSPARENCYCONSENT_CMPSDKID = [iOSTransparencyConsentParam readConsentInteger:defaults key:@"IABTCF_CmpSdkID"];
    _TRANSPARENCYCONSENT_CMPSDKVERSION = [iOSTransparencyConsentParam readConsentInteger:defaults key:@"IABTCF_CmpSdkVersion"];
    _TRANSPARENCYCONSENT_POLICYVERSION = [iOSTransparencyConsentParam readConsentInteger:defaults key:@"IABTCF_PolicyVersion"];
    _TRANSPARENCYCONSENT_GDPRAPPLIES = [iOSTransparencyConsentParam readConsentInteger:defaults key:@"IABTCF_gdprApplies"];
    _TRANSPARENCYCONSENT_PUBLISHERCC = [defaults stringForKey:@"IABTCF_PublisherCC"] ?: @"AA";
    _TRANSPARENCYCONSENT_PURPOSEONETREATMENT = [iOSTransparencyConsentParam readConsentInteger:defaults key:@"IABTCF_PurposeOneTreatment"];
    _TRANSPARENCYCONSENT_USENONSTANDARDSTACKS = [iOSTransparencyConsentParam readConsentInteger:defaults key:@"IABTCF_UseNonStandardStacks"];
    _TRANSPARENCYCONSENT_TCSTRING = [iOSTransparencyConsentParam readConsentString:defaults key:@"IABTCF_TCString"];
    _TRANSPARENCYCONSENT_VENDORCONSENTS = [defaults stringForKey:@"IABTCF_VendorConsents"] ?: @"";
    _TRANSPARENCYCONSENT_VENDORLEGITIMATEINTERESTS = [defaults stringForKey:@"IABTCF_VendorLegitimateInterests"] ?: @"";
    _TRANSPARENCYCONSENT_PURPOSECONSENTS = [iOSTransparencyConsentParam readConsentDigits:defaults key:@"IABTCF_PurposeConsents" digits:@"01"];
    _TRANSPARENCYCONSENT_PURPOSELEGITIMATEINTERESTS = [defaults stringForKey:@"IABTCF_PurposeLegitimateInterests"] ?: @"";
    _TRANSPARENCYCONSENT_SPECIALFEATURESOPTINS = [defaults stringForKey:@"IABTCF_SpecialFeaturesOptins"] ?: @"";
    _TRANSPARENCYCONSENT_PUBLISHERRESTRICTIONS = [defaults stringForKey:@"IABTCF_PublisherRestrictions"] ?: @"";
    _TRANSPARENCYCONSENT_PUBLISHERCONSENTS = [iOSTransparencyConsentParam readConsentDigits:defaults key:@"IABTCF_PublisherConsent" digits:@"01"];
    _TRANSPARENCYCONSENT_PUBLISHERLEGITIMATEINTERESTS = [defaults stringForKey:@"IABTCF_PublisherLegitimateInterests"] ?: @"";
    _TRANSPARENCYCONSENT_PUBLISHERCUSTOMPURPOSESCONSENTS = [defaults stringForKey:@"IABTCF_PublisherCustomPurposesConsents"] ?: @"";
    _TRANSPARENCYCONSENT_PUBLISHERCUSTOMPURPOSESLEGITIMATEINTERESTS = [defaults stringForKey:@"IABTCF_PublisherCustomPurposesLegitimateInterests"] ?: @"";

    if (_state == iOSTransparencyConsentStateNotRequired) {
        m_userGeography = iOSConsentFlowUserGeographyOther;
    } else if (_state == iOSTransparencyConsentStateObtained) {
        if (_TRANSPARENCYCONSENT_GDPRAPPLIES == 1) {
            m_userGeography = iOSConsentFlowUserGeographyGDPR;
        } else if (_TRANSPARENCYCONSENT_TCSTRING.length != 0) {
            m_userGeography = iOSConsentFlowUserGeographyGDPR;
        } else {
            m_userGeography = iOSConsentFlowUserGeographyOther;
        }
    } else {
        m_userGeography = _previous;
    }

    return self;
}

+ (iOSTransparencyConsentState)getTCFConsentState {
    NSUserDefaults * defaults = NSUserDefaults.standardUserDefaults;
    NSString * tcString = [iOSTransparencyConsentParam readConsentString:defaults key:@"IABTCF_TCString"];
    NSString * purposes = [iOSTransparencyConsentParam readConsentDigits:defaults key:@"IABTCF_PurposeConsents" digits:@"01"];

    if (tcString.length == 0) {
        return iOSTransparencyConsentStatePending;
    }

    if (purposes.length == 0) {
        return iOSTransparencyConsentStatePending;
    }

    return iOSTransparencyConsentStateObtained;
}

- (iOSTransparencyConsentState)getConsentState {
    return m_consentState;
}

- (iOSConsentFlowUserGeography)getConsentFlowUserGeography {
    return m_userGeography;
}

- (BOOL)isPending {
    if (m_consentState == iOSTransparencyConsentStateAdsOnly) {
        return YES;
    }

    return m_consentState == iOSTransparencyConsentStatePending;
}

- (BOOL)canRequestAds {
    return m_consentState != iOSTransparencyConsentStatePending;
}

- (BOOL)isEEA {
    if (m_userGeography == iOSConsentFlowUserGeographyGDPR) {
        return YES;
    }

    if (m_consentState == iOSTransparencyConsentStateNotRequired) {
        return NO;
    }

    if (self.TRANSPARENCYCONSENT_GDPRAPPLIES != 0) {
        return YES;
    }

    if (self.TRANSPARENCYCONSENT_TCSTRING.length == 0) {
        return NO;
    }

    if (m_consentState == iOSTransparencyConsentStateNoProvider) {
        if (m_userGeography == iOSConsentFlowUserGeographyOther) {
            return NO;
        }
    }

    return YES;
}

- (BOOL)getPurposeConsentArgument:(NSInteger)_index {
    if (_index < 0 || _index >= TCF_PURPOSE_COUNT) {
        return NO;
    }

    if ([self isPending] == YES) {
        return NO;
    }

    if ([self isEEA] == NO) {
        return YES;
    }

    if (m_consentState != iOSTransparencyConsentStateObtained) {
        return NO;
    }

    if (self.TRANSPARENCYCONSENT_TCSTRING.length == 0) {
        return NO;
    }

    if (self.TRANSPARENCYCONSENT_PURPOSECONSENTS.length <= (NSUInteger)_index) {
        return NO;
    }

    if ([self.TRANSPARENCYCONSENT_PURPOSECONSENTS characterAtIndex:_index] != '1') {
        return NO;
    }

    return YES;
}

- (unichar)getConsentModeValue:(iOSConsentPurpose)_purpose {
    if ([self isPending] == YES) {
        return '0';
    }

    // An absent key is equivalent to Consent Mode being unconfigured for each purpose.
    unichar value = m_consentModeValues.length == 0 ? '4' : [m_consentModeValues characterAtIndex:_purpose];

    if ([self isEEA] == NO) {
        if (value == '3' || value == '4') {
            return '1';
        }

        return value;
    }

    if (m_consentState != iOSTransparencyConsentStateObtained) {
        return '0';
    }

    return value;
}

- (iOSConsentDecision)getConsentDecision:(iOSConsentPurpose)_purpose {
    unichar value = [self getConsentModeValue:_purpose];

    if (value == '1') {
        return iOSConsentDecisionGranted;
    }

    if (value == '2') {
        return iOSConsentDecisionDenied;
    }

    // Only advertising purposes have a TCF fallback.
    if (value != '4' || _purpose == iOSConsentPurposeAnalyticsStorage) {
        return iOSConsentDecisionUnknown;
    }

    if (self.TRANSPARENCYCONSENT_TCSTRING.length == 0) {
        return iOSConsentDecisionUnknown;
    }

    NSInteger deviceStorageIndex = 0;
    NSInteger adProfileIndex = 2;
    NSInteger personalizedAdsIndex = 3;
    NSInteger adMeasurementIndex = 6;

    switch (_purpose) {
        case iOSConsentPurposeAdStorage:
            if (self.TRANSPARENCYCONSENT_PURPOSECONSENTS.length <= (NSUInteger)deviceStorageIndex) {
                return iOSConsentDecisionUnknown;
            }

            if ([self getPurposeConsentArgument:deviceStorageIndex] == NO) {
                return iOSConsentDecisionDenied;
            }

            return iOSConsentDecisionGranted;
        case iOSConsentPurposeAdUserData: {
            if (self.TRANSPARENCYCONSENT_PURPOSECONSENTS.length <= (NSUInteger)adMeasurementIndex) {
                return iOSConsentDecisionUnknown;
            }

            if ([self getPurposeConsentArgument:deviceStorageIndex] == NO || [self getPurposeConsentArgument:adMeasurementIndex] == NO) {
                return iOSConsentDecisionDenied;
            }

            iOSConsentDecision storage = [self getConsentDecision:iOSConsentPurposeAdStorage];

            return storage;
        }
        case iOSConsentPurposeAdPersonalization:
            if (self.TRANSPARENCYCONSENT_PURPOSECONSENTS.length <= (NSUInteger)personalizedAdsIndex) {
                return iOSConsentDecisionUnknown;
            }

            if ([self getPurposeConsentArgument:adProfileIndex] == NO || [self getPurposeConsentArgument:personalizedAdsIndex] == NO) {
                return iOSConsentDecisionDenied;
            }

            return iOSConsentDecisionGranted;
        default:
            return iOSConsentDecisionUnknown;
    }
}

- (BOOL)getConsentAdStorage {
    if ([self getConsentDecision:iOSConsentPurposeAdStorage] != iOSConsentDecisionGranted) {
        return NO;
    }

    return YES;
}

- (BOOL)getConsentAnalyticsStorage {
    if ([self getConsentDecision:iOSConsentPurposeAnalyticsStorage] != iOSConsentDecisionGranted) {
        return NO;
    }

    return YES;
}

- (BOOL)getConsentDiagnostics {
    unichar value = [self getConsentModeValue:iOSConsentPurposeAnalyticsStorage];

    if (value != '4') {
        return value == '1';
    }

    if ([self hasAnalyticsPurposes] == NO) {
        return NO;
    }

    return YES;
}

- (BOOL)getConsentAnalyticsWithTCF {
    unichar value = [self getConsentModeValue:iOSConsentPurposeAnalyticsStorage];

    if (value != '1' && value != '4') {
        return NO;
    }

    if ([self hasAnalyticsPurposes] == NO) {
        return NO;
    }

    return YES;
}

- (BOOL)hasAnalyticsPurposes {
    NSInteger deviceStorageIndex = 0;
    NSInteger productImprovementIndex = 9;

    if ([self getPurposeConsentArgument:deviceStorageIndex] == NO) {
        return NO;
    }

    if ([self getPurposeConsentArgument:productImprovementIndex] == NO) {
        return NO;
    }

    return YES;
}

- (BOOL)getConsentAdPersonalization {
    if ([self getConsentDecision:iOSConsentPurposeAdPersonalization] != iOSConsentDecisionGranted) {
        return NO;
    }

    return YES;
}

- (BOOL)getConsentAdUserData {
    if ([self getConsentDecision:iOSConsentPurposeAdUserData] != iOSConsentDecisionGranted) {
        return NO;
    }

    return YES;
}

- (BOOL)getConsentAttribution {
    if ([self getConsentAdStorage] == NO) {
        return NO;
    }

    unichar value = [self getConsentModeValue:iOSConsentPurposeAdUserData];

    if (value != '1' && value != '4') {
        return NO;
    }

    NSInteger deviceStorageIndex = 0;
    NSInteger adMeasurementIndex = 6;

    if ([self getPurposeConsentArgument:deviceStorageIndex] == NO) {
        return NO;
    }

    if ([self getPurposeConsentArgument:adMeasurementIndex] == NO) {
        return NO;
    }

    return YES;
}

@end
