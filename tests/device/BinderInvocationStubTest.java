import android.os.IBinder;
import android.os.RemoteException;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;

import top.niunaijun.blackbox.fake.hook.BinderInvocationStub;

/** Run with app_process and the debug APK on Android 12+; no app data is changed. */
public final class BinderInvocationStubTest {
    private static int passed;

    private static BinderInvocationStub wrap(IBinder binder) {
        return new BinderInvocationStub(binder) {
            @Override
            protected Object getWho() {
                return null;
            }

            @Override
            protected void inject(Object base, Object proxy) {
            }

            @Override
            public boolean isBadEnv() {
                return false;
            }
        };
    }

    private static IBinder binder(Object result) {
        return (IBinder) Proxy.newProxyInstance(IBinder.class.getClassLoader(),
                new Class<?>[]{IBinder.class}, (proxy, method, args) -> {
                    if ("getExtension".equals(method.getName())) {
                        if (result instanceof Throwable) {
                            throw (Throwable) result;
                        }
                        return result;
                    }
                    throw new AssertionError("Unexpected binder call: " + method);
                });
    }

    private static Object getExtension(IBinder binder) throws Throwable {
        try {
            // Invoke the runtime interface, just as the ROM does. This also checks
            // that D8 has preserved dispatch to our hidden-method implementation.
            return IBinder.class.getMethod("getExtension").invoke(binder);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    private static void check(String name, boolean result) {
        if (!result) {
            throw new AssertionError(name);
        }
        System.out.println("PASS " + name);
        passed++;
    }

    public static void main(String[] args) {
        try {
            runTests();
        } catch (Throwable error) {
            error.printStackTrace();
            System.exit(1);
        }
    }

    private static void runTests() throws Throwable {
        IBinder extension = binder(null);
        check("extension binder identity", getExtension(wrap(binder(extension))) == extension);
        check("missing extension stays null", getExtension(wrap(binder(null))) == null);
        for (Throwable expected : new Throwable[]{new RemoteException("dead service"),
                new IllegalStateException("service failure"), new AssertionError("service error")}) {
            Throwable actual = null;
            try {
                getExtension(wrap(binder(expected)));
            } catch (Throwable error) {
                actual = error;
            }
            check("preserves " + expected.getClass().getSimpleName(), actual == expected);
        }
        System.out.println("Passed " + passed + " binder extension tests.");
    }
}
