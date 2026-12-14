package nl.townsandkingdoms.core.compat.arsjar;

/** Tracks nested Mob Jar renders on this thread without keeping any entity references. */
public final class JarRenderContext {
    private static final ThreadLocal<Integer> DEPTH = ThreadLocal.withInitial(() -> 0);

    private JarRenderContext() {}

    public static boolean active() {
        return DEPTH.get() > 0;
    }

    public static void enter() {
        DEPTH.set(DEPTH.get() + 1);
    }

    public static void leave() {
        DEPTH.set(DEPTH.get() - 1);
    }
}
