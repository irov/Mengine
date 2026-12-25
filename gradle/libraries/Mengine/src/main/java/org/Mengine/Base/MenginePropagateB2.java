package org.Mengine.Base;

@FunctionalInterface
public interface MenginePropagateB2<L, A1, A2> {
    boolean call(L _listener, MengineApplication _application, A1 _a1, A2 _a2);
}
