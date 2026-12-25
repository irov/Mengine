package org.Mengine.Base;

import androidx.annotation.NonNull;

import java.util.List;
import java.util.Set;

public class MengineFragmentInAppPurchase extends MengineFragment<MengineListenerInAppPurchase> {
    public static MengineFragmentInAppPurchase INSTANCE = null;

    private static final String PREFERENCE_PURCHASE_OWNED_PRODUCTS = "mengine.billing.purchase.owned.products";

    MengineFragmentInAppPurchase() {
        super(MengineListenerInAppPurchase.class);

        INSTANCE = this;
    }

    public void setInAppProducts(@NonNull List<MengineParamInAppProduct> _products) {
        this.propagate(MengineListenerInAppPurchase::onMengineSetInAppProducts, _products);
    }

    public void purchaseInAppProduct(@NonNull MengineParamInAppPurchase _purchase) {
        long purchase_timestamp = MengineUtils.getTimestamp();

        MengineStatistic.increaseInteger("purchase.count", 1);
        MengineStatistic.setInteger("purchase.timestamp", purchase_timestamp);

        this.propagate(MengineListenerInAppPurchase::onMenginePurchaseInAppProduct, _purchase);
    }

    public boolean isOwnedInAppProduct(@NonNull String _product) {
        Set<String> ownedProducts = MenginePreferences.getPreferenceStrings(PREFERENCE_PURCHASE_OWNED_PRODUCTS, null);

        if (ownedProducts == null) {
            return false;
        }

        if (ownedProducts.isEmpty() == true) {
            return false;
        }

        return ownedProducts.contains(_product);
    }

    public void ownedInAppProducts(@NonNull Set<String> _products) {
        MenginePreferences.setPreferenceStrings(PREFERENCE_PURCHASE_OWNED_PRODUCTS, _products);

        this.propagate(MengineListenerInAppPurchase::onMengineOwnedInAppProducts, _products);
    }
}
