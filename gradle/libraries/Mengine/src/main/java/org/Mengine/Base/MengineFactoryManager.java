package org.Mengine.Base;

import androidx.annotation.NonNull;

import java.lang.reflect.Constructor;
import java.util.HashMap;
import java.util.Map;

public final class MengineFactoryManager {
    private record Entry(MengineFactory factory, Class<?>... types) {
    }

    private static final Map<String, Entry> m_factories = new HashMap<>();

    public static void registerFactory(@NonNull String _id, @NonNull MengineFactory _factory, Class<?> ... _types) {
        m_factories.put(_id, new Entry(_factory, _types));
    }

    public static void registerClazz(@NonNull String _id, @NonNull Class<? extends MengineFactorable> _clazz, Class<?> ... _types) {
        try {
            Constructor<? extends MengineFactorable> ctor =
                    _clazz.getDeclaredConstructor(_types);
            ctor.setAccessible(true);

            MengineFactory factory = _args -> {
                try {
                    return ctor.newInstance(_args);
                } catch (ReflectiveOperationException ex) {
                    throw new RuntimeException(String.format("factory %s failed to create instance of %s exception: %s", _id, _clazz.getName(), ex));
                }
            };

            MengineFactoryManager.registerFactory(_id, factory, _types);
        } catch (NoSuchMethodException ex) {
            throw new IllegalArgumentException(String.format("factory %s class %s does not have a constructor with the specified parameter types exception: %s", _id, _clazz.getName(), ex));
        }
    }

    public static MengineFactorable build(@NonNull String _id, Object... _args) throws IllegalArgumentException {
        Entry entry = m_factories.get(_id);

        if (entry == null) {
            throw new IllegalArgumentException(String.format("factory %s not found", _id));
        }

        Class<?>[] expected = entry.types;

        if (expected.length != _args.length) {
            throw new IllegalArgumentException(String.format("factory %s expected %d arguments, but got %d", _id, expected.length, _args.length));
        }

        for (int i = 0; i != expected.length; ++i) {
            Class<?> expect = expected[i];
            Object arg = _args[i];

            if (arg != null && expect.isInstance(arg) == false) {
                throw new IllegalArgumentException(String.format("factory %s argument %d is not of type %s: %s", _id, i, expect.getName(), arg));
            }
        }

        MengineFactory factory = entry.factory;

        MengineFactorable factorable = factory.create(_args);

        return factorable;
    }
}