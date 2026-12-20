package io.xpatch.core;

public class NativeCalls {
    public static native boolean enable_io_redirect(String str, String second);

    public static native boolean enable_io_redirect_dobby(String str, String second);

    public static native boolean enable_io_redirect_plt(String str, String second);

    public static native boolean enable_io_redirect_mix(String str, String second);

    public static native void setCookieTrusted(Object obj);

    public static native int crash_init(String dir, int sdkInt, String process);

    public static boolean loaded() {
        return NativeLoader.isLoaded();
    }

    public static String libraryPath() {
        return NativeLoader.loadedPath();
    }
}
