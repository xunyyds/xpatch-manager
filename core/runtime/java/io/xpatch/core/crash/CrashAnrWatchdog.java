package io.xpatch.core.crash;

import android.os.Debug;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

final class CrashAnrWatchdog {

    private static final long TIMEOUT_MS = 5000L;
    private static final long POLL_MS = 2000L;
    private static volatile boolean started = false;

    private CrashAnrWatchdog() {
    }

    static synchronized void start() {
        if (started) {
            return;
        }
        started = true;
        Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
                loop();
            }
        }, "xpatch-anr-watchdog");
        thread.setDaemon(true);
        thread.start();
    }

    private static void loop() {
        try {
            Thread.sleep(POLL_MS);
        } catch (InterruptedException ignored) {
            return;
        }
        Handler handler = new Handler(Looper.getMainLooper());
        boolean reported = false;
        while (true) {
            boolean answered = probe(handler);
            if (!answered) {
                if (!reported) {
                    writeAnr();
                    reported = true;
                }
                waitUntilAnswered(handler);
            } else {
                reported = false;
            }
            try {
                Thread.sleep(POLL_MS);
            } catch (InterruptedException ignored) {
                return;
            }
        }
    }

    private static boolean probe(Handler handler) {
        final boolean[] answered = new boolean[1];
        final Object lock = new Object();
        boolean posted = handler.post(new Runnable() {
            @Override
            public void run() {
                synchronized (lock) {
                    answered[0] = true;
                    lock.notifyAll();
                }
            }
        });
        if (!posted) {
            return true;
        }
        long deadline = SystemClock.uptimeMillis() + TIMEOUT_MS;
        synchronized (lock) {
            while (!answered[0]) {
                long left = deadline - SystemClock.uptimeMillis();
                if (left <= 0L) {
                    return false;
                }
                try {
                    lock.wait(Math.min(left, 250L));
                } catch (InterruptedException ignored) {
                    return true;
                }
            }
        }
        return true;
    }

    private static void waitUntilAnswered(Handler handler) {
        final boolean[] answered = new boolean[1];
        final Object lock = new Object();
        handler.post(new Runnable() {
            @Override
            public void run() {
                synchronized (lock) {
                    answered[0] = true;
                    lock.notifyAll();
                }
            }
        });
        synchronized (lock) {
            while (!answered[0]) {
                try {
                    lock.wait(1000L);
                } catch (InterruptedException ignored) {
                    return;
                }
            }
        }
    }

    private static void writeAnr() {
        if (Debug.isDebuggerConnected()) {
            return;
        }
        Thread main = Looper.getMainLooper().getThread();
        String body = CrashCapture.dumpAllThreads(main);
        String fields = "elapsedMs=" + TIMEOUT_MS + "\n";
        CrashRecordWriter.write("anr", (int) main.getId(), main.getName(), fields, body);
    }
}
