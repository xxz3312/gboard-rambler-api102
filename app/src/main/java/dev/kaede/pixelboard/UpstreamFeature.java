package dev.kaede.pixelboard;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

/** Opt-in subset of PixelBoard runtime policies, GPL-3.0. No persistent host writes. */
public enum UpstreamFeature {
    CURSOR("free_cursor", "自由光标与锁定", "启用 Gboard 光标移动和锁定模式", "free_cursor", "free_cursor_lock_mode"),
    RECENT("recent_history", "扩展剪贴板历史", "保留原过期规则，最近项目和固定项目合计最多 100 条"),
    HISTORY("undo_history", "扩展撤销记录", "解除当前输入会话的撤销条数和字符限制，长文编辑可能增加内存占用"),
    CLEAR("clipboard_clear", "剪贴板快速清理", "在剪贴板工具栏清除未固定项目或全部记录"),
    VERBATIM("verbatim", "逐字听写", "Rambler 保留重复、口头禅和原句结构"),
    EXPRESSIVE("expressive", "Material 3 表现力外观", "工具栏、语音浮窗和剪贴板跟随键盘主题", "top_rounded_keyboard", "always_top_rounded_keyboard_for_debug"),
    BOUNCE("bounce", "按键回弹", "配合表现力外观使用，系统关闭动画时停用"),
    INVERT("invert", "反向顶角", "在表现力外观下启用反向圆角、阴影和菜单过渡"),
    THEMES("custom_themes", "自定义主题", "在 Gboard 主题页导入 .pack 或 .zip，支持半透明背景"),
    LONG_TRANSLATE("long_translate", "长文本翻译", "通过 Gboard 原翻译服务分段处理长文本，合并后显示"),
    TRANSLATE("translate_preview", "剪贴板翻译预览", "打开翻译时将普通剪贴板文本交给 Gboard 翻译服务，点击插入后才写入"),
    EMOJI_PALETTE("emoji_palette", "表情面板 V2", "启用可展开的表情搜索和分类栏", "enable_emoji_simplified_header_icon_peek",
            "emoji_palette_v2", "enable_emoji_frequent_recent_switch_option"),
    FREQUENT_EMOJI("frequent_emoji", "常用表情优先", "将最近表情页切换为常用表情；关闭后遵循 Gboard 原设置",
            "enable_frequent_emoji_recent_Tab"),
    EMOJI_SIZE("emoji_size", "表情大小入口", "尝试恢复 Gboard 设置中的表情大小选项",
            "emoji_scale_supported"),
    QUICK_INSERT("quick_insert", "快速插入面板", "尝试启用整合式快捷插入入口",
            "super_insert", "super_insert_vk", "super_insert_enable_dynamic_multi_view",
            "enable_si_shortcut_keys"),
    SMART_COMPOSE("smart_compose", "行内智能补全", "输入时显示补全文字；取决于语言、模型与应用支持",
            "enable_smart_compose", "enable_inline_suggestions_on_all_fields",
            "enable_inline_completion", "enable_delight5_smart_compose"),
    FAST_LEARNING("fast_learning", "加快词汇学习", "降低新词学习阈值并启用历史词汇预测",
            "enable_pc_user_history_ngram_count", "populate_ngram_count_with_context",
            "populate_ngram_timestamp_in_user_history", "enable_multiword_predictions_from_user_history",
            "enable_multiword_suggestions_from_user_history", "enable_dynamic_lm_unigram_continuation_scoring",
            "preserve_context_in_dynamic_lm_compute_history", "enable_dynamic_lm_noise_filter",
            "enable_oov_deduplication"),
    EMOJI_SUGGESTIONS("emoji_suggestions", "输入时联想表情", "根据输入词语显示表情候选；需开启 Gboard 表情建议",
            "config_expression", "enable_concept_prediction_engine", "enable_rule_based_concept_prediction",
            "enable_last_word_rule_based_concept_prediction", "enable_suffix_rule_based_concept_prediction",
            "enable_emoji_suggestion_from_top_candidate", "higher_ranked_emoji_candidates_at_end",
            "enable_predictions_from_emoji_shortcuts",
            "enable_ngram_emoji_shortcuts_by_spans", "enable_ngram_emoji_shortcuts_for_prediction",
            "retain_emoji_shortcut_candidates_on_selection"),
    GLIDE_TYPING("glide_typing", "滑行输入增强", "启用手势流与两阶段解码；需语言模型支持",
            "update_streaming_touch_data_set_is_gesture", "enable_two_stage_decoder"),
    AUTO_CORRECTION("auto_correction", "自动纠错增强", "改善空格纠错与候选提交；保留原有应用和语言限制",
            "enable_space_transposition_post_correction", "enable_pk_spatial_model_features",
            "enable_pk_auto_correction_trigger_predictor", "enable_post_correction_trigger_predictor",
            "populate_preemptive_next_key_predictions", "populate_score_for_unmatched_literal_candidate",
            "enable_revert_auto_correct_on_pk", "enable_decoder_response_wait_without_lock",
            "try_initialize_decoder_after_lm_loads"),
    INCOGNITO("incognito_entry", "手动无痕入口", "显示 Gboard 原生无痕模式切换入口",
            "enable_incognito_mode_entry_point", "allow_incognito_mode_switch"),
    EMOGEN("emogen", "AI 表情生成入口", "仅开放原生入口；服务、地区与账号支持仍由 Gboard 决定",
            "enable_emogen", "emogen_entry_point", "emogen_feature_enabled", "emogen_in_access_points"),
    GOOGLE_SANS("google_sans", "Google Sans 字体", "启用 Gboard 原生 Google Sans Flex 与表现力主题；需宿主字体和系统支持",
            "google_sans_flex", "platform_google_sans_flex", "gm3_expressive"),
    UNDO("undo_button", "撤销按钮", "启用候选栏撤销与语音删除撤销；关闭后遵循 Gboard 原设置",
            "undo_proactive_post_correction", "undo_proactive_auto_correction_cooperative",
            "undo_enable_chunk_fusion", "nga_enable_undo_delete"),
    QUICK_EMOJI("quick_emoji", "快捷表情栏", "启用 Gboard 原生快捷表情栏；实际显示取决于输入场景",
            "enable_fast_access_bar"),
    MAGIC_EMOJI("magic_emoji", "Magic Emoji 表情转换", "开放原生文字转表情入口；语言及资源支持由 Gboard 决定",
            "enable_emojify", "enable_emojify_settings_option",
            "enable_emojify_shortcut_when_followed_by_emoji", "enable_emojify_when_talkback_on"),
    PROOFREAD_CHIPS("proofread_chips", "校对与纠错按钮", "启用原生校对候选按钮；需 Gboard 校对能力可用",
            "enable_spellchecker_chips_ui", "enable_spellchecker_chips_ui_web_view"),
    WRITING_ALL_APPS("writing_all_apps", "扩展校对应用范围", "允许更多应用使用 Gboard 校对；需同时开启 AI 写作工具，应用仍需兼容输入法"),
    OPAQUE_EMOJI("opaque_emoji", "候选表情完整色彩", "绘制候选表情时恢复不透明色彩；普通文字保持原样");

    public final String key, title, summary;
    private final Map<String, Object> overrides = new HashMap<>();

    UpstreamFeature(String key, String title, String summary, String... flags) {
        this.key = key;
        this.title = title;
        this.summary = summary;
        for (String flag : flags) overrides.put(flag, Boolean.TRUE);
    }

    static {
        EXPRESSIVE.overrides.put("top_rounded_keyboard_radius", 28.0d);
        UNDO.overrides.put("undo_stop_deferred_range_notification", false);
        UNDO.overrides.put("undo_stop_pk_handling", false);
        UNDO.overrides.put("undo_promotion_banner_threshold", 1L);
        UNDO.overrides.put("undo_max_chunk", 100L);
        UNDO.overrides.put("undo_truncate_suffix_len", 64L);
        UNDO.overrides.put("undo_suppress_app_pattern", "");
        QUICK_EMOJI.overrides.put("fast_access_bar_app_whitelist", "*");
        MAGIC_EMOJI.overrides.put("enable_emojify_language_tags", "*");
        MAGIC_EMOJI.overrides.put("emojify_app_allowlist", "*");
        MAGIC_EMOJI.overrides.put("emojify_enabled_patterns_in_order", "1,2,3");
        MAGIC_EMOJI.overrides.put("enable_emojify_model", false);
        AUTO_CORRECTION.overrides.put("auto_correct_with_replace_text", false);
        AUTO_CORRECTION.overrides.put("delay_to_wait_for_suggestions_before_commit_ms", 150L);
        SMART_COMPOSE.overrides.put("smart_compose_status", 1L);
        FAST_LEARNING.overrides.put("intended_oov_min_count", 1L);
        FAST_LEARNING.overrides.put("min_char_num_limit_for_single_word_predictions", 2L);
        FAST_LEARNING.overrides.put("add_pending_oovs_on_reset_max_ms", 500L);
        FAST_LEARNING.overrides.put("add_pending_oovs_on_create_max_ms", 500L);
        FAST_LEARNING.overrides.put("threshold_for_candidates_from_user_history", -2.0d);
    }

    public static boolean targeted(String name) {
        if (name == null) return false;
        for (UpstreamFeature feature : values()) if (feature.overrides.containsKey(name)) return true;
        return false;
    }
    boolean usesFlags() { return !overrides.isEmpty(); }

    static Object transform(String name, Object original, Predicate<UpstreamFeature> enabled) {
        if (name == null || original == null) return original;
        for (UpstreamFeature feature : values()) {
            Object replacement = feature.overrides.get(name);
            if (replacement != null && enabled.test(feature) && replacement.getClass() == original.getClass())
                return replacement;
        }
        return original;
    }

    public static Object transform(String name, Object original) {
        return transform(name, original, FeatureConfig::enabled);
    }
}
