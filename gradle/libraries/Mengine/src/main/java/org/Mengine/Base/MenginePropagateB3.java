package org.Mengine.Base;

@FunctionalInterface
public interface MenginePropagateB3<L, A1, A2, A3> {
    boolean call(L _listener, MengineApplication _application, A1 _a1, A2 _a2, A3 _a3);
}
