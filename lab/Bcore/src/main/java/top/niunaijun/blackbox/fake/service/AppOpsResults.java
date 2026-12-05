package top.niunaijun.blackbox.fake.service;

import android.app.AppOpsManager;

import java.lang.reflect.Constructor;

/**
 * The "allowed" answer for an AppOps call, in the type the call returns. Since Android 11,
 * noteOperation and startOperation return a SyncNotedAppOp instead of a mode, and handing back a
 * plain number there crashes the app with a ClassCastException.
 */
final class AppOpsResults {
    private AppOpsResults() {
    }

    /** Returns null for void, and also when the type can't be built, so the caller can make the real call instead. */
    static Object allowed(Class<?> type, Object[] args) {
        if (type == void.class || type == Void.class) return null;
        if (type == int.class || type == Integer.class) return AppOpsManager.MODE_ALLOWED;
        if (type.isPrimitive() || type == String.class) return null;
        int op = 0;
        String pkg = null;
        if (args != null) {
            boolean haveOp = false;
            for (Object a : args) {
                if (!haveOp && a instanceof Integer) {
                    op = (Integer) a;
                    haveOp = true;
                } else if (pkg == null && a instanceof String) {
                    pkg = (String) a;
                }
            }
        }
        // SyncNotedAppOp(mode, op, attributionTag[, packageName])
        for (Constructor<?> c : type.getDeclaredConstructors()) {
            Class<?>[] p = c.getParameterTypes();
            if (p.length < 2 || p[0] != int.class || p[1] != int.class) continue;
            Object[] values = new Object[p.length];
            values[0] = AppOpsManager.MODE_ALLOWED;
            values[1] = op;
            boolean ok = true;
            for (int i = 2; i < p.length; i++) {
                if (p[i] != String.class) {
                    ok = false;
                    break;
                }
            }
            if (!ok) continue;
            if (p.length >= 4) values[p.length - 1] = pkg;
            try {
                c.setAccessible(true);
                return c.newInstance(values);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }
}
