package org.Mengine.Base;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.Size;

public interface MengineListenerAttribution extends MengineServiceInterface {
    void onMengineAttribution(@NonNull MengineApplication _application, @NonNull @Size(min = 1, max = 22) String _name, @Nullable Object _value);
}
