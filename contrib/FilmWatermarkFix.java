package io.github.z905888415_beep.x300camerapro;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.RectF;
import android.hardware.camera2.CaptureResult;
import android.opengl.Matrix;
import android.os.Handler;
import android.util.Size;
import android.view.Surface;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;

/**
 * 电影风格视频水印（上下黑边 + 机型 / 风格 / 参数文字）。
 *
 * X300 相机里有开关、排版和编码尺寸，唯独没有真正作画的 VideoBorderWatermarkAddition 类，
 * AdditionManager 于是给出一个空实现，开关打开也没有任何画面。这里补上这个角色：
 * 录像会话开始时把相机输出接到相机自带的 PAGBorderWatermarkEffectEngine，再由引擎送进编码器；
 * 引擎原本用来画边框的 PAG 素材 X300 没有，所以边框由 BorderPainter 自己画。
 *
 * 驱动不认识的录像滤镜（见 {@link AppLook}）也借这条路上色：没开边框时引擎只上色，不加黑边。
 */
public final class FilmWatermarkFix {
    private static final String CAM = "com.android.camera.";
    private static final String ADD = CAM + "additionnew.";
    private static final String ENGINE = "com.vivo.mediaeffectsdk.motioneffect.camera.pagborderwatermark.";
    private static final String MISSING = ADD + "videoborderwatermark.VideoBorderWatermarkAddition";

    private static volatile Border active;
    /** The last session could not start the drawing engine, so frames reach the encoder without bars. */
    private static volatile boolean engineFailed;
    /** The current session feeds an encoder directly, so rebuilding it could put the engine in between. */
    private static volatile boolean direct;
    private static volatile boolean recording;
    /** Asks isFilmWatermarkOn() on behalf of code that only wants to know whether the engine makes the snapshot. */
    private static final ThreadLocal<Boolean> SNAPSHOT = new ThreadLocal<>();
    private static boolean installed;

    private FilmWatermarkFix() {}

    /** True when a look chosen now would miss the recording, and rebuilding the session would fix that. */
    static boolean canConnect() {
        return installed && direct && active == null && !recording;
    }

    /** True while the session still has the engine in between, as built for a look the app colours or for the bars. */
    static boolean connected() {
        return installed && active != null && !recording;
    }

    public static synchronized void install(final ClassLoader cl) {
        if (installed) return;
        try {
            Class.forName(MISSING, false, cl);
            Trace.i("film border: this camera already has its own");
            return;
        } catch (ClassNotFoundException expected) {
            // The gap this class fills.
        }
        try {
            final Api api = new Api(cl);

            Method create = Class.forName(ADD + "AdditionManager", false, cl)
                    .getDeclaredMethod("createAddition", String.class);
            XposedBridge.hookMethod(create, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    if (!MISSING.equals(p.args[0])) return;
                    try {
                        Object controller = XposedHelpers.getObjectField(p.thisObject, "mModuleController");
                        p.setResult(new Border(api, p.thisObject, controller).asAddition());
                        Trace.i("film border: addition supplied");
                    } catch (Throwable t) {
                        Trace.w("film border: addition unavailable: " + t);
                    }
                }
            });

            // Without its PAG file the effect stage would only fail on every frame; the engine passes frames through when it is null.
            final Field effect = api.renderClass.getDeclaredField("mEffectEngine");
            effect.setAccessible(true);
            XposedBridge.hookMethod(api.renderClass.getDeclaredMethod("create"), new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) throws Throwable {
                    Object unused = effect.get(p.thisObject);
                    effect.set(p.thisObject, null);
                    if (unused != null) XposedHelpers.callMethod(unused, "release");
                }
            });
            // Runs on the engine's GL thread, before the frame is read back for a snapshot and swapped to the encoder.
            XposedBridge.hookMethod(api.renderClass.getDeclaredMethod("process", long.class, int.class), new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    Border border = active;
                    if (border != null && border.render == p.thisObject && Boolean.TRUE.equals(p.getResult())) {
                        border.painter.draw();
                    }
                }
            });
            // Hands the finished frame to the output; the colours go on just before that.
            XposedBridge.hookMethod(api.renderClass.getDeclaredMethod("drawToSurface", int.class), new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    Border border = active;
                    if (border == null || border.render != p.thisObject || border.hdr) return;
                    p.args[0] = border.colours.paint((Integer) p.args[0], border.width, border.height, AppLook.now);
                }
            });
            makeRoomForBars(cl, api);
            snapshotsFromEngine(cl);
            installed = true;
            Trace.i("film border: ready");
        } catch (Throwable t) {
            Trace.w("film border: unavailable: " + t);
        }
    }

    /**
     * 相机有两种录制器：MediaCodec 那个（d9.h）会按水印加高画面，录像实际用的 MediaRecorder 那个（z8.f0）不会，
     * 于是上黑边和最上面一条画面被裁掉。配置编码器期间把尺寸临时加高，配完还原。
     */
    private static void makeRoomForBars(ClassLoader cl, final Api api) throws Exception {
        final Class<?> param = Class.forName(CAM + "mediacodec.api.VMediaEncoderParam", false, cl);
        final Class<?> bundle = Class.forName(CAM + "mediacodec.api.MultiMediaEncoderParam", false, cl);
        final Method bars = param.getDeclaredMethod("isArriFilmWatermarkOn");
        final Method children = bundle.getDeclaredMethod("getMediaEncoderParamList");
        final Field size = param.getDeclaredField("videoEncoderSize");
        size.setAccessible(true);
        Method configure = Class.forName("z8.f0", false, cl).getDeclaredMethod("e", param, boolean.class);
        XposedBridge.hookMethod(configure, new XC_MethodHook() {
            private final ThreadLocal<Object[]> raised = new ThreadLocal<>();
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                raised.remove();
                try {
                    Object video = p.args[0];
                    if (bundle.isInstance(video)) {
                        List<?> list = (List<?>) children.invoke(video);
                        if (list != null && !list.isEmpty()) video = list.get(0);
                    }
                    if (video == null || engineFailed || !Boolean.TRUE.equals(bars.invoke(video))) return;
                    Size old = (Size) size.get(video);
                    if (old == null) return;
                    int bar = (Integer) api.borderWidth.invoke(null, Math.max(old.getWidth(), old.getHeight()));
                    raised.set(new Object[]{video, old});
                    size.set(video, new Size(old.getWidth(), old.getHeight() + 2 * bar));
                    Trace.i("film border: encoder " + old + " -> " + size.get(video));
                } catch (Throwable t) {
                    Trace.w("film border: encoder size unchanged: " + t);
                }
            }
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                Object[] back = raised.get();
                if (back == null) return;
                raised.remove();
                try {
                    size.set(back[0], back[1]);
                } catch (Throwable t) {
                    Trace.w("film border: encoder size not restored: " + t);
                }
            }
        });
    }

    /**
     * 录像中拍照：相机只在开着电影边框时才从引擎取画面。只上色不加边框时也要走这条路，否则拍出来的照片没有滤镜。
     */
    private static void snapshotsFromEngine(ClassLoader cl) throws Exception {
        XC_MethodHook asking = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                SNAPSHOT.set(active != null);
            }
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                SNAPSHOT.remove();
            }
        };
        int hits = 0;
        for (String[] place : new String[][]{{"y9.b0", "w"}, {"y9.r0", "u"}}) {
            for (Method m : Class.forName(place[0], false, cl).getDeclaredMethods()) {
                if (!place[1].equals(m.getName()) || m.isBridge()) continue;
                XposedBridge.hookMethod(m, asking);
                hits++;
            }
        }
        XposedBridge.hookMethod(Class.forName(CAM + "setting.SettingDependManager", false, cl).getDeclaredMethod("isFilmWatermarkOn"),
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam p) {
                        if (Boolean.TRUE.equals(SNAPSHOT.get())) p.setResult(true);
                    }
                });
        if (hits != 2) Trace.w("look: snapshot hooks " + hits + "/2");
    }

    /** Camera classes used here, resolved once so a mismatch shows up at start instead of while recording. */
    private static final class Api {
        final Class<?> addition, managerApi, names, watermarkGet, recordType, imageType, orientationManager, threads;
        final Class<?> rotationGet, metadataListener, renderClass, captureListener, configBuilder, colorMode, effectType, utils;
        final Constructor<?> engine;
        final Method prepare, start, reset, release, takePicture, borderWidth;
        final Field engineRender, recordSize, recordSurface;

        Api(ClassLoader cl) throws Exception {
            addition = Class.forName(ADD + "api.IAddition", false, cl);
            managerApi = Class.forName(ADD + "api.IAdditionInnerManager", false, cl);
            names = Class.forName(ADD + "api.AdditionName", false, cl);
            watermarkGet = Class.forName(ADD + "api.watermark.WatermarkAdditionGet", false, cl);
            rotationGet = Class.forName(ADD + "api.imagerotation.ImageRotationAdditionGet", false, cl);
            metadataListener = Class.forName(ADD + "api.postdata.MetadataListener", false, cl);
            recordType = Class.forName(CAM + "constant.video.RecordType", false, cl);
            imageType = Class.forName(CAM + "utils.storageutils.storeentity.ImageType", false, cl);
            orientationManager = Class.forName(CAM + "globalclass.orientation.OrientationManager", false, cl);
            threads = Class.forName(CAM + "globalclass.ThreadManager", false, cl);
            utils = Class.forName(CAM + "utils.watermark.WatermarkUtils", false, cl);
            borderWidth = utils.getDeclaredMethod("getBoderderWidth", int.class);

            Class<?> session = Class.forName(CAM + "cameradevice.api.param.SessionParam", false, cl);
            recordSize = session.getField("recordSize");
            recordSurface = session.getField("recordSurface");

            renderClass = Class.forName(ENGINE + "render.PAGBorderWatermarkRender", false, cl);
            captureListener = Class.forName(ENGINE + "CaptureResultListener", false, cl);
            configBuilder = Class.forName(ENGINE + "PAGBorderWatermarkConfig$Builder", false, cl);
            colorMode = Class.forName(ENGINE + "ColorMode", false, cl);
            effectType = Class.forName("com.vivo.mediaeffectsdk.motioneffect.api.entity.effect.VMEffectType", false, cl);
            Class<?> type = Class.forName(ENGINE + "PAGBorderWatermarkEffectEngine", false, cl);
            engine = type.getConstructor(Context.class);
            prepare = type.getMethod("prepare", int.class, int.class, colorMode);
            start = type.getMethod("start", Class.forName(ENGINE + "PAGBorderWatermarkConfig", false, cl));
            reset = type.getMethod("reset");
            release = type.getMethod("release");
            takePicture = type.getMethod("takePicture", long.class, Handler.class, captureListener);
            engineRender = type.getDeclaredField("mRender");
            engineRender.setAccessible(true);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object constant(Class<?> type, String name) {
        return Enum.valueOf((Class<Enum>) type.asSubclass(Enum.class), name);
    }

    private static Object call(Object target, String name, Object... args) {
        return XposedHelpers.callMethod(target, name, args);
    }

    /** Answers the few calls the camera makes to the missing addition. */
    private static final class Border implements InvocationHandler {
        private final Api api;
        private final Object manager, controller;
        private final Object metadataTap;
        // Both hold objects of one GL context, so every engine gets new ones.
        volatile BorderPainter painter = new BorderPainter();
        volatile LookPainter colours = new LookPainter();
        volatile Object render;
        volatile int width, height;
        volatile boolean hdr;
        private Size sessionSize;
        private volatile CaptureResult latest;
        private Object engine;
        private boolean tapping;

        Border(Api api, Object manager, Object controller) {
            this.api = api;
            this.manager = manager;
            this.controller = controller;
            this.metadataTap = Proxy.newProxyInstance(api.addition.getClassLoader(), new Class<?>[]{api.metadataListener},
                    (proxy, m, args) -> {
                        if (m.getDeclaringClass() == Object.class) return identity(proxy, m, args);
                        if ("onMetadataCallback".equals(m.getName())) latest = (CaptureResult) args[1];
                        return empty(m.getReturnType());
                    });
        }

        Object asAddition() {
            return Proxy.newProxyInstance(api.addition.getClassLoader(), new Class<?>[]{api.addition}, this);
        }

        private static Object identity(Object proxy, Method m, Object[] args) {
            switch (m.getName()) {
                case "equals": return proxy == args[0];
                case "hashCode": return System.identityHashCode(proxy);
                default: return "X300FilmBorder@" + Integer.toHexString(System.identityHashCode(proxy));
            }
        }

        private static Object empty(Class<?> type) {
            if (type == boolean.class) return false;
            if (type == int.class) return 0;
            if (type == long.class) return 0L;
            if (type == float.class) return 0f;
            return null;
        }

        @Override
        public Object invoke(Object proxy, Method m, Object[] args) {
            if (m.getDeclaringClass() == Object.class) return identity(proxy, m, args);
            switch (m.getName()) {
                case "get": return args[1];
                case "getAdditionInnerManager": return api.managerApi.isInstance(manager) ? manager : null;
                case "handleAdditionCommand":
                case "handleModuleEvent":
                case "onStatePrepareRecording":
                case "onStateRecordingStopping":
                case "exit": break;
                default: return empty(m.getReturnType());
            }
            // The session command arrives from inside a method that hides the forced flags; isFilmWatermarkOn() needs them.
            StockRoute.suspend();
            try {
                switch (m.getName()) {
                    case "handleAdditionCommand": command((Object[]) args[0]); break;
                    case "handleModuleEvent": moduleEvent(args[0]); break;
                    case "onStatePrepareRecording": recording = true; rewind(); tapMetadata(true); break;
                    case "onStateRecordingStopping": recording = false; rewind(); tapMetadata(false); break;
                    default: recording = false; direct = false; tapMetadata(false); releaseEngine();
                }
            } catch (Throwable t) {
                Trace.w("film border: " + m.getName() + " failed", t);
            } finally {
                StockRoute.leave();
            }
            return empty(m.getReturnType());
        }

        private Object settings() {
            return call(controller, "getSettingManager");
        }

        private boolean depends(String question) {
            return Boolean.TRUE.equals(call(call(settings(), "getDependManager"), question));
        }

        private Object addition(String name) {
            return call(manager, "getAddition", constant(api.names, name));
        }

        private void command(Object[] args) throws Exception {
            if (args == null || args.length < 2 || !(args[0] instanceof Enum)) return;
            String name = ((Enum<?>) args[0]).name();
            if ("createSession".equals(name)) createSession(args[1]);
            else if ("capture".equals(name)) capture(args[1]);
        }

        private synchronized void createSession(Object session) throws Exception {
            releaseEngine();
            engineFailed = false;
            recording = false;
            boolean bars = depends("isFilmWatermarkOn");
            // Other recorders bring their own renderer and leave this empty.
            direct = !bars && api.recordSurface.get(session) != null;
            AppLook look = AppLook.current(settings());
            if (!bars && (look == null || !direct)) {
                Trace.i("film border: session " + api.recordSize.get(session) + " left to the driver, look="
                        + AppLook.selected(settings()) + " direct=" + direct);
                return;
            }
            engineFailed = true;
            Size size = (Size) api.recordSize.get(session);
            hdr = depends("isDolbyHdrOpen");
            painter = new BorderPainter();
            colours = new LookPainter();
            sessionSize = size;
            Object next = api.engine.newInstance(call(controller, "getContext"));
            render = api.engineRender.get(next);
            active = this;
            try {
                Surface input = (Surface) api.prepare.invoke(next, size.getWidth(), size.getHeight(),
                        constant(api.colorMode, hdr ? "HDR_10BIT_BT2020_HLG" : "SDR_8BIT"));
                if (input == null) throw new IllegalStateException("engine gave no input surface");
                api.recordSurface.set(session, input);
                engine = next;
            } finally {
                if (engine == null) {
                    active = null;
                    render = null;
                    api.release.invoke(next);
                }
            }
            engineFailed = false;
            Trace.i("film border: session " + size + " bars=" + bars + " hdr=" + hdr + " look=" + look);
        }

        private synchronized void rewind() throws Exception {
            if (engine != null) api.reset.invoke(engine);
        }

        private synchronized void releaseEngine() throws Exception {
            Object old = engine;
            engine = null;
            render = null;
            if (active == this) active = null;
            if (old != null) api.release.invoke(old);
        }

        private void moduleEvent(Object event) throws Exception {
            Object type = call(event, "g");
            if (!(type instanceof Enum)
                    || !"EVENT_MODULE_MEDIA_ENCODER_PREPARED_COMPLETE".equals(((Enum<?>) type).name())) return;
            boolean bars = depends("isFilmWatermarkOn");
            if (bars || engine != null) startRecording((Surface) call(event, "a", 0), bars);
            else Trace.i("film border: recording straight from the driver, look=" + AppLook.selected(settings()));
        }

        private synchronized void startRecording(Surface encoder, boolean bars) throws Exception {
            if (engine == null || encoder == null) {
                Trace.w("film border: encoder ready but engine=" + engine + " surface=" + encoder);
                return;
            }
            Object settings = settings();
            Size size = bars ? (Size) call(call(settings, "getSettingCharacteristics"), "getPictureSize") : sessionSize;
            int width = size.getWidth(), bar = bars ? (Integer) api.borderWidth.invoke(null, width) : 0;
            int height = size.getHeight() + 2 * bar;
            int held = heldAngle();
            this.width = width;
            this.height = height;
            AppLook.now = AppLook.current(settings);
            Bitmap bottom = !bars ? null
                    : BorderPainter.bottomBar(text("Left"), text("Center"), text("Right"), modelText(settings), width, bar);
            painter.configure(bottom, width, height, bar, held == 90 || held == 180, hdr ? 0.75f : 1f);

            // The engine stretches its input over the whole output, so undo that vertically; camera frames also start at the top row.
            float[] picture = new float[16], output = new float[16];
            Matrix.setIdentityM(output, 0);
            Matrix.setIdentityM(picture, 0);
            Matrix.translateM(picture, 0, 0.5f, 0.5f, 0);
            Matrix.scaleM(picture, 0, 1, -height / (float) size.getHeight(), 1);
            Matrix.translateM(picture, 0, -0.5f, -0.5f, 0);

            Object config = api.configBuilder.getConstructor().newInstance();
            call(config, "setOutputSurface", encoder);
            call(config, "setOutputSize", width, height);
            // build() insists on a path; nothing opens it because the effect stage is off.
            api.configBuilder.getMethod("setEffect", android.content.res.AssetManager.class, String.class, api.effectType)
                    .invoke(config, null, "x300-film-border", constant(api.effectType, "THEME"));
            call(config, "setVideoViewportRect", new RectF(0, bar, width, height - bar));
            call(config, "setTransformMatrix", (Object) picture);
            call(config, "setOutputMatrix", (Object) output);
            call(config, "setUseHdrColorSpace", hdr);
            api.start.invoke(engine, call(config, "build"));
            Trace.i("film border: recording " + width + "x" + height + " bar=" + bar + " held=" + held + " look=" + AppLook.now);
        }

        private int heldAngle() {
            try {
                Object angle = call(addition("ImageRotationAddition"), "get",
                        constant(api.rotationGet, "getDeviceOrientation"), 0);
                if (angle instanceof Integer) return (Integer) angle;
            } catch (Throwable ignored) {
                // The orientation sensor below gives the same answer.
            }
            return deviceAngle();
        }

        private int deviceAngle() {
            return (Integer) call(XposedHelpers.callStaticMethod(api.orientationManager, "instance"), "getDeviceOrientation");
        }

        private Bitmap text(String side) {
            try {
                Method get = api.addition.getMethod("get", Object.class, Object.class, Object[].class);
                return (Bitmap) get.invoke(addition("WatermarkAddition"),
                        constant(api.watermarkGet, "getVideoBorderBottom" + side + "Bitmap"), null,
                        new Object[]{constant(api.recordType, "NORMAL_RECORDER")});
            } catch (Throwable t) {
                Trace.w("film border: no " + side + " text: " + t);
                return null;
            }
        }

        private String modelText(Object settings) {
            try {
                Object front = call(call(settings, "getCurrentCameraId"), "isFront");
                return (String) call(XposedHelpers.callStaticMethod(api.utils, "generateLogoText", front), "getFullName");
            } catch (Throwable t) {
                return null;
            }
        }

        private void tapMetadata(boolean on) throws Exception {
            if (on == tapping || (on && engine == null && !depends("isFilmWatermarkOn"))) return;
            call(addition("PostDataAddition"), on ? "addListener" : "removeListener", metadataTap);
            tapping = on;
            if (!on) latest = null;
        }

        /** 录像中拍照：从带边框的画面取一帧，交回相机自己的存图流程。 */
        private synchronized void capture(final Object request) throws Exception {
            if (engine == null && !depends("isFilmWatermarkOn")) return;
            final Object bundle = request.getClass().getMethod("getStorageBundle").invoke(request);
            if (bundle == null) return;
            if (engine == null) {
                giveUp(bundle, "no engine");
                return;
            }
            if (latest != null) call(bundle, "j1", latest);
            call(bundle, "d1", constant(api.imageType, "BITMAP"));
            call(bundle, "r", deviceAngle());
            Object listener = Proxy.newProxyInstance(api.addition.getClassLoader(), new Class<?>[]{api.captureListener},
                    (proxy, m, args) -> {
                        if (m.getDeclaringClass() == Object.class) return identity(proxy, m, args);
                        try {
                            if ("onCaptureResult".equals(m.getName())) save(request, bundle, args[0]);
                            else giveUp(bundle, String.valueOf(args[1]));
                        } catch (Throwable t) {
                            Trace.w("film border: snapshot failed", t);
                            giveUp(bundle, t.toString());
                        }
                        return null;
                    });
            Handler saver = (Handler) XposedHelpers.callStaticMethod(api.threads, "imageSaveHandler");
            api.takePicture.invoke(engine, (Long) call(bundle, "K"), saver, listener);
        }

        private void save(Object request, Object bundle, Object frame) {
            boolean tenBit = "RGBA_1010102".equals(String.valueOf(XposedHelpers.getObjectField(frame, "format")));
            Bitmap picture = BorderPainter.snapshot((byte[]) XposedHelpers.getObjectField(frame, "data"),
                    (Integer) XposedHelpers.getObjectField(frame, "width"),
                    (Integer) XposedHelpers.getObjectField(frame, "height"), tenBit);
            call(bundle, "O0", picture);
            call(call(controller, "getISaveManager"), "enqueueNonVifSavingRequest", request);
        }

        private void giveUp(Object bundle, String why) {
            Trace.w("film border: snapshot dropped: " + why);
            call(call(controller, "getISaveManager"), "removePhotoSavingRequest", (Long) call(bundle, "b"));
        }
    }
}
