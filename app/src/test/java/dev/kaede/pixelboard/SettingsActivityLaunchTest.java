package dev.kaede.pixelboard;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35)
public final class SettingsActivityLaunchTest {
    @Test public void launchesWithoutFrameworkInLightTheme() { launch(false); }
    @Test public void launchesWithoutFrameworkInDarkTheme() { launch(true); }
    @Test public void equivalentNativeControlsAreAbsentWhileEnhancementsRemainVisible() {
        try(ActivityController<SettingsActivity> controller=Robolectric.buildActivity(SettingsActivity.class)) {
            SettingsActivity activity=controller.setup().visible().get();
            activity.renderUpstream(new NativeSettingsCatalog.Result("native",java.util.Map.of(
                    "enable_fast_access_bar","SwitchPreferenceCompat",
                    "enable_emojify","SwitchPreferenceCompat",
                    "keyboard_emoji_scale_setting","custom.EmojiScaleSliderPreference"),java.util.Set.of()));
            android.view.View root=activity.findViewById(android.R.id.content);
            assertNull(findSwitch(root,UpstreamFeature.QUICK_EMOJI.title));
            assertNull(findSwitch(root,UpstreamFeature.MAGIC_EMOJI.title));
            assertNull(findSwitch(root,UpstreamFeature.EMOJI_SIZE.title));
            assertNotNull(findSwitch(root,UpstreamFeature.UNDO.title));
            assertNotNull(findSwitch(root,UpstreamFeature.GOOGLE_SANS.title));
            assertNotNull(findSwitch(root,UpstreamFeature.EMOJI_SUGGESTIONS.title));
            activity.renderUpstream(NativeSettingsCatalog.EMPTY);
            assertNotNull(findSwitch(root,UpstreamFeature.QUICK_EMOJI.title));
        }
    }
    @Test public void exportOffersNonRootSaveThroughSystemPicker() {
        try(ActivityController<SettingsActivity> controller=Robolectric.buildActivity(SettingsActivity.class)) {
            SettingsActivity activity=controller.setup().visible().get();
            assertNotNull(activity.findViewById(R.id.check_updates));
            activity.findViewById(R.id.export_logs).performClick();
            android.app.Dialog dialog=org.robolectric.shadows.ShadowDialog.getLatestDialog();
            assertTrue(dialog instanceof androidx.appcompat.app.AlertDialog);
            android.widget.ListView list=((androidx.appcompat.app.AlertDialog)dialog).getListView();
            list.performItemClick(list.getChildAt(0),0,list.getAdapter().getItemId(0));
            android.content.Intent intent=org.robolectric.shadow.api.Shadow.<org.robolectric.shadows.ShadowActivity>extract(activity).getNextStartedActivityForResult().intent;
            assertEquals(android.content.Intent.ACTION_CREATE_DOCUMENT,intent.getAction());
            assertEquals("text/plain",intent.getType());
            assertTrue(intent.getStringExtra(android.content.Intent.EXTRA_TITLE).endsWith(".txt"));
        }
    }
    @Test public void disconnectedToggleDoesNotClaimSuccessfulSync() {
        android.content.Context context = org.robolectric.RuntimeEnvironment.getApplication();
        android.content.SharedPreferences prefs = context.getSharedPreferences("features", 0);
        prefs.edit().clear().commit();
        try (ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class)) {
            SettingsActivity activity = controller.setup().visible().get();
            assertFalse(ModuleApp.connected());
            findSwitch(activity.findViewById(android.R.id.content), UpstreamFeature.QUICK_INSERT.title)
                    .setChecked(true);
            org.robolectric.shadow.api.Shadow.<org.robolectric.shadows.ShadowLooper>
                    extract(android.os.Looper.getMainLooper()).idle();
            android.widget.TextView feedback = activity.findViewById(com.google.android.material.R.id.snackbar_text);
            assertNotNull(feedback);
            assertEquals("已保存，等待 LSPosed 服务连接", feedback.getText().toString());
            assertTrue(prefs.getBoolean("quick_insert", false));
        } finally { prefs.edit().clear().commit(); }
    }
    @Test public void upstreamSwitchesPersistIndependentlyAcrossRelaunch() {
        android.content.Context context = org.robolectric.RuntimeEnvironment.getApplication();
        android.content.SharedPreferences prefs = context.getSharedPreferences("features", 0);
        prefs.edit().clear().commit();
        try {
            try (ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class)) {
                SettingsActivity activity = controller.setup().visible().get();
                android.view.View root = activity.findViewById(android.R.id.content);
                for (UpstreamFeature feature : UpstreamFeature.values())
                    assertFalse(findSwitch(root, feature.title).isChecked());
                findSwitch(root, UpstreamFeature.QUICK_INSERT.title).setChecked(true);
                assertTrue(prefs.getBoolean("quick_insert", false));
                assertFalse(prefs.getBoolean("smart_compose", false));
                assertFalse(prefs.getBoolean("writing_tools", false));
                assertFalse(prefs.getBoolean("rambler", false));
            }
            try (ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class)) {
                android.view.View root = controller.setup().visible().get().findViewById(android.R.id.content);
                assertTrue(findSwitch(root, UpstreamFeature.QUICK_INSERT.title).isChecked());
                assertFalse(findSwitch(root, UpstreamFeature.SMART_COMPOSE.title).isChecked());
                findSwitch(root, UpstreamFeature.QUICK_INSERT.title).setChecked(false);
                assertFalse(prefs.getBoolean("quick_insert", true));
            }
        } finally { prefs.edit().clear().commit(); }
    }
    private com.google.android.material.materialswitch.MaterialSwitch findSwitch(android.view.View root, String title) {
        if (root instanceof com.google.android.material.materialswitch.MaterialSwitch) {
            com.google.android.material.materialswitch.MaterialSwitch toggle =
                    (com.google.android.material.materialswitch.MaterialSwitch) root;
            if (toggle.getText().toString().startsWith(title + "\n")) return toggle;
        }
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                com.google.android.material.materialswitch.MaterialSwitch match = findSwitch(group.getChildAt(i), title);
                if (match != null) return match;
            }
        }
        return null;
    }
    private void launch(boolean dark) {
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(dark
                ? androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
                : androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO);
        try(ActivityController<SettingsActivity> controller=Robolectric.buildActivity(SettingsActivity.class)) {
            SettingsActivity activity=controller.setup().visible().get();
            assertNotNull(activity.findViewById(android.R.id.content));
            assertFalse(activity.isFinishing());
        } finally {
            androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(
                    androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        }
    }
}
