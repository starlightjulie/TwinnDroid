package top.niunaijun.blackbox.utils.compat;

import static org.junit.Assert.assertEquals;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;

public class SplitApksTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void appWithSplitsIsParsedFromItsFolder() throws Exception {
        // Brave: base.apk plus split_chrome.apk, where most of its screens (and its launcher) are declared
        File dir = tmp.newFolder("com.brave.browser-1");
        File base = new File(dir, "base.apk");
        base.createNewFile();
        new File(dir, "split_chrome.apk").createNewFile();
        new File(dir, "split_config.en.apk").createNewFile();
        assertEquals(dir, SplitApks.parseTarget(base));
    }

    @Test
    public void singleApkStaysAsIs() throws Exception {
        File dir = tmp.newFolder("net.cozic.joplin-1");
        File base = new File(dir, "base.apk");
        base.createNewFile();
        new File(dir, "lib").mkdir();
        new File(dir, "oat").mkdir();
        assertEquals(base, SplitApks.parseTarget(base));
    }

    @Test
    public void appsAddedBeforeTheFixAreReparsedOnce() throws Exception {
        File dir = tmp.newFolder("com.brave.browser-2");
        File base = new File(dir, "base.apk");
        base.createNewFile();
        new File(dir, "split_chrome.apk").createNewFile();
        File labAppDir = tmp.newFolder("lab-app");
        assertEquals(true, SplitApks.needsReparse(base, labAppDir));
        SplitApks.markParsed(labAppDir);
        assertEquals(false, SplitApks.needsReparse(base, labAppDir));
    }

    @Test
    public void appsWithoutSplitsAreNeverReparsed() throws Exception {
        File dir = tmp.newFolder("org.example-1");
        File base = new File(dir, "base.apk");
        base.createNewFile();
        assertEquals(false, SplitApks.needsReparse(base, tmp.newFolder("lab-app-2")));
    }

    @Test
    public void aPickedApkFileIsNeverWidenedToItsFolder() throws Exception {
        // An APK the user picked sits next to unrelated files; only an installed base.apk counts
        File dir = tmp.newFolder("Download");
        File picked = new File(dir, "someapp.apk");
        picked.createNewFile();
        new File(dir, "split_other.apk").createNewFile();
        assertEquals(picked, SplitApks.parseTarget(picked));
    }
}
