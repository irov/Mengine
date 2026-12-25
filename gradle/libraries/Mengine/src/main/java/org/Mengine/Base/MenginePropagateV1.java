package org.Mengine.Base;

@FunctionalInterface
public interface MenginePropagateV1<L, A1> {
    void call(L _listener, MengineApplication _application, A1 _a1);
}
