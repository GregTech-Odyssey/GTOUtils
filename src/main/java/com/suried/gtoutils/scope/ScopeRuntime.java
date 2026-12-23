package com.suried.gtoutils.scope;

import org.jetbrains.annotations.Nullable;

public final class ScopeRuntime {

    private ScopeRuntime() {}

    public static void anomaly(String message, @Nullable Object owner) {
        Scope.anomaly(message, owner);
    }

    public static int slot(Scope scope) {
        return scope.slot;
    }

    public static void slot(Scope scope, int value) {
        scope.slot = value;
    }

    public static void end(Scope scope) {
        scope.end();
    }
}
