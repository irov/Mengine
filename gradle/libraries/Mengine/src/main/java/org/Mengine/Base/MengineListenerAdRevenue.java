package org.Mengine.Base;

import androidx.annotation.NonNull;

public interface MengineListenerAdRevenue extends MengineServiceInterface {
    void onMengineAdRevenue(@NonNull MengineApplication _application, @NonNull MengineParamAdRevenue _revenue);
}