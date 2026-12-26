package top.niunaijun.blackbox.core.system.pm.installer;


import java.io.File;
import java.io.IOException;

import top.niunaijun.blackbox.core.env.BEnvironment;
import top.niunaijun.blackbox.core.system.pm.BPackageSettings;
import top.niunaijun.blackbox.entity.pm.InstallOption;
import top.niunaijun.blackbox.utils.FileUtils;
import top.niunaijun.blackbox.utils.NativeUtils;
import top.niunaijun.blackbox.utils.compat.SplitApks;


public class CopyExecutor implements Executor {

    @Override
    public int exec(BPackageSettings ps, InstallOption option, int userId) {
        try {
            if (!option.isFlag(InstallOption.FLAG_SYSTEM)) {
                File libDir = BEnvironment.getAppLibDir(ps.pkg.packageName);
                File base = new File(ps.pkg.baseCodePath);
                NativeUtils.copyNativeLib(base, libDir);
                // Bundles keep their native libraries in a piece of their own
                for (File split : SplitApks.splitsOf(base)) {
                    NativeUtils.copyNativeLib(split, libDir);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            return -1;
        }
        if (option.isFlag(InstallOption.FLAG_STORAGE)) {
            
            File origFile = new File(ps.pkg.baseCodePath);
            File newFile = BEnvironment.getBaseApkDir(ps.pkg.packageName);
            File[] splits = SplitApks.splitsOf(origFile);
            try {
                if (option.isFlag(InstallOption.FLAG_URI_FILE)) {
                    boolean b = FileUtils.renameTo(origFile, newFile);
                    if (!b) {
                        FileUtils.copyFile(origFile, newFile);
                    }
                } else {
                    FileUtils.copyFile(origFile, newFile);
                }
                newFile.setReadOnly();
                
                ps.pkg.baseCodePath = newFile.getAbsolutePath();
                String[] splitPaths = new String[splits.length];
                for (int i = 0; i < splits.length; i++) {
                    File newSplit = new File(newFile.getParentFile(), splits[i].getName());
                    FileUtils.copyFile(splits[i], newSplit);
                    newSplit.setReadOnly();
                    splitPaths[i] = newSplit.getAbsolutePath();
                }
                if (ps.pkg.applicationInfo != null) {
                    // Saved with the app, so its code and resources in the pieces load every time
                    ps.pkg.applicationInfo.splitSourceDirs = splits.length > 0 ? splitPaths : null;
                    ps.pkg.applicationInfo.splitPublicSourceDirs = ps.pkg.applicationInfo.splitSourceDirs;
                }
            } catch (IOException e) {
                e.printStackTrace();
                return -1;
            }
        } else if (option.isFlag(InstallOption.FLAG_SYSTEM)) {
            
        }
        return 0;
    }
}
