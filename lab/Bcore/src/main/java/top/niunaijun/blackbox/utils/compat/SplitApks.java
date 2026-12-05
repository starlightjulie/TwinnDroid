package top.niunaijun.blackbox.utils.compat;

import java.io.File;

/**
 * Apps installed from the Play Store often come as base.apk plus split APKs, and some declare screens in a
 * split. Chromium browsers (Chrome, Brave, Edge) put their launcher in split_chrome.apk. Android's parser
 * reads base and splits together only when given the app's folder, so a lone base.apk misses those screens
 * and the app "can't be opened".
 */
public final class SplitApks {
    private SplitApks() {
    }

    /** The app's folder if [apk] is an installed base.apk with splits next to it, otherwise [apk] itself. */
    public static File parseTarget(File apk) {
        File dir = apk.getParentFile();
        if (dir == null || !"base.apk".equals(apk.getName())) return apk;
        String[] splits = dir.list((d, name) -> name.startsWith("split_") && name.endsWith(".apk"));
        return splits != null && splits.length > 0 ? dir : apk;
    }

    private static final String MARKER = ".splits_parsed";

    /** Apps added before splits were read keep their old record, so they need one fresh parse. */
    public static boolean needsReparse(File apk, File labAppDir) {
        return !parseTarget(apk).equals(apk) && !new File(labAppDir, MARKER).exists();
    }

    public static void markParsed(File labAppDir) {
        try {
            new File(labAppDir, MARKER).createNewFile();
        } catch (Exception ignored) {
        }
    }
}
