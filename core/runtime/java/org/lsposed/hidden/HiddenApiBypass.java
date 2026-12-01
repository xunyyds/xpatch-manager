package org.lsposed.hidden;

import android.util.Log;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import sun.misc.Unsafe;

public final class HiddenApiBypass {
    private static final String TAG = "HiddenApiBypass";
    private static final long artFieldBias;
    private static final long artFieldSize;
    private static final long artMethodBias;
    private static final long artMethodSize;
    private static final long artOffset;
    private static final long classOffset;
    private static final long iFieldOffset;
    private static final long methodOffset;
    private static final long methodsOffset;
    private static final long sFieldOffset;
    private static final Unsafe unsafe;

    static {
        long jObjectFieldOffset;
        long jObjectFieldOffset2;
        try {
            Unsafe unsafe2 = (Unsafe) Unsafe.class.getDeclaredMethod("getUnsafe", new Class[0]).invoke(null, new Object[0]);
            unsafe = unsafe2;
            CoreOjClassLoader coreOjClassLoader = new CoreOjClassLoader();
            Class<?> clsLoadClass = coreOjClassLoader.loadClass(Executable.class.getName());
            Class<?> clsLoadClass2 = coreOjClassLoader.loadClass(MethodHandle.class.getName());
            Class<?> clsLoadClass3 = coreOjClassLoader.loadClass(Class.class.getName());
            methodOffset = unsafe2.objectFieldOffset(clsLoadClass.getDeclaredField("artMethod"));
            classOffset = unsafe2.objectFieldOffset(clsLoadClass.getDeclaredField("declaringClass"));
            artOffset = unsafe2.objectFieldOffset(clsLoadClass2.getDeclaredField("artFieldOrMethod"));
            try {
                jObjectFieldOffset = unsafe2.objectFieldOffset(clsLoadClass3.getDeclaredField("fields"));
                jObjectFieldOffset2 = jObjectFieldOffset;
            } catch (NoSuchFieldException ignored) {
                Unsafe unsafe3 = unsafe;
                jObjectFieldOffset = unsafe3.objectFieldOffset(clsLoadClass3.getDeclaredField("iFields"));
                jObjectFieldOffset2 = unsafe3.objectFieldOffset(clsLoadClass3.getDeclaredField("sFields"));
            }
            iFieldOffset = jObjectFieldOffset;
            sFieldOffset = jObjectFieldOffset2;
            Unsafe unsafe4 = unsafe;
            long jObjectFieldOffset3 = unsafe4.objectFieldOffset(clsLoadClass3.getDeclaredField("methods"));
            methodsOffset = jObjectFieldOffset3;
            Method declaredMethod = Helper.NeverCall.class.getDeclaredMethod("a", new Class[0]);
            Method declaredMethod2 = Helper.NeverCall.class.getDeclaredMethod("b", new Class[0]);
            declaredMethod.setAccessible(true);
            declaredMethod2.setAccessible(true);
            MethodHandle methodHandleUnreflect = MethodHandles.lookup().unreflect(declaredMethod);
            MethodHandle methodHandleUnreflect2 = MethodHandles.lookup().unreflect(declaredMethod2);
            long j = artOffset;
            long offset2 = unsafe4.getLong(methodHandleUnreflect, j);
            long offset3 = unsafe4.getLong(methodHandleUnreflect2, j);
            long offset4 = unsafe4.getLong(Helper.NeverCall.class, jObjectFieldOffset3);
            long offset5 = offset3 - offset2;
            artMethodSize = offset5;
            artMethodBias = (offset2 - offset4) - offset5;
            Field declaredField = Helper.NeverCall.class.getDeclaredField("i");
            Field declaredField2 = Helper.NeverCall.class.getDeclaredField("j");
            declaredField.setAccessible(true);
            declaredField2.setAccessible(true);
            MethodHandle methodHandleUnreflectGetter = MethodHandles.lookup().unreflectGetter(declaredField);
            MethodHandle methodHandleUnreflectGetter2 = MethodHandles.lookup().unreflectGetter(declaredField2);
            long offset6 = unsafe4.getLong(methodHandleUnreflectGetter, j);
            long offset7 = unsafe4.getLong(methodHandleUnreflectGetter2, j);
            long offset8 = unsafe4.getLong(Helper.NeverCall.class, jObjectFieldOffset);
            artFieldSize = offset7 - offset6;
            artFieldBias = offset6 - offset8;
        } catch (ReflectiveOperationException e) {
            Log.e(TAG, "Initialize error", e);
            throw new ExceptionInInitializerError(e);
        }
    }

    public static Object newInstance(Class<?> cls, Object... objArr) throws IllegalAccessException, NoSuchMethodException, InstantiationException, InvocationTargetException {
        Method declaredMethod = Helper.InvokeStub.class.getDeclaredMethod("invoke", Object[].class);
        Constructor declaredConstructor = Helper.InvokeStub.class.getDeclaredConstructor(Object[].class);
        declaredConstructor.setAccessible(true);
        Unsafe unsafe2 = unsafe;
        long j = unsafe2.getLong(cls, methodsOffset);
        if (j == 0) {
            throw new NoSuchMethodException("Cannot find matching constructor");
        }
        int i = unsafe2.getInt(j);
        for (int index2 = 0; index2 < i; index2++) {
            long offset2 = (((long) index2) * artMethodSize) + j + artMethodBias;
            Unsafe unsafe3 = unsafe;
            long offset3 = methodOffset;
            unsafe3.putLong(declaredMethod, offset3, offset2);
            if ("<init>".equals(declaredMethod.getName())) {
                unsafe3.putLong(declaredConstructor, offset3, offset2);
                unsafe3.putObject(declaredConstructor, classOffset, cls);
                if (Helper.checkArgsForInvokeMethod(declaredConstructor.getParameterTypes(), objArr)) {
                    return declaredConstructor.newInstance(objArr);
                }
            }
        }
        throw new NoSuchMethodException("Cannot find matching constructor");
    }

    public static Object invoke(Class<?> cls, Object obj, String str, Object... objArr) throws IllegalAccessException, NoSuchMethodException, InvocationTargetException {
        if (obj != null && !cls.isInstance(obj)) {
            throw new IllegalArgumentException("this object is not an instance of the given class");
        }
        Method declaredMethod = Helper.InvokeStub.class.getDeclaredMethod("invoke", Object[].class);
        declaredMethod.setAccessible(true);
        Unsafe unsafe2 = unsafe;
        long j = unsafe2.getLong(cls, methodsOffset);
        if (j == 0) {
            throw new NoSuchMethodException("Cannot find matching method");
        }
        int i = unsafe2.getInt(j);
        for (int index2 = 0; index2 < i; index2++) {
            unsafe.putLong(declaredMethod, methodOffset, (((long) index2) * artMethodSize) + j + artMethodBias);
            if (str.equals(declaredMethod.getName()) && Helper.checkArgsForInvokeMethod(declaredMethod.getParameterTypes(), objArr)) {
                return declaredMethod.invoke(obj, objArr);
            }
        }
        throw new NoSuchMethodException("Cannot find matching method");
    }

    public static List<Executable> getDeclaredMethods(Class<?> cls) {
        if (cls.isPrimitive() || cls.isArray()) {
            return Collections.emptyList();
        }
        try {
            Method declaredMethod = Helper.NeverCall.class.getDeclaredMethod("a", new Class[0]);
            declaredMethod.setAccessible(true);
            MethodHandle methodHandleUnreflect = MethodHandles.lookup().unreflect(declaredMethod);
            Unsafe unsafe2 = unsafe;
            long j = unsafe2.getLong(cls, methodsOffset);
            if (j == 0) {
                return Collections.emptyList();
            }
            int i = unsafe2.getInt(j);
            ArrayList arrayList = new ArrayList(i);
            for (int index2 = 0; index2 < i; index2++) {
                unsafe.putLong(methodHandleUnreflect, artOffset, (((long) index2) * artMethodSize) + j + artMethodBias);
                arrayList.add((Executable) MethodHandles.reflectAs(Executable.class, methodHandleUnreflect));
            }
            return arrayList;
        } catch (IllegalAccessException | NoSuchMethodException ignored) {
            return Collections.emptyList();
        }
    }

    public static Method getDeclaredMethod(Class<?> cls, String str, Class<?>... clsArr) throws NoSuchMethodException {
        for (Executable executable : getDeclaredMethods(cls)) {
            if (executable.getName().equals(str) && (executable instanceof Method)) {
                Class<?>[] parameterTypes = executable.getParameterTypes();
                if (parameterTypes.length == clsArr.length) {
                    for (int i = 0; i < clsArr.length; i++) {
                        if (clsArr[i] == parameterTypes[i]) {
                        }
                    }
                    return (Method) executable;
                }
                continue;
            }
        }
        throw new NoSuchMethodException("Cannot find matching method");
    }

    public static Constructor<?> getDeclaredConstructor(Class<?> cls, Class<?>... clsArr) throws NoSuchMethodException {
        for (Executable executable : getDeclaredMethods(cls)) {
            if (executable instanceof Constructor) {
                Class<?>[] parameterTypes = executable.getParameterTypes();
                if (parameterTypes.length == clsArr.length) {
                    for (int i = 0; i < clsArr.length; i++) {
                        if (clsArr[i] == parameterTypes[i]) {
                        }
                    }
                    return (Constructor) executable;
                }
                continue;
            }
        }
        throw new NoSuchMethodException("Cannot find matching constructor");
    }

    public static List<Field> getInstanceFields(Class<?> cls) {
        if (cls.isPrimitive() || cls.isArray()) {
            return Collections.emptyList();
        }
        try {
            Field declaredField = Helper.NeverCall.class.getDeclaredField("i");
            declaredField.setAccessible(true);
            MethodHandle methodHandleUnreflectGetter = MethodHandles.lookup().unreflectGetter(declaredField);
            Unsafe unsafe2 = unsafe;
            long j = unsafe2.getLong(cls, iFieldOffset);
            if (j == 0) {
                return Collections.emptyList();
            }
            int i = unsafe2.getInt(j);
            ArrayList arrayList = new ArrayList(i);
            for (int index2 = 0; index2 < i; index2++) {
                unsafe.putLong(methodHandleUnreflectGetter, artOffset, (((long) index2) * artFieldSize) + j + artFieldBias);
                Field field = (Field) MethodHandles.reflectAs(Field.class, methodHandleUnreflectGetter);
                if (!Modifier.isStatic(field.getModifiers())) {
                    arrayList.add(field);
                }
            }
            return arrayList;
        } catch (IllegalAccessException | NoSuchFieldException ignored) {
            return Collections.emptyList();
        }
    }

    public static List<Field> getStaticFields(Class<?> cls) {
        if (cls.isPrimitive() || cls.isArray()) {
            return Collections.emptyList();
        }
        try {
            Field declaredField = Helper.NeverCall.class.getDeclaredField("s");
            declaredField.setAccessible(true);
            MethodHandle methodHandleUnreflectGetter = MethodHandles.lookup().unreflectGetter(declaredField);
            Unsafe unsafe2 = unsafe;
            long j = unsafe2.getLong(cls, sFieldOffset);
            if (j == 0) {
                return Collections.emptyList();
            }
            int i = unsafe2.getInt(j);
            ArrayList arrayList = new ArrayList(i);
            for (int index2 = 0; index2 < i; index2++) {
                unsafe.putLong(methodHandleUnreflectGetter, artOffset, (((long) index2) * artFieldSize) + j + artFieldBias);
                Field field = (Field) MethodHandles.reflectAs(Field.class, methodHandleUnreflectGetter);
                if (Modifier.isStatic(field.getModifiers())) {
                    arrayList.add(field);
                }
            }
            return arrayList;
        } catch (IllegalAccessException | NoSuchFieldException ignored) {
            return Collections.emptyList();
        }
    }
}
