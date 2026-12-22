package io.github.z905888415_beep.x300camerapro;

final class Options {
    static final String PREF = "x300_v24";
    static final String KEY = "selection";
    static final String MODEL_KEY = "model_name";
    static final int MODEL_MAX = 15;      // 相机的水印排版最多放 15 个字符
    static final String CAM = "com.android.camera";
    static final String TAG = "X300Fix";

    static final int PRO_VIDEO = 1;       // 专业拍照 & 专业录像 Pro V4 + Log LUT 修复 + 新版白平衡
    static final int HUMAN = 2;           // 人文街拍 3.5 Pro 工具栏
    static final int PHOTO_ULTRA = 4;     // 拍照/专业/人文 旗舰 & 电影胶片滤镜
    static final int PHOTO_CLASSIC = 8;   // 拍照/专业 城市/风景/经典隐藏滤镜 (19 款)
    static final int PORTRAIT_S60 = 16;   // S60 拍立得四色 + S60 人像滤镜 + Ultra 风光风格
    static final int VIDEO_LUT = 32;      // 录像 & 电影人像全量 22 款本机 LUT
    static final int WM_PRO = 64;         // 旗舰/蓝图/复古/旅拍/柔光环 V7 水印 (12 款，含 X500 同款坐标无框)
    static final int WM_COLLAB = 128;     // 联名限定 V7 水印 (罗小黑/光遇/迪士尼 2026×5)
    static final int WM_CAMPUS = 256;     // 高校限定 V7 水印 (13 款，可选)
    static final int FILM_STYLE = 512;    // 录像电影风格 Film Style 融合版 + 电影边框水印

    static final int RECOMMENDED = PRO_VIDEO | HUMAN | PHOTO_ULTRA | PORTRAIT_S60 | VIDEO_LUT | WM_PRO | WM_COLLAB;
    static final int AVAILABLE = PRO_VIDEO | HUMAN | PHOTO_ULTRA | PHOTO_CLASSIC | PORTRAIT_S60 | VIDEO_LUT | WM_PRO | WM_COLLAB | WM_CAMPUS | FILM_STYLE;

    static final String VALUE_PATTERN = "[1-9][0-9]{0,17}:[0-9]{1,5}";

    /** 水印机型文字：去掉首尾和多余空白、控制字符，超长截断；空串表示跟随手机。 */
    static String cleanModel(String s) {
        if (s == null) return "";
        String t = s.replaceAll("[\\p{Cntrl}\\s]+", " ").trim();
        if (t.length() <= MODEL_MAX) return t;
        int end = Character.isHighSurrogate(t.charAt(MODEL_MAX - 1)) ? MODEL_MAX - 1 : MODEL_MAX;
        return t.substring(0, end).trim();
    }

    static String pack(long rev, int bits) {
        return rev + ":" + (bits & AVAILABLE);
    }

    static int bits(String s) {
        if (s == null || !s.matches(VALUE_PATTERN)) return 0;
        int b = Integer.parseInt(s.substring(s.indexOf(':') + 1));
        return (b & ~AVAILABLE) == 0 ? b : 0;
    }
}
