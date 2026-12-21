package de.robv.android.xposed;
import java.lang.reflect.Member;
public abstract class XC_MethodHook {
 protected void beforeHookedMethod(MethodHookParam p) throws Throwable {}
 protected void afterHookedMethod(MethodHookParam p) throws Throwable {}
 public class Unhook {}
 public static final class MethodHookParam {
   public Member method;
   public Object thisObject; public Object[] args;
   public native Object getResult(); public native void setResult(Object r);
   public native boolean hasThrowable(); public native Throwable getThrowable();
 }
}
