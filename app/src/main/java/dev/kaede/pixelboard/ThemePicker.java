package dev.kaede.pixelboard;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.Toast;
import io.github.libxposed.api.XposedModule;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.WeakHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

/** Attach only to the Gboard theme listing. All file IO runs outside the IME thread. */
final class ThemePicker {
    private static final int REQUEST = 0x4a39;
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final HashSet<Method> hooked = new HashSet<>();
    private static final WeakHashMap<Activity, Boolean> pending = new WeakHashMap<>();
    private static Method preferences, read, write;

    static void install(XposedModule module, ClassLoader loader, boolean modern) throws ReflectiveOperationException {
        Class<?> store = loader.loadClass(modern ? "cgm" : "cei");
        preferences = loader.loadClass(modern ? "qzo" : "qpn").getDeclaredMethod("I",Context.class);
        read = store.getDeclaredMethod("d",String.class,String.class);
        write = store.getDeclaredMethod("i",String.class,String.class);
        for (Method method : new Method[]{preferences,read,write}) method.setAccessible(true);
        Class<?> fragment = loader.loadClass("com.google.android.apps.inputmethod.libs.theme.listing.ThemeListingFragment");
        module.hook(fragment.getDeclaredMethod("J", android.view.LayoutInflater.class,
                android.view.ViewGroup.class, android.os.Bundle.class)).intercept(chain -> {
            Object result = chain.proceed();
            if (result instanceof View root && FeatureConfig.enabled(UpstreamFeature.THEMES))
                root.post(() -> attach(module,root));
            return result;
        });
    }

    static String read(Context context, String key, String fallback) {
        try { return (String)read.invoke(preferences.invoke(null,context),key,fallback); }
        catch (ReflectiveOperationException | RuntimeException ignored) { return fallback; }
    }

    static void write(Context context, String key, String value) {
        try { write.invoke(preferences.invoke(null,context),key,value); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    private static void attach(XposedModule module, View root) {
        Context context = root.getContext();
        while (context instanceof ContextWrapper wrapper && !(context instanceof Activity))
            context = wrapper.getBaseContext();
        if (!(context instanceof Activity activity) || !root.isAttachedToWindow()
                || !(activity.findViewById(android.R.id.content) instanceof FrameLayout container)) return;
        Button button = new Button(activity);
        button.setText("自定义主题");
        button.setOnClickListener(v -> show(module, activity, null));
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(-2,-2,Gravity.END|Gravity.BOTTOM);
        params.bottomMargin = params.rightMargin = Math.round(16 * context.getResources().getDisplayMetrics().density);
        container.addView(button,params);
        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(View v) {}
            public void onViewDetachedFromWindow(View v) {
                container.removeView(button);
                v.removeOnAttachStateChangeListener(this);
            }
        });
    }

    private static void pick(XposedModule module, Activity activity) {
        try {
            for (Class<?> c = activity.getClass(); c != null; c = c.getSuperclass()) {
                Method callback;
                try { callback = c.getDeclaredMethod("onActivityResult",int.class,int.class,Intent.class); }
                catch (NoSuchMethodException absent) { continue; }
                if (!hooked.contains(callback)) {
                    module.hook(callback).intercept(chain -> {
                        Activity target = (Activity)chain.getThisObject();
                        var args = chain.getArgs();
                        if ((Integer)args.get(0) != REQUEST || pending.remove(target)==null) return chain.proceed();
                        if ((Integer)args.get(1)==Activity.RESULT_OK && args.get(2) instanceof Intent data
                                && data.getData()!=null && "content".equals(data.getData().getScheme()))
                            show(module,target,data.getData());
                        return null;
                    });
                    hooked.add(callback);
                }
                pending.put(activity,true);
                activity.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), REQUEST);
                return;
            }
        } catch (RuntimeException | LinkageError e) {
            pending.remove(activity);
            Toast.makeText(activity,"无法打开文件选择器",Toast.LENGTH_SHORT).show();
        }
    }

    private static void show(XposedModule module, Activity activity, Uri uri) {
        IO.execute(() -> {
            try {
                if (uri != null) GboardCustomThemeManager.importFromUri(activity,uri);
                var themes = GboardCustomThemeManager.listInstalledThemes(activity);
                String[] labels = new String[themes.size()+1];
                labels[0] = "导入 .pack 或 .zip";
                for (int i=0; i<themes.size(); i++) labels[i+1]=themes.get(i).displayName;
                activity.runOnUiThread(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) return;
                    new AlertDialog.Builder(activity).setTitle("自定义主题").setItems(labels,(dialog,index) -> {
                        if (index==0) pick(module,activity);
                        else preview(activity,themes.get(index-1));
                    }).show();
                });
            } catch (Exception e) {
                activity.runOnUiThread(() -> Toast.makeText(activity,"无法读取主题，请检查格式和大小",Toast.LENGTH_SHORT).show());
            }
        });
    }

    private static void preview(Activity activity, GboardCustomThemeManager.ThemeItem item) {
        ImageView image = new ImageView(activity);
        image.setBackgroundColor(item.bgColor);
        image.setMinimumHeight(Math.round(128 * activity.getResources().getDisplayMetrics().density));
        image.setAdjustViewBounds(true);
        image.setImageBitmap(item.previewBitmap);
        new AlertDialog.Builder(activity).setTitle(item.displayName).setView(image)
                .setPositiveButton("应用",(d,w) -> {
                    try { GboardCustomThemeManager.applyTheme(activity,item.spec); }
                    catch (RuntimeException failure) { Toast.makeText(activity,"应用失败",Toast.LENGTH_SHORT).show(); }
                }).setNegativeButton("取消",null)
                .setNeutralButton("删除",(d,w) -> new AlertDialog.Builder(activity)
                        .setMessage("删除主题「"+item.displayName+"」？").setNegativeButton("取消",null)
                        .setPositiveButton("删除",(dialog,which) -> IO.execute(() ->
                                GboardCustomThemeManager.deleteTheme(activity,item))).show()).show();
    }
}
