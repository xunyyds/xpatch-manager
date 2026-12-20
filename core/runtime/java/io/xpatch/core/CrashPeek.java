package io.xpatch.core;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.util.HashMap;

public final class CrashPeek {

    public static final class Info {
        public final long pid;
        public final long timeMillis;
        public final long signal;
        public final String process;
        public final String threadName;
        public final int topKind;
        public final String topPackage;
        public final String modulePackage;
        public final long moduleOffset;

        Info(long pid, long timeMillis, long signal, String process, String threadName,
             int topKind, String topPackage, String modulePackage, long moduleOffset) {
            this.pid = pid;
            this.timeMillis = timeMillis;
            this.signal = signal;
            this.process = process;
            this.threadName = threadName;
            this.topKind = topKind;
            this.topPackage = topPackage;
            this.modulePackage = modulePackage;
            this.moduleOffset = moduleOffset;
        }
    }

    private CrashPeek() {
    }

    public static Info peek(File file) {
        if (file == null || !file.isFile()) {
            return null;
        }
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
            String first = reader.readLine();
            if (first == null || !first.equals("XCR1 native")) {
                return null;
            }
            HashMap<String, String> fields = new HashMap<String, String>();
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.equals("---")) {
                    break;
                }
                int eq = line.indexOf('=');
                if (eq > 0) {
                    fields.put(line.substring(0, eq), line.substring(eq + 1));
                }
            }
            long pid = parseLong(fields.get("pid"));
            long time = parseLong(fields.get("time"));
            long signal = parseLong(fields.get("signal"));
            if (signal <= 0L) {
                return null;
            }
            String process = fields.get("process");
            String thread = fields.get("thread");
            return new Info(
                    pid,
                    time,
                    signal,
                    process == null ? "" : process,
                    thread == null ? "" : thread,
                    0,
                    "",
                    "",
                    0L);
        } catch (Throwable th) {
            return null;
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static long parseLong(String value) {
        if (value == null) {
            return 0L;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (Throwable th) {
            return 0L;
        }
    }
}
