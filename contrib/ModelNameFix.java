package io.github.z905888415_beep.x300camerapro;

import android.util.Log;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * 水印里的机型文字。相机本来读系统属性 ro.vivo.market.name，没有编辑入口；这里只替换水印的取值，
 * 不改系统属性、EXIF 和相机其他地方的机型判断。
 */
public final class ModelNameFix {
    private static final String TAG = "X300Fix";
    private static final String BRAND = "vivo";
    private static boolean installed;

    private ModelNameFix() {}

    static boolean isBranded(String model) {
        return model.regionMatches(true, 0, BRAND + " ", 0, BRAND.length() + 1);
    }

    /** 罗小黑等照片水印实际画出来的样子：品牌标是图片，固定为 vivo。 */
    static String shown(String model) {
        return isBranded(model) ? model : BRAND + " " + model;
    }

    public static synchronized void install(ClassLoader cl, final String model) {
        if (installed || model == null || model.isEmpty()) return;
        try {
            Class<?> utils = Class.forName("com.android.camera.utils.watermark.WatermarkUtils", false, cl);
            final Constructor<?> logo = Class.forName("com.android.camera.utils.watermark.WMLogo", false, cl)
                    .getConstructor(String.class);
            final Field title = logo.getDeclaringClass().getDeclaredField("title");
            final Field product = logo.getDeclaringClass().getDeclaredField("product");
            title.setAccessible(true);
            product.setAccessible(true);
            // The camera cuts the text at the first space and draws the first word as the vivo logo picture,
            // so "iPhone Duo" would lose "iPhone". Without the brand in front, keep the whole text as the model.
            final boolean branded = isBranded(model);
            Method text = utils.getDeclaredMethod("generateLogoText", boolean.class);
            // Read once by the class initializer into LOGO_LIMIT_NAME, so it has to be hooked before first use.
            Method limited = utils.getDeclaredMethod("getLogoLimitName");
            XposedBridge.hookMethod(text, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) throws Throwable {
                    Object parts = logo.newInstance(model);
                    if (!branded) {
                        title.set(parts, BRAND);
                        product.set(parts, model);
                    }
                    p.setResult(parts);
                }
            });
            XposedBridge.hookMethod(limited, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    p.setResult(model);
                }
            });
            installed = true;
            Log.i(TAG, "watermark model text = " + model);
        } catch (Throwable t) {
            Log.w(TAG, "watermark model text unchanged: " + t);
        }
    }
}
