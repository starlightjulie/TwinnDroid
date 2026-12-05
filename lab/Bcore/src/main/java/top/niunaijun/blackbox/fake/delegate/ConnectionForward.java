package top.niunaijun.blackbox.fake.delegate;

import android.content.ComponentName;
import android.os.IBinder;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Hands a service connection on to the app's own connection, using whichever connected(...) the phone has.
 * Android 16 added connected(name, service, session, dead) and dropped the 3-argument one,
 * Android 8 to 15 use connected(name, service, dead), and older versions connected(name, service).
 */
final class ConnectionForward {
    private ConnectionForward() {
    }

    static void forward(Object conn, ComponentName name, IBinder service, Object session, boolean dead) throws Throwable {
        Method best = null;
        for (Method m : conn.getClass().getMethods()) {
            int n = m.getParameterTypes().length;
            if (!m.getName().equals("connected") || n < 2 || n > 4) continue;
            if (best == null || n > best.getParameterTypes().length) best = m;
        }
        if (best == null) throw new NoSuchMethodException("connected");
        Object[] args;
        switch (best.getParameterTypes().length) {
            case 4:
                args = new Object[]{name, service, session, dead};
                break;
            case 3:
                args = new Object[]{name, service, dead};
                break;
            default:
                args = new Object[]{name, service};
        }
        try {
            best.setAccessible(true);
            best.invoke(conn, args);
        } catch (InvocationTargetException e) {
            throw e.getCause() != null ? e.getCause() : e;
        }
    }
}
