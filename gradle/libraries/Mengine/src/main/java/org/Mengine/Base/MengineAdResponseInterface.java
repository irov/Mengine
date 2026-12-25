package org.Mengine.Base;

import androidx.annotation.NonNull;

public interface MengineAdResponseInterface {
    void onAdShowSuccess(@NonNull MengineAdMediation _mediation, @NonNull MengineAdFormat _format, @NonNull String _placement);
    void onAdShowFailed(@NonNull MengineAdMediation _mediation, @NonNull MengineAdFormat _format, @NonNull String _placement, int _errorCode);
    void onAdRevenuePaid(@NonNull MengineAdMediation _mediation, @NonNull MengineAdFormat _format, @NonNull String _placement, double _revenue);
    void onAdUserRewarded(@NonNull MengineAdMediation _mediation, @NonNull MengineAdFormat _format, @NonNull String _placement, String _label, int _amount);
}