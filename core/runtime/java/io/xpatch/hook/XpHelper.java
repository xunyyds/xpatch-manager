package io.xpatch.hook;

import io.xpatch.core.XpLayout;
import io.xpatch.utils.DataUtils;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class XpHelper {
    public static String extractSo(String str) throws Exception {
        String apk = AppEnv.selfApk;
        ZipFile zipFile = new ZipFile(apk);
        try {
            ZipEntry entry = null;
            if ("hook_core.so".equals(str)) {
                String abi = primaryAbi();
                if (abi.length() > 0) {
                    entry = zipFile.getEntry(XpLayout.get("hook_so_" + abi));
                }
            }
            if (entry == null) {
                entry = zipFile.getEntry(entryName(str));
            }
            if (entry == null) {
                return "";
            }
            InputStream inputStream = zipFile.getInputStream(entry);
            String second = AppEnv.baseApp.dataDir + "/cache/android_id/" + System.currentTimeMillis();
            FileOutputStream fileOutputStream = new FileOutputStream(second);
            DataUtils.copyStream(inputStream, fileOutputStream);
            inputStream.close();
            fileOutputStream.close();
            return second;
        } finally {
            zipFile.close();
        }
    }

    private static String entryName(String name) {
        if ("hook_core.so".equals(name)) {
            return XpLayout.get("hook_so");
        }
        return "xp/" + name;
    }

    private static String primaryAbi() {
        try {
            boolean is64 = android.os.Process.is64Bit();
            String[] candidates = is64
                    ? android.os.Build.SUPPORTED_64_BIT_ABIS : android.os.Build.SUPPORTED_32_BIT_ABIS;
            String abi = firstUsable(candidates);
            if (abi != null) {
                return abi;
            }
            String[] fallback = is64
                    ? android.os.Build.SUPPORTED_32_BIT_ABIS : android.os.Build.SUPPORTED_64_BIT_ABIS;
            abi = firstUsable(fallback);
            if (abi != null) {
                return abi;
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    private static String firstUsable(String[] abis) {
        if (abis == null) {
            return null;
        }
        for (int i = 0; i < abis.length; i++) {
            String abi = abis[i];
            if (abi != null && abi.length() > 0 && abi.indexOf('/') < 0
                    && abi.indexOf(' ') < 0 && abi.indexOf('.') < 0) {
                return abi;
            }
        }
        return null;
    }

    private static final java.util.Set<Object> TRUSTED_COOKIES =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<Object, Boolean>());

    private static java.lang.reflect.Field fieldOf(Object target, Class<?> type, String name) {
        Class<?> current = type;
        while (current != null) {
            try {
                java.lang.reflect.Field field = current.getDeclaredField(name);
                if (!field.isAccessible()) {
                    field.setAccessible(true);
                }
                return field;
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        return null;
    }

    public static void setClassLoaderTrusted(ClassLoader classLoader) {
        if (!(classLoader instanceof dalvik.system.BaseDexClassLoader)) {
            return;
        }
        int total = 0;
        int trusted = 0;
        int skipped = 0;
        int failed = 0;
        try {
            java.lang.reflect.Field pathListField =
                    fieldOf(classLoader, dalvik.system.BaseDexClassLoader.class, "pathList");
            if (pathListField == null) {
                return;
            }
            Object pathList = pathListField.get(classLoader);
            if (pathList == null) {
                return;
            }
            java.lang.reflect.Field elementsField = fieldOf(pathList, pathList.getClass(), "dexElements");
            if (elementsField == null) {
                return;
            }
            Object elements = elementsField.get(pathList);
            if (!(elements instanceof Object[])) {
                return;
            }
            Object[] array = (Object[]) elements;
            total = array.length;
            for (Object element : array) {
                if (element == null) {
                    continue;
                }
                Object dexFile = null;
                try {
                    java.lang.reflect.Field dexFileField = fieldOf(element, element.getClass(), "dexFile");
                    if (dexFileField == null) {
                        skipped++;
                        continue;
                    }
                    dexFile = dexFileField.get(element);
                } catch (Throwable ignored) {
                    skipped++;
                    continue;
                }
                if (dexFile == null) {
                    continue;
                }
                Object cookie = null;
                try {
                    java.lang.reflect.Field cookieField = fieldOf(dexFile, dexFile.getClass(), "mCookie");
                    if (cookieField == null) {
                        skipped++;
                        continue;
                    }
                    cookie = cookieField.get(dexFile);
                } catch (Throwable ignored) {
                    skipped++;
                    continue;
                }
                if (cookie == null) {
                    continue;
                }
                if (!TRUSTED_COOKIES.add(cookie)) {
                    trusted++;
                    continue;
                }
                try {
                    io.xpatch.core.NativeCalls.setCookieTrusted(cookie);
                    trusted++;
                } catch (Throwable ignored) {
                    TRUSTED_COOKIES.remove(cookie);
                    failed++;
                }
            }
        } catch (Throwable ignored) {
        }
        if (total > 0 && (failed > 0 || trusted > 0)) {
            XpHook.log0("XpHelper", "setClassLoaderTrusted " + classLoader.getClass().getSimpleName()
                    + " total=" + total + " trusted=" + trusted
                    + " skipped=" + skipped + " failed=" + failed);
        }
    }
}
