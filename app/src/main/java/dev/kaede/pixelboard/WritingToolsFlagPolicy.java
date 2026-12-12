package dev.kaede.pixelboard;

import android.content.Context;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Basic cloud Writing Tools policy adapted from Akshayykadam/PixelBoard (GPL-3.0).
 * Never spoof hardware, consent, model availability or Google service endpoints.
 */
public final class WritingToolsFlagPolicy {
    private WritingToolsFlagPolicy() {}

    private static final Set<String> LEGACY = Collections.unmodifiableSet(
        new HashSet<>(Arrays.asList(
            "config_proofread",
            "writing_tools",
            "writing_tools_enable_stable_entrance",
            "writing_tools_replace_button",
            "enable_writing_tools_replace_button",
            "enable_writing_tools_cooperative_mode",
            "writing_helper_enable_text_stylization_internal",
            "writing_helper",
            "writing_helper_on_selected_text",
            "writing_tools_use_v2_landscape_layout"
        )));
    // Match the upstream default: basic cloud tools, with V2 disabled.
    private static final Set<String> DISABLED = Collections.unmodifiableSet(
        new HashSet<>(Arrays.asList(
            "enable_nga_lab_modeless_smartedit",
            "enable_writing_tools_v2",
            "enable_writing_tools_v2_on_toolbar",
            "enable_writing_tools_suggest_style",
            "enable_writing_tools_my_style",
            "enable_writing_tools_my_style_plus",
            "writing_tools_v2",
            "writing_tools_v2_enable_suggested_instructions",
            "writing_tools_v2_enable_suggested_instructions_in_draft_response",
            "writing_tools_v2_display_instruction_suggestions_in_zero_state",
            "writing_tools_v2_allow_empty_user_instruction",
            "writing_tools_v2_show_predefined_prompts",
            "enable_writing_tools_v2_tutorial_prompts",
            "writing_helper_enable_partial_selection_on_long_input",
            "truncate_text_after_cursor_in_gmail"
        )));
    private static final Set<String> WORD_LIMIT_FLAGS = Collections.unmodifiableSet(
        new HashSet<>(Arrays.asList(
            "writing_helper_input_words_limit",
            "writing_helper_input_words_limit_v2",
            "writing_helper_input_words_limit_for_on_device_proofread"
        )));

    private static final Set<String> LANGUAGE_FLAGS = Collections.unmodifiableSet(
        new HashSet<>(Arrays.asList(
            "writing_helper_supported_language_tags", "llm_pc_supported_language_tags"
        )));
    public static boolean targeted(String name) {
        return name != null && (LEGACY.contains(name) || DISABLED.contains(name)
                || LANGUAGE_FLAGS.contains(name) || WORD_LIMIT_FLAGS.contains(name)
                || "writing_tools_enable_hybrid".equals(name)
                || "enable_on_device_proofread".equals(name)
                || "enable_writing_tools_voice_commands".equals(name)
                || "nga_lab_modeless_smartedit_regex_version".equals(name)
                || "proofread_supported_apps".equals(name)
                || "writing_tools_v2_backend_type".equals(name));
    }
    public static boolean isToolbarFlag(String name) {
        return "enable_writing_tools_v2_on_toolbar".equals(name);
    }
    public static Object transform(String name, Object original, Context context) {
        return overrideValue(name, original, context != null && FeatureConfig.writingTools(),
                FeatureConfig.enabled(UpstreamFeature.WRITING_ALL_APPS));
    }

    // Pure typed policy, also exercised by host-side regression tests.
    static Object overrideValue(String name, Object original, boolean enabled) {
        return overrideValue(name, original, enabled, false);
    }
    static Object overrideValue(String name, Object original, boolean enabled, boolean allApps) {
        if (!enabled || !targeted(name)) return original;
        if ("proofread_supported_apps".equals(name))
            return allApps && original instanceof String ? "*" : original;
        if ("writing_tools_v2_backend_type".equals(name))
            return original instanceof Long ? Long.valueOf(1L) : original;
        if (WORD_LIMIT_FLAGS.contains(name))
            return original instanceof Long ? Long.valueOf(2000L) : original;
        if (LANGUAGE_FLAGS.contains(name))
            return original instanceof String ? "*" : original;
        if ("nga_lab_modeless_smartedit_regex_version".equals(name))
            return original instanceof String && ((String) original).isEmpty() ? "v3" : original;
        if (!(original instanceof Boolean)) return original;
        if (DISABLED.contains(name) || "writing_tools_enable_hybrid".equals(name)
                || "enable_on_device_proofread".equals(name))
            return Boolean.FALSE;
        if (LEGACY.contains(name) || "enable_writing_tools_voice_commands".equals(name))
            return Boolean.TRUE;
        return original;
    }
}
