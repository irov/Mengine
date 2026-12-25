package org.Mengine.Plugin.GooglePlayBilling;

import androidx.annotation.NonNull;

import org.Mengine.Base.MengineOperation;

final class MengineGooglePlayBillingBuyInApp extends MengineOperation<Runnable> {
    private final String m_productId;

    MengineGooglePlayBillingBuyInApp(@NonNull String _productId) {
        super("buyInApp %s", _productId);

        m_productId = _productId;
    }

    @NonNull
    String getProductId() {
        return m_productId;
    }

    @Override
    protected void onComplete(@NonNull Runnable _completion) {
        _completion.run();
    }
}
