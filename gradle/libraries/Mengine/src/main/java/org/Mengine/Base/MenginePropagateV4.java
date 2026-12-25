package org.Mengine.Base;

@FunctionalInterface
public interface MenginePropagateV4<L, A1, A2, A3, A4> {
    void call(L _listener, MengineApplication _application, A1 _a1, A2 _a2, A3 _a3, A4 _a4);
}
