package dev.kaede.pixelboard;

import android.content.Context;
import io.github.libxposed.api.XposedModule;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Only operate inside the host's existing clipboard query or undo offer. No persistent copy. */
final class HistoryHooks {
    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    static final class Query {
        List<?> rows;
    }

    static List<?> expand(List<?> nativeList, List<?> rows, boolean headers, Method flags)
            throws ReflectiveOperationException {
        if (rows == null || rows.isEmpty()) return nativeList;
        int pinned = 0;
        List<Object> recent = new ArrayList<>();
        for (Object row : rows) {
            int type = (Integer)flags.invoke(row);
            if ((type & 1) != 0) pinned++;
            else if ((type & 2) == 0 && recent.size() < 100) recent.add(row);
        }
        int start = headers ? 1 : 0;
        int limit = Math.min(recent.size(),100-pinned);
        int matched = 0;
        // Require the host's filtered rows to match by identity, including multi-item copies.
        while (matched < limit && start+matched < nativeList.size()
                && nativeList.get(start+matched) == recent.get(matched)) matched++;
        if (matched < 5 || matched >= limit) return nativeList;
        if (start+matched < nativeList.size() && recent.contains(nativeList.get(start+matched))) return nativeList;
        List<Object> out = new ArrayList<>(nativeList);
        out.addAll(start+matched,recent.subList(matched,limit));
        return out;
    }

    static void recent(XposedModule module, ClassLoader loader, boolean modern) throws ReflectiveOperationException {
        Class<?> provider = loader.loadClass(modern ? "fsi" : "fof");
        Class<?> adapter = loader.loadClass(modern ? "fse" : "fob");
        Method flags = loader.loadClass(modern ? "frb" : "fmy").getDeclaredMethod("e");
        flags.setAccessible(true);
        Method build = provider.getDeclaredMethod("k",Context.class,boolean.class);
        Method copy = build.getReturnType().getDeclaredMethod(modern ? "n" : "o", Collection.class);
        copy.setAccessible(true);
        Field unpinned = field(adapter,"o"), pinned = field(adapter,"p");
        ThreadLocal<Query> scope = new ThreadLocal<>();
        module.hook(provider.getDeclaredMethod("j",Context.class,String.class,String[].class,String.class))
                .intercept(chain -> {
            Object result = chain.proceed();
            Query query = scope.get();
            if (query!=null && query.rows==null && result instanceof List<?> rows
                    && "timestamp DESC".equals(chain.getArgs().get(3))) query.rows=rows;
            return result;
        });
        module.hook(build).intercept(chain -> {
            if (!FeatureConfig.enabled(UpstreamFeature.RECENT) || scope.get()!=null) return chain.proceed();
            Query query = new Query();
            Object result;
            scope.set(query);
            try { result = chain.proceed(); } finally { scope.remove(); }
            try {
                if (result instanceof List<?> list) {
                    List<?> extended = expand(list,query.rows,(Boolean)chain.getArgs().get(1),flags);
                    if (extended != list) return copy.invoke(null,extended);
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {}
            return result;
        });
        module.hook(adapter.getDeclaredMethod("F")).intercept(chain -> {
            if (FeatureConfig.enabled(UpstreamFeature.RECENT)) {
                try {
                    int n = unpinned.getInt(chain.getThisObject()), p = pinned.getInt(chain.getThisObject());
                    if (n>=0 && p>=0 && n<=100-p) return null;
                } catch (ReflectiveOperationException | RuntimeException ignored) {}
            }
            return chain.proceed();
        });
    }

    static final class Offer {
        final Object deque;
        final List<Object> evicted = new ArrayList<>();
        Offer(Object deque) { this.deque = deque; }
    }

    static void undo(XposedModule module, ClassLoader loader, boolean modern) throws ReflectiveOperationException {
        Class<?> owner = loader.loadClass(modern ? "sei" : "rsx");
        Class<?> item = loader.loadClass(modern ? "set" : "rti");
        Field stack = field(owner,"c"), entries = field(stack.getType(),"c");
        Class<?> deque = loader.loadClass(modern ? "acuo" : "abwa");
        if (entries.getType()!=deque) throw new NoSuchFieldException();
        Method prepend = deque.getDeclaredMethod("addFirst",Object.class);
        prepend.setAccessible(true);
        ThreadLocal<Offer> scope = new ThreadLocal<>();
        // Let both stock eviction loops terminate. Restore only their head removals,
        // leaving merges, explicit undo, session changes and editor resets untouched.
        module.hook(deque.getDeclaredMethod("removeFirst")).intercept(chain -> {
            Object removed = chain.proceed();
            Offer offer=scope.get();
            if (offer!=null && offer.deque==chain.getThisObject() && item.isInstance(removed))
                offer.evicted.add(removed);
            return removed;
        });
        module.hook(owner.getDeclaredMethod("t",loader.loadClass(modern ? "pga" : "oxb"))).intercept(chain -> {
            if (!FeatureConfig.enabled(UpstreamFeature.HISTORY) || scope.get()!=null) return chain.proceed();
            Object target;
            try { target = entries.get(stack.get(chain.getThisObject())); }
            catch (ReflectiveOperationException | RuntimeException ignored) { return chain.proceed(); }
            Offer offer = new Offer(target);
            Object result;
            scope.set(offer);
            try { result = chain.proceed(); } finally { scope.remove(); }
            try {
                if (entries.get(stack.get(chain.getThisObject())) == target)
                    for (int i=offer.evicted.size()-1; i>=0; i--) prepend.invoke(target,offer.evicted.get(i));
            } catch (ReflectiveOperationException | RuntimeException ignored) {}
            return result;
        });
    }
}
