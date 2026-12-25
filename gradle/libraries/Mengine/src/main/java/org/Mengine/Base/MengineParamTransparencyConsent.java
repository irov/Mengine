package org.Mengine.Base;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceManager;

import java.util.List;
import java.util.Map;

public final class MengineParamTransparencyConsent {
    public enum EConsentState {
        PENDING,
        NOT_REQUIRED,
        OBTAINED,
        NO_PROVIDER,
        ADS_ONLY
    }

    public enum EConsentPurpose {
        AD_STORAGE(0),
        AD_USER_DATA(1),
        AD_PERSONALIZATION(2),
        ANALYTICS_STORAGE(3);

        private final int m_index;

        EConsentPurpose(int _index) {
            m_index = _index;
        }
    }

    public enum EConsentDecision {
        UNKNOWN,
        GRANTED,
        DENIED
    }

    private static final int TCF_PURPOSE_COUNT = 11;

    private final EConsentState m_consentState;
    private final String m_consentModeValues;
    private final MengineConsentFlowUserGeography m_userGeography;

    //  Purposes
    // 1 - Store and/or access information on a device
    // 2 - Select basic ads
    // 3 - Create a personalised ads profile
    // 4 - Select personalised ads
    // 5 - Create a personalised content profile
    // 6 - Select personalised content
    // 7 - Measure ad performance
    // 8 - Measure content performance
    // 9 - Apply market research to generate audience insights
    // 10 - Develop and improve products

    //  Special Purposes
    // 1 - Ensure security, prevent fraud, and debug
    // 2 - Technically deliver ads or content

    //  Features
    // 1 - Match and combine offline data sources
    // 2 - Link different devices
    // 3 - Receive and use automatically-sent device characteristics for identification

    // IABUSPrivacy_String format (version 1):
    // Format: <Version><ExplicitNotice><OptOutSale><LSPA>
    // Example: "1YNY"
    //
    // charAt(0) — Version:
    //   Always '1' for the current version of the US Privacy string format.
    //
    // charAt(1) — Explicit Notice:
    //   'Y' — User was given explicit notice about data collection and sale.
    //   'N' — User was not given notice.
    //   '-' — Not applicable or unknown.
    //
    // charAt(2) — OptOutSale:
    //   'Y' — User has opted out of the sale of personal data ("Do Not Sell").
    //   'N' — User has not opted out (sale is allowed).
    //   '-' — Not applicable or unknown.
    //
    // charAt(3) — LSPA (Limited Service Provider Agreement):
    //   'Y' — The publisher is covered under the LSPA for this transaction.
    //   'N' — Not covered.
    //   '-' — Not applicable or unknown.

    public final int TRANSPARENCYCONSENT_CMPSDKID;
    public final int TRANSPARENCYCONSENT_CMPSDKVERSION;
    public final int TRANSPARENCYCONSENT_POLICYVERSION;
    public final int TRANSPARENCYCONSENT_GDPRAPPLIES;
    public final String TRANSPARENCYCONSENT_PUBLISHERCC;
    public final int TRANSPARENCYCONSENT_PURPOSEONETREATMENT;
    public final int TRANSPARENCYCONSENT_USENONSTANDARDSTACKS;
    public final String TRANSPARENCYCONSENT_TCSTRING;
    public final String TRANSPARENCYCONSENT_VENDORCONSENTS;
    public final String TRANSPARENCYCONSENT_VENDORLEGITIMATEINTERESTS;
    public final String TRANSPARENCYCONSENT_PURPOSECONSENTS;
    public final String TRANSPARENCYCONSENT_PURPOSELEGITIMATEINTERESTS;
    public final String TRANSPARENCYCONSENT_SPECIALFEATURESOPTINS;
    public final String TRANSPARENCYCONSENT_PUBLISHERRESTRICTIONS;
    public final String TRANSPARENCYCONSENT_PUBLISHERCONSENTS;
    public final String TRANSPARENCYCONSENT_PUBLISHERLEGITIMATEINTERESTS;
    public final String TRANSPARENCYCONSENT_PUBLISHERCUSTOMPURPOSESCONSENTS;
    public final String TRANSPARENCYCONSENT_PUBLISHERCUSTOMPURPOSESLEGITIMATEINTERESTS;

    public final String TRANSPARENCYCONSENT_USPRIVACYSTRING;

    private static String readConsentString(@NonNull Map<String, ?> _preferences, @NonNull String _key) {
        Object value = _preferences.get(_key);

        return value instanceof String text ? text : "";
    }

    private static int readConsentInteger(@NonNull Map<String, ?> _preferences, @NonNull String _key) {
        Object value = _preferences.get(_key);

        if (value == null) {
            return 0;
        }

        // A malformed region must not be treated as an explicit non-GDPR result.
        return value instanceof Integer number ? number : -1;
    }

    MengineParamTransparencyConsent(@NonNull Context _context, @NonNull EConsentState _state, @NonNull MengineConsentFlowUserGeography _previous) {
        m_consentState = _state;

        SharedPreferences defaults = PreferenceManager.getDefaultSharedPreferences(_context);
        Map<String, ?> preferences = defaults.getAll();

        Object publisherCC = preferences.get("IABTCF_PublisherCC");
        String purposes = MengineParamTransparencyConsent.readConsentString(preferences, "IABTCF_PurposeConsents");
        String values = MengineParamTransparencyConsent.readConsentString(preferences, "UMP_consentModeValues");

        if (preferences.containsKey("UMP_consentModeValues") == false) {
            m_consentModeValues = "";
        } else {
            // An invalid signal is unresolved even when the provider does not require a form.
            m_consentModeValues = values.matches("[0-4]{4}") ? values : "0000";
        }

        TRANSPARENCYCONSENT_CMPSDKID = MengineParamTransparencyConsent.readConsentInteger(preferences, "IABTCF_CmpSdkID");
        TRANSPARENCYCONSENT_CMPSDKVERSION = MengineParamTransparencyConsent.readConsentInteger(preferences, "IABTCF_CmpSdkVersion");
        TRANSPARENCYCONSENT_POLICYVERSION = MengineParamTransparencyConsent.readConsentInteger(preferences, "IABTCF_PolicyVersion");
        TRANSPARENCYCONSENT_GDPRAPPLIES = MengineParamTransparencyConsent.readConsentInteger(preferences, "IABTCF_gdprApplies");
        TRANSPARENCYCONSENT_PUBLISHERCC = publisherCC instanceof String code ? code : "AA";
        TRANSPARENCYCONSENT_PURPOSEONETREATMENT = MengineParamTransparencyConsent.readConsentInteger(preferences, "IABTCF_PurposeOneTreatment");
        TRANSPARENCYCONSENT_USENONSTANDARDSTACKS = MengineParamTransparencyConsent.readConsentInteger(preferences, "IABTCF_UseNonStandardStacks");
        TRANSPARENCYCONSENT_TCSTRING = MengineParamTransparencyConsent.readConsentString(preferences, "IABTCF_TCString");
        TRANSPARENCYCONSENT_VENDORCONSENTS = MengineParamTransparencyConsent.readConsentString(preferences, "IABTCF_VendorConsents");
        TRANSPARENCYCONSENT_VENDORLEGITIMATEINTERESTS = MengineParamTransparencyConsent.readConsentString(preferences, "IABTCF_VendorLegitimateInterests");
        TRANSPARENCYCONSENT_PURPOSECONSENTS = purposes.matches("[01]+") ? purposes : "";
        TRANSPARENCYCONSENT_PURPOSELEGITIMATEINTERESTS = MengineParamTransparencyConsent.readConsentString(preferences, "IABTCF_PurposeLegitimateInterests");
        TRANSPARENCYCONSENT_SPECIALFEATURESOPTINS = MengineParamTransparencyConsent.readConsentString(preferences, "IABTCF_SpecialFeaturesOptins");
        TRANSPARENCYCONSENT_PUBLISHERRESTRICTIONS = MengineParamTransparencyConsent.readConsentString(preferences, "IABTCF_PublisherRestrictions");
        TRANSPARENCYCONSENT_PUBLISHERCONSENTS = MengineParamTransparencyConsent.readConsentString(preferences, "IABTCF_PublisherConsent");
        TRANSPARENCYCONSENT_PUBLISHERLEGITIMATEINTERESTS = MengineParamTransparencyConsent.readConsentString(preferences, "IABTCF_PublisherLegitimateInterests");
        TRANSPARENCYCONSENT_PUBLISHERCUSTOMPURPOSESCONSENTS = MengineParamTransparencyConsent.readConsentString(preferences, "IABTCF_PublisherCustomPurposesConsents");
        TRANSPARENCYCONSENT_PUBLISHERCUSTOMPURPOSESLEGITIMATEINTERESTS = MengineParamTransparencyConsent.readConsentString(preferences, "IABTCF_PublisherCustomPurposesLegitimateInterests");

        TRANSPARENCYCONSENT_USPRIVACYSTRING = MengineParamTransparencyConsent.readConsentString(preferences, "IABUSPrivacy_String");

        if (_state == EConsentState.NOT_REQUIRED) {
            m_userGeography = MengineConsentFlowUserGeography.MengineConsentFlowUserGeography_NonEEA;
        } else if (_state == EConsentState.OBTAINED) {
            if (TRANSPARENCYCONSENT_GDPRAPPLIES == 1) {
                m_userGeography = MengineConsentFlowUserGeography.MengineConsentFlowUserGeography_EEA;
            } else if (TRANSPARENCYCONSENT_TCSTRING.isEmpty() == false) {
                m_userGeography = MengineConsentFlowUserGeography.MengineConsentFlowUserGeography_EEA;
            } else {
                m_userGeography = MengineConsentFlowUserGeography.MengineConsentFlowUserGeography_NonEEA;
            }
        } else {
            m_userGeography = _previous;
        }
    }

    public static EConsentState getTCFConsentState(@NonNull Context _context) {
        SharedPreferences defaults = PreferenceManager.getDefaultSharedPreferences(_context);
        Map<String, ?> preferences = defaults.getAll();
        String tcString = MengineParamTransparencyConsent.readConsentString(preferences, "IABTCF_TCString");
        String purposes = MengineParamTransparencyConsent.readConsentString(preferences, "IABTCF_PurposeConsents");

        if (tcString.isEmpty() == true) {
            return EConsentState.PENDING;
        }

        if (purposes.matches("[01]+") == false) {
            return EConsentState.PENDING;
        }

        return EConsentState.OBTAINED;
    }

    public EConsentState getConsentState() {
        return m_consentState;
    }

    public MengineConsentFlowUserGeography getConsentFlowUserGeography() {
        return m_userGeography;
    }

    public boolean isPending() {
        if (m_consentState == EConsentState.ADS_ONLY) {
            return true;
        }

        return m_consentState == EConsentState.PENDING;
    }

    public boolean canRequestAds() {
        return m_consentState != EConsentState.PENDING;
    }

    public boolean isEEA() {
        if (m_userGeography == MengineConsentFlowUserGeography.MengineConsentFlowUserGeography_EEA) {
            return true;
        }

        if (m_consentState == EConsentState.NOT_REQUIRED) {
            return false;
        }

        if (TRANSPARENCYCONSENT_GDPRAPPLIES != 0) {
            return true;
        }

        if (TRANSPARENCYCONSENT_TCSTRING.isEmpty() == true) {
            return false;
        }

        if (m_consentState == EConsentState.NO_PROVIDER) {
            if (m_userGeography == MengineConsentFlowUserGeography.MengineConsentFlowUserGeography_NonEEA) {
                return false;
            }
        }

        return true;
    }

    public boolean isCCPADoNotSell() {
        if (TRANSPARENCYCONSENT_USPRIVACYSTRING.length() < 3) {
            return false;
        }

        return TRANSPARENCYCONSENT_USPRIVACYSTRING.charAt(2) == 'Y';
    }

    public boolean getPurposeConsentArgument(int _index) {
        if (_index < 0 || _index >= TCF_PURPOSE_COUNT) {
            return false;
        }

        if (this.isPending() == true) {
            return false;
        }

        if (this.isEEA() == false) {
            return true;
        }

        if (m_consentState != EConsentState.OBTAINED) {
            return false;
        }

        if (TRANSPARENCYCONSENT_TCSTRING.isEmpty() == true) {
            return false;
        }

        if (TRANSPARENCYCONSENT_PURPOSECONSENTS.length() <= _index) {
            return false;
        }

        if (TRANSPARENCYCONSENT_PURPOSECONSENTS.charAt(_index) != '1') {
            return false;
        }

        return true;
    }

    public boolean getPurposeConsentArguments(List<Integer> _arguments) {
        if (_arguments.isEmpty() == true) {
            return false;
        }

        for (Integer argument : _arguments) {
            if (this.getPurposeConsentArgument(argument) == false) {
                return false;
            }
        }

        return true;
    }

    private char getConsentModeValue(@NonNull EConsentPurpose _purpose) {
        if (this.isPending() == true) {
            return '0';
        }

        // An absent key is equivalent to Consent Mode being unconfigured for each purpose.
        char value = m_consentModeValues.isEmpty() ? '4' : m_consentModeValues.charAt(_purpose.m_index);

        if (this.isEEA() == false) {
            if (value == '3' || value == '4') {
                return '1';
            }

            return value;
        }

        if (m_consentState != EConsentState.OBTAINED) {
            return '0';
        }

        return value;
    }

    public EConsentDecision getConsentDecision(@NonNull EConsentPurpose _purpose) {
        char value = this.getConsentModeValue(_purpose);

        if (value == '1') {
            return EConsentDecision.GRANTED;
        }

        if (value == '2') {
            return EConsentDecision.DENIED;
        }

        // Only advertising purposes have a TCF fallback.
        if (value != '4' || _purpose == EConsentPurpose.ANALYTICS_STORAGE) {
            return EConsentDecision.UNKNOWN;
        }

        if (TRANSPARENCYCONSENT_TCSTRING.isEmpty() == true) {
            return EConsentDecision.UNKNOWN;
        }

        int deviceStorageIndex = 0;
        int adProfileIndex = 2;
        int personalizedAdsIndex = 3;
        int adMeasurementIndex = 6;

        switch (_purpose) {
            case AD_STORAGE:
                if (TRANSPARENCYCONSENT_PURPOSECONSENTS.length() <= deviceStorageIndex) {
                    return EConsentDecision.UNKNOWN;
                }

                if (this.getPurposeConsentArgument(deviceStorageIndex) == false) {
                    return EConsentDecision.DENIED;
                }

                return EConsentDecision.GRANTED;
            case AD_USER_DATA:
                if (TRANSPARENCYCONSENT_PURPOSECONSENTS.length() <= adMeasurementIndex) {
                    return EConsentDecision.UNKNOWN;
                }

                if (this.getPurposeConsentArgument(deviceStorageIndex) == false || this.getPurposeConsentArgument(adMeasurementIndex) == false) {
                    return EConsentDecision.DENIED;
                }

                EConsentDecision storage = this.getConsentDecision(EConsentPurpose.AD_STORAGE);

                return storage;
            case AD_PERSONALIZATION:
                if (TRANSPARENCYCONSENT_PURPOSECONSENTS.length() <= personalizedAdsIndex) {
                    return EConsentDecision.UNKNOWN;
                }

                if (this.getPurposeConsentArgument(adProfileIndex) == false || this.getPurposeConsentArgument(personalizedAdsIndex) == false) {
                    return EConsentDecision.DENIED;
                }

                return EConsentDecision.GRANTED;
            default:
                return EConsentDecision.UNKNOWN;
        }
    }

    public boolean getConsentAdStorage() {
        if (this.getConsentDecision(EConsentPurpose.AD_STORAGE) != EConsentDecision.GRANTED) {
            return false;
        }

        return true;
    }

    public boolean getConsentAnalyticsStorage() {
        if (this.getConsentDecision(EConsentPurpose.ANALYTICS_STORAGE) != EConsentDecision.GRANTED) {
            return false;
        }

        return true;
    }

    public boolean getConsentDiagnostics() {
        char value = this.getConsentModeValue(EConsentPurpose.ANALYTICS_STORAGE);

        if (value != '4') {
            return value == '1';
        }

        if (this.hasAnalyticsPurposes() == false) {
            return false;
        }

        return true;
    }

    public boolean getConsentAnalyticsWithTCF() {
        char value = this.getConsentModeValue(EConsentPurpose.ANALYTICS_STORAGE);

        if (value != '1' && value != '4') {
            return false;
        }

        if (this.hasAnalyticsPurposes() == false) {
            return false;
        }

        return true;
    }

    private boolean hasAnalyticsPurposes() {
        int deviceStorageIndex = 0;
        int productImprovementIndex = 9;

        if (this.getPurposeConsentArgument(deviceStorageIndex) == false) {
            return false;
        }

        if (this.getPurposeConsentArgument(productImprovementIndex) == false) {
            return false;
        }

        return true;
    }

    public boolean getConsentAdPersonalization() {
        if (this.getConsentDecision(EConsentPurpose.AD_PERSONALIZATION) != EConsentDecision.GRANTED) {
            return false;
        }

        return true;
    }

    public boolean getConsentAdUserData() {
        if (this.getConsentDecision(EConsentPurpose.AD_USER_DATA) != EConsentDecision.GRANTED) {
            return false;
        }

        return true;
    }

    public boolean getConsentAttribution() {
        if (this.getConsentAdStorage() == false) {
            return false;
        }

        char value = this.getConsentModeValue(EConsentPurpose.AD_USER_DATA);

        if (value != '1' && value != '4') {
            return false;
        }

        int deviceStorageIndex = 0;
        int adMeasurementIndex = 6;

        if (this.getPurposeConsentArgument(deviceStorageIndex) == false) {
            return false;
        }

        if (this.getPurposeConsentArgument(adMeasurementIndex) == false) {
            return false;
        }

        return true;
    }
}
