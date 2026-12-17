package dev.kaede.pixelboard;

import android.content.Context;
import android.util.Log;

import io.github.libxposed.api.XposedModule;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.concurrent.atomic.AtomicReference;

/**
 * LSPosed adaptation of PixelBoard 1.4.2's server-handler tag patch, GPL-3.0.
 * Symbols verified against Gboard 18.8.4.1022711984 arm64.
 */
final class WritingToolsHandlerHooks {
    private static final int HANDLER_UNSET = 1;
    private static final int HANDLER_SERVER = 2;

    private WritingToolsHandlerHooks() {}

    static int effectiveHandler(int nativeHandler, boolean serverEnabled) {
        return serverEnabled && nativeHandler == HANDLER_UNSET ? HANDLER_SERVER : nativeHandler;
    }

    static void install(XposedModule module, Context context, ClassLoader loader, String version) {
        if (!"18.8.4.1022711984-release-arm64-v8a".equals(version)) return;

        try {
            Method handler = new TargetMethod("rcl", "b", "int").resolve(loader);
            Method refresh = new TargetMethod("rcl", "a", "void").resolve(loader);
            Method read = new TargetMethod("qpj", "f", "boolean", "qpf").resolve(loader);
            Method post = new TargetMethod("qpj", "g", "boolean", "qpf").resolve(loader);
            Method clear = new TargetMethod("qpj", "h", "boolean", "qpf").resolve(loader);
            Method updater = new TargetMethod("hxf", "a", "void").resolve(loader);
            Method open = new TargetMethod("ira", "M", "boolean", "java.lang.Runnable").resolve(loader);
            Field provisioned = tag(handler.getDeclaringClass(), read.getParameterTypes()[0], "g");
            Field everProvisioned = tag(handler.getDeclaringClass(), read.getParameterTypes()[0], "h");
            Field ready = tag(handler.getDeclaringClass(), read.getParameterTypes()[0], "i");

            // Enable the hooks together after all required targets are registered.
            var installed = new java.util.concurrent.atomic.AtomicBoolean();
            var handlerType = new AtomicReference<>("unread");
            var lastReport = new AtomicReference<String>();
            var insideUpdater = new ThreadLocal<Boolean>();
            module.hook(handler).intercept(chain -> {
                int original = (Integer) chain.proceed();
                int effective = effectiveHandler(original, installed.get() && FeatureConfig.writingTools());
                handlerType.set(original + "->" + effective);
                return effective;
            });
            module.hook(refresh).intercept(chain -> {
                Object result = chain.proceed();
                if (installed.get() && FeatureConfig.writingTools()
                        && isPosted(read, provisioned) && !isPosted(read, everProvisioned)) {
                    setPosted(post, everProvisioned);
                }
                return result;
            });
            module.hook(updater).intercept(chain -> {
                Boolean previous = insideUpdater.get();
                insideUpdater.set(Boolean.TRUE);
                try {
                    return chain.proceed();
                } finally {
                    if (previous == null) insideUpdater.remove();
                    else insideUpdater.set(previous);
                }
            });
            module.hook(clear).intercept(chain -> {
                if (installed.get() && FeatureConfig.writingTools() && Boolean.TRUE.equals(insideUpdater.get())) {
                    try {
                        Object signal = everProvisioned.get(null);
                        if (chain.getArgs().get(0) == signal) return post.invoke(null, signal);
                    } catch (ReflectiveOperationException | RuntimeException error) {
                        Log.w("PixelBoardLS", "Writing Tools handler tag could not be preserved", error);
                    }
                }
                return chain.proceed();
            });
            module.hook(open).intercept(chain -> {
                Object result = chain.proceed();
                if (installed.get() && FeatureConfig.writingTools()) {
                    String status = "handler=" + handlerType.get()
                            + " provisioned=" + readTag(read, provisioned)
                            + " everProvisioned=" + readTag(read, everProvisioned)
                            + " ready=" + readTag(read, ready) + " menuResult=" + result;
                    if (!status.equals(lastReport.getAndSet(status))) {
                        CloudRuntimeStatus.send(context, "WRITING_STATE", status);
                    }
                }
                return result;
            });
            installed.set(true);
            CloudRuntimeStatus.send(context, "WRITING_STATE", "installed:18.8.4; awaiting menu");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            CloudRuntimeStatus.send(context, "WRITING_STATE", "skipped:" + error.getClass().getSimpleName());
        }
    }

    private static Field tag(Class<?> owner, Class<?> type, String name) throws NoSuchFieldException {
        Field field = owner.getDeclaredField(name);
        if (!Modifier.isStatic(field.getModifiers()) || field.getType() != type) {
            throw new NoSuchFieldException(owner.getName() + "." + name);
        }
        field.setAccessible(true);
        return field;
    }

    private static boolean isPosted(Method read, Field field) {
        return Boolean.TRUE.equals(readTag(read, field));
    }

    private static Boolean readTag(Method read, Field field) {
        try {
            return (Boolean) read.invoke(null, field.get(null));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            return null;
        }
    }

    private static void setPosted(Method post, Field field) {
        try {
            post.invoke(null, field.get(null));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            Log.w("PixelBoardLS", "Writing Tools handler tag update failed", error);
        }
    }
}
