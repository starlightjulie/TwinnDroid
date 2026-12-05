package top.niunaijun.blackbox.fake.delegate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.ComponentName;
import android.os.IBinder;

import org.junit.Test;

public class ConnectionForwardTest {
    /** Android 16 and later: connected(name, service, session, dead). */
    public static class NewConnection {
        public String called;
        public Object session;
        public boolean dead;

        public void connected(ComponentName name, IBinder service, boolean dead) {
            called = "3";
        }

        public void connected(ComponentName name, IBinder service, Object session, boolean dead) {
            called = "4";
            this.session = session;
            this.dead = dead;
        }
    }

    /** Android 8 to 15: connected(name, service, dead). */
    public static class OldConnection {
        public String called;
        public boolean dead;

        public void connected(ComponentName name, IBinder service, boolean dead) {
            called = "3";
            this.dead = dead;
        }
    }

    /** Before Android 8: connected(name, service). */
    public static class OldestConnection {
        public String called;

        public void connected(ComponentName name, IBinder service) {
            called = "2";
        }
    }

    public static class Broken {
        public void connected(ComponentName name, IBinder service, boolean dead) {
            throw new IllegalStateException("boom");
        }
    }

    @Test
    public void usesTheSessionVersionWhenThePhoneHasIt() throws Throwable {
        NewConnection c = new NewConnection();
        Object session = new Object();
        ConnectionForward.forward(c, null, null, session, true);
        assertEquals("4", c.called);
        assertSame(session, c.session);
        assertTrue(c.dead);
    }

    @Test
    public void fallsBackToTheDeadFlagVersion() throws Throwable {
        OldConnection c = new OldConnection();
        ConnectionForward.forward(c, null, null, new Object(), true);
        assertEquals("3", c.called);
        assertTrue(c.dead);
    }

    @Test
    public void fallsBackToTheOldestVersion() throws Throwable {
        OldestConnection c = new OldestConnection();
        ConnectionForward.forward(c, null, null, null, false);
        assertEquals("2", c.called);
    }

    @Test(expected = IllegalStateException.class)
    public void passesTheAppsOwnErrorThrough() throws Throwable {
        ConnectionForward.forward(new Broken(), null, null, null, false);
    }
}
