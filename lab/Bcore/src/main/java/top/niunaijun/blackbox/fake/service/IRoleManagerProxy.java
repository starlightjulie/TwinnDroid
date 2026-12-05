package top.niunaijun.blackbox.fake.service;

import java.lang.reflect.Method;

import black.android.app.role.BRIRoleManagerStub;
import black.android.os.BRServiceManager;
import top.niunaijun.blackbox.fake.hook.BinderInvocationStub;
import top.niunaijun.blackbox.fake.hook.MethodHook;
import top.niunaijun.blackbox.fake.hook.ProxyMethod;
import top.niunaijun.blackbox.utils.MethodParameterUtils;
import top.niunaijun.blackbox.utils.Slog;

/**
 * RoleManager (Android 10+). Browsers ask isRoleHeld("android.app.role.BROWSER") on start. Without this the
 * guest's package name reaches Android from Lab's uid, Android throws "does not belong to", and the app crashes.
 * Asking with Lab's own package gives the honest answer: the app in Lab doesn't hold the role.
 */
public class IRoleManagerProxy extends BinderInvocationStub {
    private static final String SERVICE = "role";

    public IRoleManagerProxy() {
        super(BRServiceManager.get().getService(SERVICE));
    }

    @Override
    protected Object getWho() {
        return BRIRoleManagerStub.get().asInterface(BRServiceManager.get().getService(SERVICE));
    }

    @Override
    protected void inject(Object baseInvocation, Object proxyInvocation) {
        replaceSystemService(SERVICE);
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        MethodParameterUtils.replaceFirstAppPkg(args);
        return super.invoke(proxy, method, args);
    }

    @Override
    public boolean isBadEnv() {
        return false;
    }

    @ProxyMethod("isRoleHeldAsUser")
    public static class IsRoleHeldAsUser extends MethodHook {
        @Override
        protected Object hook(Object who, Method method, Object[] args) throws Throwable {
            try {
                return method.invoke(who, args);
            } catch (Throwable e) {
                Slog.w(TAG, "isRoleHeldAsUser failed, answering no", e);
                return false;
            }
        }
    }
}
