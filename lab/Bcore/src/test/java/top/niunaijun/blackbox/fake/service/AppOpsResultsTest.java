package top.niunaijun.blackbox.fake.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AppOpsResultsTest {
    /** Same constructor shapes as android.app.SyncNotedAppOp. */
    public static class FakeSyncOp {
        public final int mode;
        public final int op;
        public final String tag;
        public final String pkg;

        public FakeSyncOp(int mode, int op, String tag, String pkg) {
            this.mode = mode;
            this.op = op;
            this.tag = tag;
            this.pkg = pkg;
        }
    }

    public static class NoUsableConstructor {
        public NoUsableConstructor(String only) {
        }
    }

    @Test
    public void intResultsAreAllowed() {
        assertEquals(0, AppOpsResults.allowed(int.class, new Object[]{27, 1000, "a.b"}));
        assertEquals(0, AppOpsResults.allowed(Integer.class, new Object[]{27}));
    }

    @Test
    public void voidResultsAreNull() {
        assertNull(AppOpsResults.allowed(void.class, new Object[]{27}));
    }

    @Test
    public void noteOperationGetsAnAllowedSyncNotedOp() {
        // noteOperation(code, uid, packageName, attributionTag, ...)
        Object r = AppOpsResults.allowed(FakeSyncOp.class, new Object[]{67, 10234, "com.coingecko.coingeckoapp", "tag", false, null, false});
        assertTrue(r instanceof FakeSyncOp);
        FakeSyncOp op = (FakeSyncOp) r;
        assertEquals(0, op.mode);
        assertEquals(67, op.op);
        assertEquals("com.coingecko.coingeckoapp", op.pkg);
        assertNull(op.tag);
    }

    @Test
    public void startOperationFindsTheOpAfterTheToken() {
        // startOperation(clientId, code, uid, packageName, ...)
        FakeSyncOp op = (FakeSyncOp) AppOpsResults.allowed(FakeSyncOp.class, new Object[]{new Object(), 26, 10234, "a.b"});
        assertEquals(26, op.op);
        assertEquals("a.b", op.pkg);
    }

    @Test
    public void unknownTypesGiveNullSoTheRealCallRuns() {
        assertNull(AppOpsResults.allowed(NoUsableConstructor.class, new Object[]{1}));
        assertNull(AppOpsResults.allowed(String.class, null));
    }
}
