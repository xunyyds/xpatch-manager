package io.xpatch.hook;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Member;

public abstract class XpHook {

    public interface XpCallback {
        void onHook(XpParam xpParam) throws Throwable;
    }

    public static abstract class XpUnhook {
        public abstract Member getTarget();

        public abstract void unhook();
    }

    public abstract void deopt(Member member) throws UnsupportedOperationException;

    public abstract boolean hook(Member member);

    public abstract Object invoke(Member member, Object obj, Object... objArr) throws IllegalAccessException, IllegalArgumentException, InvocationTargetException;

    public static XpUnhook doHook(Member member, int i, XpCallback xpCallback) {
        return null;
    }

    public static Object invoke0(Member member, Object obj, Object... objArr) throws IllegalAccessException, IllegalArgumentException, InvocationTargetException {
        return null;
    }

    public static Object invoke0(Member member, int i, Object obj, Object... objArr) throws IllegalAccessException, IllegalArgumentException, InvocationTargetException {
        return null;
    }

    public static void deopt0(Member member) throws UnsupportedOperationException {
    }

    public static void setXpHook(XpHook xpHook) {
    }

    public static String normalizeLogModulePackage(String str) {
        return str;
    }

    public static void log0(String str, String second) {
    }

    public static void logModule0(String str, String second, String third) {
    }

    public static abstract class XpParam {
        public Object[] args;
        public Object[] context;
        public Member member;
        public Member target;
        public Object this0;

        public abstract Object getResult();

        public abstract Throwable getThrowable();

        protected abstract Object invokeOriginalMethod() throws Throwable;

        public abstract void setResult(Object obj);

        public abstract void setThrowable(Throwable th);

        public final Object proceed() throws Throwable {
            return invokeOriginalMethod();
        }

        public final boolean isSkipped() {
            return false;
        }

        protected final void setSkipped(boolean z) {
        }

        protected final void markResolved() {
        }

        public final boolean isResolved() {
            return false;
        }
    }
}
