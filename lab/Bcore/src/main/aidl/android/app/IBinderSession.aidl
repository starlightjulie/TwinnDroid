package android.app;

/**
 * Stand-in for Android 16's hidden IBinderSession, only so ServiceConnectionDelegate can declare the
 * connected(...) method that takes it. On the phone the real framework class is used.
 * @hide
 */
interface IBinderSession {
}
