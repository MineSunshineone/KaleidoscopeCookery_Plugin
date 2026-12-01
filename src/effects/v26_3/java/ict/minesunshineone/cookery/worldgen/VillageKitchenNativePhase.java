package ict.minesunshineone.cookery.worldgen;

import java.lang.invoke.MethodHandle;
import java.util.Set;
import java.util.function.BiFunction;

/** Server-loader surface; the transient processor and liquid exclusions last for one native placement. */
public final class VillageKitchenNativePhase {
    public static volatile MethodHandle nativePlace;
    public static volatile Class<?> liquidContainer;
    public static volatile BiFunction<Object,Object,Object[]> append;
    private static final ThreadLocal<Object[]> SCOPE = new ThreadLocal<>();

    private VillageKitchenNativePhase() {}

    public static boolean place(Object template,Object level,Object pos,Object ref,Object settings,Object random,
                                int flags,Object element) throws Throwable {
        var previous = SCOPE.get();
        var handler = append;
        var binding = handler == null ? null : handler.apply(element,settings);
        if (binding != null) SCOPE.set(new Object[]{template,level,binding[1]});
        else if (previous != null) SCOPE.remove();
        try {
            return (boolean) nativePlace.invokeExact(template,level,pos,ref,settings,random,flags);
        } finally {
            if (previous != null) SCOPE.set(previous);
            else SCOPE.remove();
            if (binding != null) ((Runnable)binding[0]).run();
        }
    }

    public static boolean canContainLiquid(Object block,Object level,Object template) {
        if (!liquidContainer.isInstance(block)) return false;
        var scope = SCOPE.get();
        return scope == null || scope[0] != template || scope[1] != level || !((Set<?>)scope[2]).contains(block);
    }
}
