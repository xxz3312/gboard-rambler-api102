package dev.kaede.pixelboard;

import android.app.Application;
import android.content.SharedPreferences;
import android.util.Log;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;
import java.util.function.Supplier;

/** Module-side bridge: copies locally saved switches to LSPosed remote preferences. */
public final class ModuleApp extends Application implements XposedServiceHelper.OnServiceListener {
    private static final String TAG = "PixelBoardLS";
    private static volatile XposedService service;
    private volatile String lastSync = "尚未同步";
    enum SyncResult {
        LOCAL_ONLY("已保存，等待 LSPosed 服务连接"),
        SYNCED("已同步到 LSPosed，Gboard 生效情况见运行详情"),
        FAILED("已保存，但同步失败，请查看运行详情");

        final String message;
        SyncResult(String message) { this.message = message; }
    }
    public static boolean connected() { return service != null; }

    @Override public void onCreate() {
        super.onCreate();
        getSharedPreferences("features", MODE_PRIVATE).edit().remove("spellchecker").apply();
        try { XposedServiceHelper.registerListener(this); }
        catch (RuntimeException e) { Log.e(TAG, "LSPosed service listener registration failed", e); }
    }
    @Override public void onServiceBind(XposedService bound) {
        service = bound;
        sync();
    }
    @Override public void onServiceDied(XposedService dead) {
        if (service == dead) service = null;
    }

    public String configurationStatus() {
        NativeSettingsCatalog.Result catalog=NativeSettingsCatalog.detect(this);
        SharedPreferences local = getSharedPreferences("features", MODE_PRIVATE);
        return "保存配置：Rambler=" + local.getBoolean("rambler", false)
                + " 写作工具=" + local.getBoolean("writing_tools", false)
                + " 扫描文本=" + local.getBoolean("scan_text", false)
                + " 截图建议=" + local.getBoolean("screenshot_suggestions", false)
                + " 圆角键=" + local.getBoolean("rounded_keys", false)
                + "\n输入时同步剪贴板=" + local.getBoolean("clipboard_focus_sync",false)
                + upstreamConfiguration(local)
                + "\n剪贴板保留=" + ClipboardRetention.LABELS[ClipboardRetention.index(catalog.retention?"stock":ClipboardRetention.sanitize(local.getString(ClipboardRetention.KEY, "stock")))]
                + "\n服务连接：" + connected() + "\n" + lastSync;
    }

    private String upstreamConfiguration(SharedPreferences prefs) {
        NativeSettingsCatalog.Result catalog=NativeSettingsCatalog.detect(this);
        StringBuilder summary = new StringBuilder();
        for (UpstreamFeature feature : UpstreamFeature.values())
            summary.append("\n").append(feature.title).append("=").append(catalog.owns(feature)?"遵循 Gboard 原生设置":prefs.getBoolean(feature.key, false));
        return summary.toString();
    }

    public SyncResult sync() {
        XposedService current = service;
        return sync(current == null ? null : () -> current.getRemotePreferences(FeatureConfig.GROUP));
    }

    SyncResult sync(Supplier<SharedPreferences> remotePreferences) {
        if (remotePreferences == null) {
            lastSync = "LSPosed 服务未连接：开关仅保存在本地，尚未同步。";
            Log.w(TAG, lastSync);
            return SyncResult.LOCAL_ONLY;
        }
        try {
            NativeSettingsCatalog.Result catalog=NativeSettingsCatalog.detect(this);
            SharedPreferences local = getSharedPreferences(FeatureConfig.GROUP, MODE_PRIVATE);
            SharedPreferences remote = remotePreferences.get();
            SharedPreferences.Editor editor = remote.edit()
                    .putBoolean("clipboard_focus_sync",local.getBoolean("clipboard_focus_sync",false))
                    .putString(ClipboardRetention.KEY, catalog.retention?"stock":ClipboardRetention.sanitize(local.getString(ClipboardRetention.KEY, "stock")))
                    .putBoolean("rambler", local.getBoolean("rambler", false))
                    .remove("spellchecker")
                    .putBoolean("diagnostics", local.getBoolean("diagnostics", false))
                    .putBoolean("writing_tools", local.getBoolean("writing_tools", false))
                    .putBoolean("scan_text", local.getBoolean("scan_text", false))
                    .putBoolean("screenshot_suggestions", local.getBoolean("screenshot_suggestions", false))
                    .putBoolean("rounded_keys", local.getBoolean("rounded_keys", false));
            for (UpstreamFeature feature : UpstreamFeature.values())
                editor.putBoolean(feature.key, !catalog.owns(feature) && local.getBoolean(feature.key, false));
            boolean success = editor.commit();
            lastSync = success ? "最近一次同步成功（不代表 Hook 已加载）。" : "配置同步失败。";
            Log.i(TAG, "Remote preferences sync=" + success);
            DiagnosticLog.record(this,"SYNC",lastSync);
            return success ? SyncResult.SYNCED : SyncResult.FAILED;
        } catch (RuntimeException e) {
            lastSync = "配置同步异常：" + e.getClass().getSimpleName();
            Log.e(TAG, "Remote preferences sync failed", e);
            DiagnosticLog.record(this,"SYNC_ERROR",Log.getStackTraceString(e));
            return SyncResult.FAILED;
        }
    }
}


