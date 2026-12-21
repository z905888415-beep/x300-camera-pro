package de.robv.android.xposed;
public final class XSharedPreferences {
 public XSharedPreferences(String pkg,String name){}
 public native void reload();
 public native String getString(String key,String def);
 public native java.io.File getFile();
}
