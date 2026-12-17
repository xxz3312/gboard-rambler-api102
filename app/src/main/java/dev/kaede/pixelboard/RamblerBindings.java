package dev.kaede.pixelboard;

/**
 * Names transcribed from Akshayykadam/PixelBoard's OfficialSelectorPatch (GPL-3.0).
 * These are candidate symbols, NOT universal stable identifiers.
 */
public final class RamblerBindings {
    private RamblerBindings() {}
    public static final String VOICE = "com.google.android.apps.inputmethod.latin.preference.VoiceSettingsFragment";
    public static final String SELECTOR = "com.google.android.libraries.inputmethod.preferencewidgets.CustomSelectorWithWidgetPreference";
    public static final class Profile {
        public final String id;
        public final TargetMethod layout, setup, create, write, read, defaults;
        private Profile(String id, String layoutName, String writeName, String writeArg,
                        String readOwner, String defaultOwner, String defaultName) {
            this(id, layoutName, writeName, writeArg, readOwner, defaultOwner, defaultName, "ac", "f");
        }
        private Profile(String id, String layoutName, String writeName, String writeArg,
                        String readOwner, String defaultOwner, String defaultName, String setupName, String createName) {
            this.id = id;
            layout = new TargetMethod(VOICE, layoutName, "int");
            setup = new TargetMethod(VOICE, setupName, "void");
            create = new TargetMethod(VOICE, createName, "void", "android.os.Bundle");
            write = new TargetMethod(VOICE, writeName, "void", "boolean", writeArg, SELECTOR, SELECTOR);
            read = new TargetMethod(readOwner, "a", "boolean", "android.content.Context");
            defaults = new TargetMethod(defaultOwner, defaultName, "void");
        }
        Profile(String id, TargetMethod[] methods) {
            if(methods.length!=6) throw new IllegalArgumentException("Expected six selector methods");
            this.id=id; layout=methods[0]; setup=methods[1]; create=methods[2];
            write=methods[3]; read=methods[4]; defaults=methods[5];
        }
        public TargetMethod[] all() { return new TargetMethod[]{layout,setup,create,write,read,defaults}; }
    }
    public static final Profile[] PROFILES = {
        new Profile("18.8.4", "aD", "aF", "qzo", "ndk", "fiw", "if", "ab", "e"),
        // Full six-method family audited against the supplied 18.5.6 APK; all descriptors
        // are revalidated at runtime. Semantic scanning remains the primary route.
        new Profile("18.5.6", "aC", "aE", "qvt", "nca", "fhv", "hU"),
        new Profile("18.4.1", "aC", "aE", "qou", "mvq", "fde", "hT"),
        new Profile("18.3.1", "aD", "aF", "ahbz", "aaeo", "kcm", "ge"),
        new Profile("18.0.3", "aB", "aD", "qhy", "mqk", "fbl", "hN")
    };

    /** Fail closed: require the whole signature set, never match by name alone. */
    public static Profile select(ClassLoader loader) {
        Profile matched = null;
        for (Profile profile : PROFILES) {
            try {
                for (TargetMethod m : profile.all()) m.resolve(loader);
                if (matched != null) return null; // ambiguous: no patching
                matched = profile;
            } catch (ReflectiveOperationException | LinkageError e) {
                // Different Gboard build: skip this profile.
            }
        }
        return matched;
    }
}
