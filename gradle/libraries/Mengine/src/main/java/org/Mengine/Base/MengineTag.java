package org.Mengine.Base;

import androidx.annotation.NonNull;
import androidx.annotation.Size;

public final class MengineTag {
    private static final int MAX_LENGTH = 23;

    private final String value;

    private MengineTag(@NonNull @Size(min = 1L, max = MengineTag.MAX_LENGTH) String _value) {
        this.value = _value;
    }

    public static MengineTag of(@NonNull @Size(min = 1L, max = MengineTag.MAX_LENGTH) String _value) {
        return new MengineTag(_value);
    }

    @NonNull
    @Override
    public String toString() {
        return value;
    }

    @Override
    public boolean equals(Object _o) {
        if (this == _o) {
            return true;
        }

        if (_o instanceof MengineTag == false) {
            return false;
        }

        MengineTag tag = (MengineTag)_o;

        return value.equals(tag.value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }
}