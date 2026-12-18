import java.lang.reflect.Method;

import top.niunaijun.blackbox.utils.compat.AttributionSourceCompat;

/** Device regression for provider identity copies; requires Android 12+. */
public final class AttributionSourceCompatTest {
    private static int passed;

    private static Object makeSource(int uid, String pkg, String tag, Object next) throws Exception {
        Class<?> source = Class.forName("android.content.AttributionSource");
        Class<?> builder = Class.forName("android.content.AttributionSource$Builder");
        Object value = builder.getConstructor(int.class).newInstance(uid);
        builder.getMethod("setPackageName", String.class).invoke(value, pkg);
        builder.getMethod("setAttributionTag", String.class).invoke(value, tag);
        if (next != null) {
            builder.getMethod("setNext", source).invoke(value, next);
        }
        return builder.getMethod("build").invoke(value);
    }

    private static Object get(Object source, String method) throws Exception {
        Method getter = source.getClass().getMethod(method);
        return getter.invoke(source);
    }

    private static void check(String name, boolean value) {
        if (!value) throw new AssertionError(name);
        System.out.println("PASS " + name);
        passed++;
    }

    public static void main(String[] args) {
        try {
            Object next = makeSource(10498, "test.host", "next", null);
            Object original = makeSource(10498, "test.host", "login", next);
            Object virtual = AttributionSourceCompat.withIdentity(original, "test.guest", 10005);
            check("new source object", virtual != original);
            check("virtual caller uid", Integer.valueOf(10005).equals(get(virtual, "getUid")));
            check("virtual caller package", "test.guest".equals(get(virtual, "getPackageName")));
            check("context uid unchanged", Integer.valueOf(10498).equals(get(original, "getUid")));
            check("context package unchanged", "test.host".equals(get(original, "getPackageName")));
            check("attribution tag retained", "login".equals(get(virtual, "getAttributionTag")));
            Object virtualNext = get(virtual, "getNext");
            check("next attribution retained", "next".equals(get(virtualNext, "getAttributionTag")));
            check("next uid unchanged", Integer.valueOf(10498).equals(get(virtualNext, "getUid")));
            Object system = AttributionSourceCompat.withIdentity(virtual, "test.host", 10498);
            check("system caller uid", Integer.valueOf(10498).equals(get(system, "getUid")));
            check("system caller package", "test.host".equals(get(system, "getPackageName")));
            check("virtual source remains independent", Integer.valueOf(10005).equals(get(virtual, "getUid")));
            System.out.println("Passed " + passed + " attribution source tests.");
        } catch (Throwable error) {
            error.printStackTrace();
            System.exit(1);
        }
    }
}
