package dev.kaede.pixelboard;

import android.content.Context;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import io.github.libxposed.api.XposedModule;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

/** PixelBoard 1.4.2 extension entry points. Obfuscated contracts are scoped to the inspected APK. */
final class ExtensionHooks {
    private static final String LIB = "com.google.android.libraries.inputmethod.";
    private static final String APP = "com.google.android.apps.inputmethod.libs.";
    private final XposedModule module;
    private final ClassLoader loader;
    private ExtensionHooks(XposedModule module, ClassLoader loader) {
        this.module = module;
        this.loader = loader;
    }

    interface Setup { void run() throws ReflectiveOperationException; }
    interface Handler { void run(Object self, List<?> args, Object result) throws ReflectiveOperationException; }
    private static boolean attempt(Setup setup) {
        try { setup.run(); return true; }
        catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) { return false; }
    }

    static void install(XposedModule module, Context context, ClassLoader loader, String version) {
        ExtensionHooks h = new ExtensionHooks(module, loader);
        boolean modern = "18.8.4.1022711984-release-arm64-v8a".equals(version);
        boolean inspected = modern || "18.6.9.1002251336-release-arm64-v8a".equals(version);
        boolean layout = attempt(h::layout);
        boolean motion = attempt(h::motion);
        boolean preview = inspected && attempt(() -> h.translate(modern));
        boolean chunks = inspected && attempt(() -> LongTranslation.install(module,loader,modern));
        boolean recent = inspected && attempt(() -> HistoryHooks.recent(module,loader,modern));
        boolean undo = inspected && attempt(() -> HistoryHooks.undo(module,loader,modern));
        boolean clear = inspected && attempt(() -> h.clipboard(modern));
        boolean shots = inspected && attempt(() -> h.screenshots(modern, context));
        boolean themes = inspected && attempt(() -> ThemePicker.install(module, loader, modern));
        CloudRuntimeStatus.send(context, "EXTENSIONS", "layout="+layout+" motion="+motion
                +" recent="+recent+" undo="+undo+" translate="+preview+" clear="+clear+" chunks="+chunks+" screenshots="+shots+" themes="+themes);
    }

    private Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName(name, false, loader);
    }

    private void after(Method method, Handler handler) {
        module.hook(method).intercept(chain -> {
            Object result = chain.proceed();
            try { handler.run(chain.getThisObject(), chain.getArgs(), result); }
            catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {}
            return result;
        });
    }

    private void layout() throws ReflectiveOperationException {
        Class<?>[] shape = {boolean.class, int.class, int.class, int.class, int.class};
        after(type(LIB+"widgets.SoftKeyboardView").getDeclaredMethod("onLayout", shape), (self,a,r) -> {
            if (!FeatureConfig.enabled(UpstreamFeature.EXPRESSIVE)) return;
            GboardKeyboardAppearanceRuntime.onKeyboardLayout((View)self);
            GboardExpressiveLookRuntime.onKeyboardView((View)self);
        });
        attempt(() -> after(type(LIB+"companionwidget.widget.WidgetSoftKeyboardView")
                .getDeclaredMethod("onLayout",shape), (self,a,r) ->
                GboardExpressiveLookRuntime.onCompanionWidget((View)self)));
        attempt(() -> after(type(LIB+"accesspoint.widget.AccessPointsPanelV2")
                .getDeclaredMethod("onVisibilityChanged", View.class, int.class), (self,a,r) -> {
            if (FeatureConfig.enabled(UpstreamFeature.EXPRESSIVE))
                GboardKeyboardAppearanceRuntime.onFeaturesMenuVisibilityChanged((View) self);
        }));
    }

    private void motion() throws ReflectiveOperationException {
        Class<?> key = type(LIB+"widgets.SoftKeyView");
        after(key.getMethod("setPressed",boolean.class), (self,a,r) -> {
            if (key.isInstance(self) && FeatureConfig.enabled(UpstreamFeature.BOUNCE))
                GboardExpressiveLookRuntime.onSoftKeyPressed((View)self,(Boolean)a.get(0));
        });
        for (Method m : type(LIB+"popup.BasicPopupView").getDeclaredMethods()) {
            if (java.util.Arrays.equals(m.getParameterTypes(), new Class<?>[]{
                    type(LIB+"widgets.SoftKeyboardView"), View.class, float.class, float.class,
                    type(LIB+"metadata.ActionDef"), int[].class, boolean.class}))
                after(m,(self,a,r) -> GboardExpressiveLookRuntime.onPopupView((View)self));
        }
    }

    private void translate(boolean modern) throws ReflectiveOperationException {
        Class<?> keyboard = type(APP+"translate.TranslateKeyboard"), ext = type(modern ? "kmd" : "kfp");
        Method current = ext.getDeclaredMethod(modern ? "G" : "c");
        if (current.getReturnType() != keyboard) throw new NoSuchMethodException();
        current.setAccessible(true);
        after(keyboard.getDeclaredMethod(modern ? "E" : "G",EditorInfo.class), (self,a,r) ->
                GboardTranslateClipboardRuntime.setEditorInfo(self,(EditorInfo)a.get(0)));
        after(keyboard.getDeclaredMethod("f"), (self,a,r) -> GboardTranslateClipboardRuntime.onClose(self));
        module.hook(ext.getDeclaredMethod(modern ? "al" : "ak", CharSequence.class)).intercept(chain -> {
            if (GboardTranslateClipboardRuntime.previewReceiver(chain.getThisObject(),
                    (CharSequence)chain.getArgs().get(0)) == null) return null;
            return chain.proceed();
        });
        module.hook(ext.getDeclaredMethod(modern ? "K" : "I", CharSequence.class)).intercept(chain -> {
            if (GboardTranslateClipboardRuntime.commitReceiver(chain.getThisObject()) == null) return null;
            return chain.proceed();
        });
        after(ext.getDeclaredMethod("u", Map.class, type(modern ? "ojy" : "oax")), (self,a,r) -> {
            Object board = current.invoke(self);
            if (board == null) return;
            if (FeatureConfig.enabled(UpstreamFeature.TRANSLATE))
                GboardTranslateClipboardRuntime.onOpen(self, board, modern ? "K" : "I");
            else GboardTranslateClipboardRuntime.onClose(board);
        });
    }

    private void clipboard(boolean modern) throws ReflectiveOperationException {
        Class<?> board = type(APP+"clipboard.ClipboardKeyboard"), section = type(modern ? "qgl" : "pwj");
        Method header = type(LIB+"keyboard.impl.Keyboard").getDeclaredMethod(modern ? "eW" : "eM",section);
        header.setAccessible(true);
        var top = section.getDeclaredField("a");
        top.setAccessible(true);
        if (board.getDeclaredField("c").getType()!=type(modern ? "fse" : "fob")
                || type(modern ? "fse" : "fob").getDeclaredField("n").getType()!=List.class
                || type(modern ? "frb" : "fmy").getDeclaredField("d").getType()!=long.class
                || type(modern ? "frb" : "fmy").getDeclaredMethod("n").getReturnType()!=boolean.class)
            throw new NoSuchFieldException();
        board.getDeclaredMethod(modern ? "ap" : "W", android.util.SparseArray.class, boolean.class);
        GboardClipboardClearRuntime.configure(modern ? "c|n|d|n|ap|gO" : "c|n|d|n|W|gC");
        after(board.getDeclaredMethod(modern ? "Q" : "M", int.class, int.class), (self,a,r) -> {
            if (FeatureConfig.enabled(UpstreamFeature.CLEAR))
                GboardClipboardClearRuntime.onClipboardViewStateChanged(self, (Integer)a.get(0));
        });
        Class<?> adapter = type(modern ? "fse" : "fob");
        var owner = adapter.getDeclaredField("w");
        if (owner.getType() != board) throw new NoSuchFieldException();
        owner.setAccessible(true);
        after(adapter.getDeclaredMethod("M",boolean.class), (self,a,r) -> {
            if (FeatureConfig.enabled(UpstreamFeature.CLEAR))
                GboardClipboardClearRuntime.onClipboardDataUpdated(owner.get(self));
        });
        after(board.getDeclaredMethod("e",EditorInfo.class,Object.class), (self,a,r) -> {
            if (FeatureConfig.enabled(UpstreamFeature.CLEAR))
                GboardClipboardClearRuntime.onClipboardActivated(self,(View)header.invoke(self,top.get(null)));
        });
    }

    private void screenshots(boolean modern, Context context) throws ReflectiveOperationException {
        Class<?> handler = type(modern ? "fsn" : "fok");
        var observer = handler.getDeclaredField("p");
        if (observer.getType() != android.database.ContentObserver.class) throw new NoSuchFieldException();
        observer.setAccessible(true);
        module.hook(handler.getDeclaredMethod(modern ? "s" : "n")).intercept(chain -> {
            try {
                if (observer.get(chain.getThisObject()) instanceof android.database.ContentObserver current)
                    GboardScreenshotClipboardRuntime.stopWatching(current);
            } catch (ReflectiveOperationException | RuntimeException ignored) {}
            return chain.proceed();
        });
        after(handler.getDeclaredMethod(modern ? "v" : "q",boolean.class), (self,a,r) -> {
            if (FeatureConfig.screenshot() && observer.get(self) instanceof android.database.ContentObserver current)
                GboardScreenshotClipboardRuntime.startWatching(context,current);
        });
    }
}
