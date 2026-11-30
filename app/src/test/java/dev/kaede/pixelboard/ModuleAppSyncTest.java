package dev.kaede.pixelboard;

import android.content.SharedPreferences;
import java.lang.reflect.Proxy;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35)
public final class ModuleAppSyncTest {
    private ModuleApp app;
    private SharedPreferences local;
    private SharedPreferences remote;

    @Before public void setUp() {
        app = (ModuleApp) RuntimeEnvironment.getApplication();
        local = app.getSharedPreferences(FeatureConfig.GROUP, 0);
        remote = app.getSharedPreferences("sync_test_remote", 0);
        local.edit().clear().putBoolean("rambler", true).commit();
        remote.edit().clear().commit();
    }

    @After public void tearDown() {
        local.edit().clear().commit();
        remote.edit().clear().commit();
    }

    @Test public void disconnectedServiceKeepsLocalSettings() {
        assertFalse(ModuleApp.connected());
        ModuleApp.SyncResult result = app.sync();
        assertEquals(ModuleApp.SyncResult.LOCAL_ONLY, result);
        assertEquals("已保存，等待 LSPosed 服务连接", result.message);
        assertTrue(local.getBoolean("rambler", false));
        assertTrue(app.configurationStatus().contains("尚未同步"));
    }

    @Test public void successfulCommitCopiesSettingsAndReportsFrameworkSync() {
        ModuleApp.SyncResult result = app.sync(() -> remote);
        assertEquals(ModuleApp.SyncResult.SYNCED, result);
        assertEquals("已同步到 LSPosed，Gboard 生效情况见运行详情", result.message);
        assertTrue(remote.getBoolean("rambler", false));
        assertTrue(app.configurationStatus().contains("最近一次同步成功（不代表 Hook 已加载）"));
    }

    @Test public void rejectedCommitDoesNotReportSuccess() {
        ModuleApp.SyncResult result = app.sync(() -> rejectingPreferences(remote));
        assertEquals(ModuleApp.SyncResult.FAILED, result);
        assertEquals("已保存，但同步失败，请查看运行详情", result.message);
        assertTrue(local.getBoolean("rambler", false));
        assertFalse(remote.getBoolean("rambler", false));
        assertTrue(app.configurationStatus().contains("配置同步失败"));
    }

    @Test public void remoteLookupExceptionDoesNotReportSuccess() {
        ModuleApp.SyncResult result = app.sync(() -> { throw new IllegalStateException("service unavailable"); });
        assertEquals(ModuleApp.SyncResult.FAILED, result);
        assertEquals("已保存，但同步失败，请查看运行详情", result.message);
        assertTrue(local.getBoolean("rambler", false));
        assertTrue(app.configurationStatus().contains("配置同步异常：IllegalStateException"));
    }

    @Test public void remoteCommitExceptionDoesNotReportSuccess() {
        SharedPreferences throwing = (SharedPreferences) Proxy.newProxyInstance(
                SharedPreferences.class.getClassLoader(), new Class<?>[]{SharedPreferences.class},
                (proxy, method, args) -> "edit".equals(method.getName())
                        ? editorWithCommit(remote.edit(), true) : method.invoke(remote, args));
        assertEquals(ModuleApp.SyncResult.FAILED, app.sync(() -> throwing));
        assertTrue(local.getBoolean("rambler", false));
        assertTrue(app.configurationStatus().contains("配置同步异常：IllegalStateException"));
    }

    private static SharedPreferences rejectingPreferences(SharedPreferences delegate) {
        return (SharedPreferences) Proxy.newProxyInstance(
                SharedPreferences.class.getClassLoader(), new Class<?>[]{SharedPreferences.class},
                (proxy, method, args) -> "edit".equals(method.getName())
                        ? editorWithCommit(delegate.edit(), false) : method.invoke(delegate, args));
    }

    private static SharedPreferences.Editor editorWithCommit(SharedPreferences.Editor delegate, boolean throwsOnCommit) {
        return (SharedPreferences.Editor) Proxy.newProxyInstance(
                SharedPreferences.Editor.class.getClassLoader(), new Class<?>[]{SharedPreferences.Editor.class},
                (proxy, method, args) -> {
                    if ("commit".equals(method.getName())) {
                        if (throwsOnCommit) throw new IllegalStateException("service unavailable");
                        return false;
                    }
                    Object result = method.invoke(delegate, args);
                    return result == delegate ? proxy : result;
                });
    }
}
