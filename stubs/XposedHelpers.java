package de.robv.android.xposed;
public final class XposedHelpers {
 public static native Object getObjectField(Object o,String name);
 public static native Object callMethod(Object o,String name,Object... args);
 public static native Object callStaticMethod(Class<?> type,String name,Object... args);
}
