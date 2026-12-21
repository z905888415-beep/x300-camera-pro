package de.robv.android.xposed;
import java.lang.reflect.Member;
public final class XposedBridge {
 public static native XC_MethodHook.Unhook hookMethod(Member member,XC_MethodHook h);
 public static native java.util.Set<XC_MethodHook.Unhook> hookAllMethods(Class<?> type,String name,XC_MethodHook h);
 public static native void log(String s);
}
