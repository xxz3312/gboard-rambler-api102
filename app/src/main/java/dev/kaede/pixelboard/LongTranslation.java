package dev.kaede.pixelboard;

import android.text.InputFilter;
import android.widget.EditText;
import io.github.libxposed.api.XposedModule;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;

/** Reuse the current translator, language pair, network gate and result callback. */
final class LongTranslation {
    private static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Field result = type.getDeclaredField(name);
        result.setAccessible(true);
        return result;
    }

    private static Constructor<?> constructor(Class<?> type, Class<?>... params) throws NoSuchMethodException {
        Constructor<?> result = type.getDeclaredConstructor(params);
        result.setAccessible(true);
        return result;
    }

    static void install(XposedModule module, ClassLoader loader, boolean modern) throws ReflectiveOperationException {
        Class<?> keyboard = loader.loadClass("com.google.android.apps.inputmethod.libs.translate.TranslateKeyboard");
        Class<?> translator = loader.loadClass(modern ? "kle" : "keq");
        Class<?> request = loader.loadClass(modern ? "klv" : "kfh");
        Class<?> callback = loader.loadClass(modern ? "kkr" : "ked");
        Class<?> extension = loader.loadClass(modern ? "kmd" : "kfp");
        Class<?> builder = loader.loadClass(modern ? "klu" : "kfg");
        Class<?> language = loader.loadClass(modern ? "klp" : "kfb");
        Class<?> result = loader.loadClass(modern ? "acoa" : "abpk");
        String spec = modern ? "a|a|klu|a|acoa|b|c|a" : "a|a|kfg|a|abpk|b|c|a";
        Field editor = field(keyboard,"a"), state = field(extension,"o");
        Field provider = field(extension,"p"), pair = field(extension,"q");
        Field from = field(pair.getType(),"b"), to = field(pair.getType(),"c");
        Field code = field(language,"d"), query = field(builder,"a"), auto = field(builder,"d");
        Method network = extension.getDeclaredMethod(modern ? "ar" : "aq");
        Method source = builder.getDeclaredMethod("a",String.class);
        Method target = builder.getDeclaredMethod("b",String.class);
        Method dispatch = translator.getDeclaredMethod("d",request,callback);
        for (Method m : new Method[]{network,source,target,dispatch}) m.setAccessible(true);
        Constructor<?> make = constructor(builder), wrap = constructor(request,builder);
        Constructor<?> reply = constructor(loader.loadClass(modern ? "klx" : "kfj"),
                extension,long.class,String.class,String.class);
        callback.getDeclaredMethod("a",result);
        constructor(result,int.class);
        if (field(result,"b").getType()!=int.class || field(request,"a").getType()!=String.class
                || !EditText.class.isAssignableFrom(editor.getType())) throw new NoSuchFieldException();

        module.hook(translator.getDeclaredMethod("e",request,callback)).intercept(chain -> {
            if (FeatureConfig.enabled(UpstreamFeature.LONG_TRANSLATE)
                    && GboardTranslateRuntime.translateIfNeeded(chain.getThisObject(),
                    chain.getArgs().get(0),chain.getArgs().get(1),spec)) return null;
            return chain.proceed();
        });
        // Only the two inspected versions have this exact independent 8192-character early return.
        module.hook(extension.getDeclaredMethod(modern ? "an" : "am",String.class)).intercept(chain -> {
            Object self = chain.getThisObject();
            if (FeatureConfig.enabled(UpstreamFeature.LONG_TRANSLATE)
                    && chain.getArgs().get(0) instanceof String raw && raw.length()>8192 && !raw.trim().isEmpty()) {
                try {
                    Object active = provider.get(self);
                    if (state.getInt(self)==2 && translator.isInstance(active) && Boolean.TRUE.equals(network.invoke(self))) {
                        Object languages = pair.get(self), b = make.newInstance();
                        source.invoke(b,code.get(from.get(languages)));
                        target.invoke(b,code.get(to.get(languages)));
                        query.set(b,raw.trim());
                        auto.setBoolean(b,true);
                        Object response = reply.newInstance(self,System.currentTimeMillis(),raw,raw.trim());
                        dispatch.invoke(active,wrap.newInstance(b),response);
                        return null;
                    }
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                    // Leave native validation intact when the request cannot be constructed.
                }
            }
            return chain.proceed();
        });
        module.hook(keyboard.getDeclaredMethod(modern ? "G" : "H")).intercept(chain -> {
            Object original = chain.proceed();
            try {
                if (FeatureConfig.enabled(UpstreamFeature.LONG_TRANSLATE)
                        && editor.get(chain.getThisObject()) instanceof EditText input) {
                    InputFilter[] filters = input.getFilters();
                    InputFilter[] allowed = Arrays.stream(filters)
                            .filter(f -> !(f instanceof InputFilter.LengthFilter)).toArray(InputFilter[]::new);
                    if (allowed.length != filters.length) input.setFilters(allowed);
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {}
            return original;
        });
    }
}
