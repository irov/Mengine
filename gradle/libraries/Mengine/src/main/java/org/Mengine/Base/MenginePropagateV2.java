package org.Mengine.Base;

@FunctionalInterface
public interface MenginePropagateV2<L, A1, A2> {
    void call(L _listener, MengineApplication _application, A1 _a1, A2 _a2);
}
