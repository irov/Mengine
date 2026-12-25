package org.Mengine.Base;

@FunctionalInterface
public interface MenginePropagateV0<L> {
    void call(L _listener, MengineApplication _application);
}

