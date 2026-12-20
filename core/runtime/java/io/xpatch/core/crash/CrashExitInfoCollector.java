package io.xpatch.core.crash;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.os.Build;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class CrashExitInfoCollector {

    private static final String SEEN_FILE = "exit-seen.txt";
    private static final int MAX_SEEN = 512;
    private static final int MAX_TRACE_CHARS = 128 * 1024;

    private CrashExitInfoCollector() {
    }

    static void collect(Context context) {
        if (Build.VERSION.SDK_INT < 30) {
            return;
        }
        ActivityManager manager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (manager == null) {
            return;
        }
        List<ApplicationExitInfo> infos;
        try {
            infos = manager.getHistoricalProcessExitReasons(context.getPackageName(), 0, 32);
        } catch (Throwable th) {
            return;
        }
        if (infos == null || infos.isEmpty()) {
            return;
        }
        File seenFile = seenFile();
        Set<String> seen = readSeen(seenFile);
        boolean changed = false;
        for (int i = 0; i < infos.size(); i++) {
            ApplicationExitInfo info = infos.get(i);
            if (info == null) {
                continue;
            }
            if (!isRelevantReason(info.getReason())) {
                continue;
            }
            String key = info.getTimestamp() + ":" + info.getPid() + ":" + info.getReason();
            if (seen.contains(key)) {
                continue;
            }
            String fields = "reason=" + info.getReason() + "\n"
                    + "description=" + CrashRecordWriter.escape(info.getDescription()) + "\n"
                    + "importance=" + info.getImportance() + "\n"
                    + "timestamp=" + info.getTimestamp() + "\n";
            if (CrashRecordWriter.write("exit", 0, "", fields, readTrace(info)) != null) {
                seen.add(key);
                changed = true;
            }
        }
        if (changed) {
            writeSeen(seenFile, seen);
        }
    }

    private static String readTrace(ApplicationExitInfo info) {
        try {
            java.io.InputStream input = info.getTraceInputStream();
            if (input == null) {
                return "";
            }
            StringBuilder out = new StringBuilder();
            BufferedReader reader = new BufferedReader(new InputStreamReader(input, "UTF-8"));
            try {
                char[] buffer = new char[4096];
                int total = 0;
                int count;
                while (total < MAX_TRACE_CHARS && (count = reader.read(buffer)) > 0) {
                    int take = Math.min(count, MAX_TRACE_CHARS - total);
                    out.append(buffer, 0, take);
                    total += take;
                }
            } finally {
                reader.close();
            }
            return out.toString();
        } catch (Throwable th) {
            return "";
        }
    }

    private static File seenFile() {
        File dir = CrashRecordWriter.primaryDirectory();
        if (dir == null) {
            return null;
        }
        return new File(dir, SEEN_FILE);
    }

    private static Set<String> readSeen(File file) {
        Set<String> seen = new LinkedHashSet<String>();
        if (file == null || !file.isFile()) {
            return seen;
        }
        try {
            FileInputStream input = new FileInputStream(file);
            try {
                BufferedReader reader = new BufferedReader(new InputStreamReader(input, "UTF-8"));
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.length() > 0) {
                        seen.add(line);
                    }
                }
            } finally {
                input.close();
            }
        } catch (Throwable ignored) {
        }
        return seen;
    }

    private static void writeSeen(File file, Set<String> seen) {
        if (file == null) {
            return;
        }
        List<String> values = new ArrayList<String>(seen);
        int from = Math.max(0, values.size() - MAX_SEEN);
        StringBuilder out = new StringBuilder();
        for (int i = from; i < values.size(); i++) {
            out.append(values.get(i)).append('\n');
        }
        File temp = new File(file.getPath() + ".tmp");
        try {
            FileOutputStream stream = new FileOutputStream(temp, false);
            try {
                stream.write(out.toString().getBytes("UTF-8"));
                stream.flush();
            } finally {
                stream.close();
            }
            if (!temp.renameTo(file)) {
                temp.delete();
            }
        } catch (Throwable ignored) {
            temp.delete();
        }
    }

    private static boolean isRelevantReason(int reason) {
        return reason == 2 || reason == 3 || reason == 4 || reason == 5 || reason == 6 || reason == 13;
    }
}
