package org.Mengine.Base;

import androidx.annotation.NonNull;

import java.util.List;
import java.util.Set;

public interface MengineListenerInAppPurchase extends MengineServiceInterface {
    default void onMengineSetInAppProducts(@NonNull MengineApplication _application, @NonNull List<MengineParamInAppProduct> _products) {
        //Empty
    }

    default void onMenginePurchaseInAppProduct(@NonNull MengineApplication _application, @NonNull MengineParamInAppPurchase _purchase) {
        //Empty
    }

    default void onMengineOwnedInAppProducts(@NonNull MengineApplication _application, @NonNull Set<String> _products) {
        //Empty
    }
}