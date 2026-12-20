package io.xpatch.core.crash;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Build;
import android.os.Environment;
import android.os.Process;
import android.util.Log;
import io.xpatch.core.NativeCalls;
import io.xpatch.hook.AppEnv;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class CrashCapture {

    private static final String TAG = "XpCrash";
    private static final String BOOT_FILE = "boot.state";

    private static boolean installed = false;
    private static File[] directories = new File[0];
    private static String processName = "";
    private static String packageName = "";
    private static long bootStartMillis = 0L;
    private static volatile Thread.UncaughtExceptionHandler delegate;

    private static final Thread.UncaughtExceptionHandler HANDLER = new Thread.UncaughtExceptionHandler() {
        @Override
        public void uncaughtException(Thread thread, Throwable throwable) {
            try {
                writeJavaCrash(thread, throwable);
            } catch (Throwable ignored) {
            }
            Thread.UncaughtExceptionHandler next = delegate;
            if (next != null) {
                next.uncaughtException(thread, throwable);
            } else {
                Process.killProcess(Process.myPid());
                System.exit(10);
            }
        }
    };

    private CrashCapture() {
    }

    public static synchronized void install(ApplicationInfo info) {
        if (installed || info == null) {
            return;
        }
        installed = true;
        List<File> roots = new ArrayList<File>();
        try {
            File external = Environment.getExternalStorageDirectory();
            if (external != null && info.packageName != null) {
                roots.add(new File(external, "Android/data/" + info.packageName + "/.crash"));
            }
        } catch (Throwable ignored) {
        }
        try {
            if (info.dataDir != null) {
                roots.add(new File(info.dataDir, "files/xpatch-crash"));
            }
        } catch (Throwable ignored) {
        }
        directories = roots.toArray(new File[0]);
        String process = AppEnv.processName;
        if (process == null || process.length() == 0) {
            process = info.processName == null ? info.packageName : info.processName;
        }
        processName = process == null ? "" : process;
        packageName = info.packageName == null ? "" : info.packageName;
        CrashRecordWriter.configure(directories, processName, Build.VERSION.SDK_INT);
        bootStartMillis = System.currentTimeMillis();
        try {
            recoverBootState();
            writeBootState("install");
        } catch (Throwable ignored) {
        }
        try {
            installUncaughtHandler();
        } catch (Throwable th) {
            Log.e(TAG, "install failed", th);
        }
    }

    public static void stage(String stage) {
        if (!installed) {
            return;
        }
        try {
            writeBootState(stage);
        } catch (Throwable ignored) {
        }
    }

    public static void complete() {
        if (!installed) {
            return;
        }
        try {
            File file = bootFile();
            if (file != null) {
                file.delete();
            }
        } catch (Throwable ignored) {
        }
    }

    public static void afterInit() {
        if (!installed) {
            return;
        }
        try {
            installUncaughtHandler();
            CrashAnrWatchdog.start();
        } catch (Throwable ignored) {
        }
    }

    public static void onContextReady(Context context) {
        if (!installed || context == null || !packageName.equals(processName)) {
            return;
        }
        try {
            CrashExitInfoCollector.collect(context);
        } catch (Throwable ignored) {
        }
    }

    public static void onNativeLoaded() {
        if (!installed) {
            return;
        }
        for (int i = 0; i < directories.length; i++) {
            File dir = directories[i];
            if (dir == null) {
                continue;
            }
            if (!dir.isDirectory() && !dir.mkdirs()) {
                continue;
            }
            int rc = NativeCalls.crash_init(dir.getAbsolutePath(), Build.VERSION.SDK_INT, processName);
            if (rc == 0) {
                return;
            }
            Log.e(TAG, "native crash init rc=" + rc + " dir=" + dir);
        }
    }

    static String dumpAllThreads(Thread primary) {
        Map<Thread, StackTraceElement[]> traces = Thread.getAllStackTraces();
        StringBuilder out = new StringBuilder();
        if (primary != null && traces.containsKey(primary)) {
            appendThread(out, primary, traces.get(primary));
        }
        for (Map.Entry<Thread, StackTraceElement[]> entry : traces.entrySet()) {
            Thread thread = entry.getKey();
            if (thread == null || thread == primary) {
                continue;
            }
            appendThread(out, thread, entry.getValue());
        }
        return out.toString();
    }

    private static void appendThread(StringBuilder out, Thread thread, StackTraceElement[] stack) {
        out.append('"').append(thread.getName()).append('"')
                .append(" id=").append(thread.getId())
                .append(" state=").append(thread.getState()).append('\n');
        if (stack != null) {
            for (int i = 0; i < stack.length; i++) {
                out.append("\tat ").append(stack[i].toString()).append('\n');
            }
        }
    }

    private static void writeJavaCrash(Thread thread, Throwable throwable) {
        StringWriter writer = new StringWriter();
        PrintWriter printer = new PrintWriter(writer);
        throwable.printStackTrace(printer);
        printer.flush();
        String fields = "exception=" + CrashRecordWriter.escape(throwable.getClass().getName()) + "\n"
                + "message=" + CrashRecordWriter.escape(String.valueOf(throwable.getMessage())) + "\n";
        String body = writer.toString() + "\n" + dumpAllThreads(thread);
        CrashRecordWriter.write("java", (int) thread.getId(), thread.getName(), fields, body);
    }

    private static void installUncaughtHandler() {
        Thread.UncaughtExceptionHandler current = Thread.getDefaultUncaughtExceptionHandler();
        if (current == HANDLER) {
            return;
        }
        delegate = current;
        Thread.setDefaultUncaughtExceptionHandler(HANDLER);
    }

    private static File bootFile() {
        for (int i = 0; i < directories.length; i++) {
            File dir = directories[i];
            if (dir == null) {
                continue;
            }
            if (!dir.isDirectory() && !dir.mkdirs()) {
                continue;
            }
            String name = BOOT_FILE;
            if (processName.length() > 0) {
                name = "boot-" + Integer.toHexString(processName.hashCode()) + ".state";
            }
            return new File(dir, name);
        }
        return null;
    }

    private static synchronized void writeBootState(String stage) {
        File file = bootFile();
        if (file == null) {
            return;
        }
        String text = "time=" + bootStartMillis + "\npid=" + Process.myPid()
                + "\nstage=" + CrashRecordWriter.escape(stage) + "\n";
        File temp = new File(file.getPath() + ".tmp");
        try {
            FileOutputStream out = new FileOutputStream(temp, false);
            try {
                out.write(text.getBytes("UTF-8"));
                out.flush();
            } finally {
                out.close();
            }
            if (!temp.renameTo(file)) {
                temp.delete();
            }
        } catch (Throwable ignored) {
            temp.delete();
        }
    }

    private static void recoverBootState() {
        File file = bootFile();
        if (file == null || !file.isFile()) {
            return;
        }
        String text = readText(file);
        file.delete();
        if (text.length() == 0) {
            return;
        }
        String stage = valueOf(text, "stage");
        String lastPid = valueOf(text, "pid");
        long since = parseLong(valueOf(text, "time"));
        long elapsed = bootStartMillis - since;
        if (elapsed < 0L) {
            elapsed = 0L;
        }
        String fields = "stage=" + CrashRecordWriter.escape(stage)
                + "\nlastStage=" + CrashRecordWriter.escape(stage)
                + "\nsinceMs=" + elapsed
                + "\nlastPid=" + CrashRecordWriter.escape(lastPid) + "\n";
        CrashRecordWriter.write("startup", 0, "", fields, "上一次启动未正常完成");
    }

    private static String readText(File file) {
        try {
            FileInputStream input = new FileInputStream(file);
            try {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                byte[] data = new byte[4096];
                int count;
                while ((count = input.read(data)) > 0) {
                    buffer.write(data, 0, count);
                }
                return buffer.toString("UTF-8");
            } finally {
                input.close();
            }
        } catch (Throwable th) {
            return "";
        }
    }

    private static String valueOf(String text, String key) {
        String prefix = key + "=";
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].startsWith(prefix)) {
                return lines[i].substring(prefix.length()).trim();
            }
        }
        return "";
    }

    private static long parseLong(String value) {
        try {
            return Long.parseLong(value);
        } catch (Throwable th) {
            return 0L;
        }
    }
}
