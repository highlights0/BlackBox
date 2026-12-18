package top.niunaijun.blackbox.utils.compat;

import java.lang.reflect.Field;

/** Keeps provider call identities separate from the Context's shared attribution source. */
public final class AttributionSourceCompat {
    private AttributionSourceCompat() {
    }

    public static Object withIdentity(Object source, String packageName, int uid)
            throws ReflectiveOperationException {
        Class<?> sourceClass = source.getClass();
        Class<?> builderClass = Class.forName("android.content.AttributionSource$Builder");
        Object builder = builderClass.getConstructor(sourceClass).newInstance(source);
        Object copy = builderClass.getMethod("build").invoke(builder);
        // Builder has no setUid() on some releases. Its copy constructor retains
        // the token, tag and chain; modify only the newly built head state.
        Field stateField = sourceClass.getDeclaredField("mAttributionSourceState");
        stateField.setAccessible(true);
        Object state = stateField.get(copy);
        state.getClass().getField("uid").setInt(state, uid);
        state.getClass().getField("packageName").set(state, packageName);
        return copy;
    }
}
