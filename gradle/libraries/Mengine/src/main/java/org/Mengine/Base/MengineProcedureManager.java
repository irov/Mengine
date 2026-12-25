package org.Mengine.Base;

import androidx.annotation.NonNull;

public final class MengineProcedureManager {
    public static boolean execute(@NonNull MengineActivity _activity, @NonNull String _id, Object... _args) throws IllegalArgumentException {
        MengineFactorable factorable = MengineFactoryManager.build(_id, _args);

        if (factorable instanceof MengineProcedureInterface procedure) {
            boolean result = procedure.execute(_activity);

            return result;
        }

        throw new IllegalArgumentException(String.format("procedure factorable %s is not instance of MengineProcedureInterface", _id));
    }
}