package org.Mengine.Plugin.GooglePlayBilling;

import androidx.annotation.NonNull;

import org.Mengine.Base.MengineOperation;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

final class MengineGooglePlayBillingPurchaseProcessing extends MengineOperation<Boolean> {
    private final Runnable m_release;
    private final List<Consumer<Boolean>> m_completions = new ArrayList<>();

    MengineGooglePlayBillingPurchaseProcessing(@NonNull String _token, @NonNull Runnable _release) {
        super("purchase %s", _token);

        m_release = _release;
    }

    void addCompletion(@NonNull Consumer<Boolean> _completion) {
        m_completions.add(_completion);
    }

    @Override
    protected void onComplete(Boolean _successful) {
        m_release.run();

        for (Consumer<Boolean> completion : m_completions) {
            completion.accept(_successful);
        }
    }
}
