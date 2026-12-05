package top.niunaijun.blackbox.utils;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class MethodParameterUtilsTest {
    @Test
    public void broadcastToAllUsersIsSentAsLabsOwnUser() {
        // broadcastIntentWithFeature(..., appOp, options, serialized, sticky, userId)
        Object[] args = {null, "feature", "intent", null, null, 0, null, null, null, null, null, -1, null, false, false, -1};
        MethodParameterUtils.replaceLastUserId(args, 0);
        assertEquals(0, args[args.length - 1]);
        assertEquals(-1, args[11]); // appOp stays as it was
    }

    @Test
    public void otherUsersAreReplacedToo() {
        Object[] args = {"intent", 10, false, 150};
        MethodParameterUtils.replaceLastUserId(args, 11);
        assertArrayEquals(new Object[]{"intent", 10, false, 11}, args);
    }

    @Test
    public void noNumberMeansNothingChanges() {
        Object[] args = {"intent", false};
        MethodParameterUtils.replaceLastUserId(args, 0);
        assertArrayEquals(new Object[]{"intent", false}, args);
        MethodParameterUtils.replaceLastUserId(null, 0);
    }
}
