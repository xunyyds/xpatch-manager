package io.xpatch.core.crash;

import android.os.Build;
import android.os.Process;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.zip.CRC32;

final class CrashRecordWriter {

    private static final int MAX_FILES = 200;
    private static final int MAX_BYTES = 200 * 1024;

    private static File[] directories = new File[0];
    private static String processName = "";
    private static int sdkInt = 0;

    private CrashRecordWriter() {
    }

    static void configure(File[] dirs, String process, int sdk) {
        directories = dirs == null ? new File[0] : dirs;
        processName = process == null ? "" : process;
        sdkInt = sdk;
    }

    static File primaryDirectory() {
        for (int i = 0; i < directories.length; i++) {
            File dir = directories[i];
            if (dir == null) {
                continue;
            }
            if (!dir.isDirectory() && !dir.mkdirs()) {
                continue;
            }
            if (dir.isDirectory()) {
                return dir;
            }
        }
        return null;
    }

    static synchronized File write(String kind, int tid, String thread, String fields, String body) {
        long time = System.currentTimeMillis();
        int pid = Process.myPid();
        String prefix = build(kind, time, pid, tid, thread, fields, body);
        prefix = truncateUtf8(prefix, MAX_BYTES);
        if (!prefix.endsWith("\n")) {
            prefix = prefix + "\n";
        }
        byte[] prefixBytes = prefix.getBytes(StandardCharsets.UTF_8);
        CRC32 checksum = new CRC32();
        checksum.update(prefixBytes);
        String text = prefix + "crc32=" + Long.toHexString(checksum.getValue())
                + "\nbytes=" + prefixBytes.length + "\nXCR1-END\n";
        byte[] data = text.getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i < directories.length; i++) {
            File dir = directories[i];
            if (dir == null) {
                continue;
            }
            if (!dir.isDirectory() && !dir.mkdirs()) {
                continue;
            }
            File target = uniqueTarget(dir, time, pid, tid, kind);
            File temp = new File(target.getPath() + ".tmp");
            try {
                FileOutputStream out = new FileOutputStream(temp, false);
                try {
                    out.write(data);
                    out.flush();
                } finally {
                    out.close();
                }
                if (temp.renameTo(target)) {
                    prune(dir);
                    return target;
                }
            } catch (Throwable ignored) {
            }
            try {
                temp.delete();
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace('\n', ' ').replace('\r', ' ');
    }

    private static String truncateUtf8(String text, int maxBytes) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        if (bytes.length <= maxBytes) {
            return text;
        }
        int end = maxBytes;
        while (end > 0 && (bytes[end] & 0xC0) == 0x80) {
            end--;
        }
        return new String(bytes, 0, end, StandardCharsets.UTF_8);
    }

    private static String build(String kind, long time, int pid, int tid, String thread,
                                String fields, String body) {
        StringBuilder out = new StringBuilder(4096);
        out.append("XCR1 ").append(kind).append('\n');
        out.append("time=").append(time).append('\n');
        out.append("pid=").append(pid).append('\n');
        out.append("tid=").append(tid).append('\n');
        out.append("process=").append(escape(processName)).append('\n');
        out.append("thread=").append(escape(thread == null ? "" : thread)).append('\n');
        out.append("sdk=").append(sdkInt).append('\n');
        out.append("abi=").append(abiName()).append('\n');
        if (fields != null && fields.length() > 0) {
            out.append(fields);
            if (!fields.endsWith("\n")) {
                out.append('\n');
            }
        }
        out.append("---\n");
        if (body != null) {
            out.append(body);
        }
        return out.toString();
    }

    private static String abiName() {
        if (Build.VERSION.SDK_INT >= 21) {
            String[] abis = Build.SUPPORTED_ABIS;
            if (abis != null && abis.length > 0) {
                return abis[0];
            }
        }
        return Build.CPU_ABI == null ? "unknown" : Build.CPU_ABI;
    }

    private static File uniqueTarget(File dir, long time, int pid, int tid, String kind) {
        String base = time + "-" + pid + "-" + tid + "-" + kind;
        File candidate = new File(dir, base + ".xcr");
        int sequence = 2;
        while (candidate.exists()) {
            candidate = new File(dir, base + "-" + sequence + ".xcr");
            sequence++;
        }
        return candidate;
    }

    private static void prune(File dir) {
        File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        List<File> records = new ArrayList<File>();
        for (int i = 0; i < files.length; i++) {
            File file = files[i];
            if (file.isFile() && file.getName().endsWith(".xcr")) {
                records.add(file);
            }
        }
        if (records.size() <= MAX_FILES) {
            return;
        }
        records.sort(new Comparator<File>() {
            @Override
            public int compare(File left, File right) {
                return left.getName().compareTo(right.getName());
            }
        });
        for (int i = 0; i < records.size() - MAX_FILES; i++) {
            try {
                records.get(i).delete();
            } catch (Throwable ignored) {
            }
        }
    }
}
