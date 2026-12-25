package org.Mengine.Plugin.GooglePlayBilling;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.billingclient.api.BillingClient;

import org.Mengine.Base.MengineOperation;

import java.util.Objects;

final class MengineGooglePlayBillingRestorePurchases extends MengineOperation<Runnable> {
    private final BillingClient m_client;
    private final String m_accountToken;

    MengineGooglePlayBillingRestorePurchases(@NonNull BillingClient _client, @Nullable String _accountToken) {
        super("restorePurchases");

        m_client = _client;
        m_accountToken = _accountToken;
    }

    @NonNull
    BillingClient getClient() {
        return m_client;
    }

    boolean isRequest(@NonNull BillingClient _client, @Nullable String _accountToken) {
        if (m_client != _client) {
            return false;
        }

        if (Objects.equals(m_accountToken, _accountToken) == false) {
            return false;
        }

        return true;
    }

    @Override
    protected void onComplete(@NonNull Runnable _completion) {
        _completion.run();
    }
}
