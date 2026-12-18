import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ResolveInfo;
import android.os.Binder;
import android.os.Looper;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.List;

import top.niunaijun.blackbox.fake.frameworks.BPackageManager;
import top.niunaijun.blackbox.fake.frameworks.BlackManager;
import top.niunaijun.blackbox.fake.service.IPackageManagerProxy;

/** Exercises the packaged query hook with both Android Binder flags signatures. */
public final class QueryBroadcastReceiversTest {
    public static void main(String[] args) {
        try {
            run();
        } catch (Throwable error) {
            error.printStackTrace();
            System.exit(1);
        }
    }

    private static void run() throws Exception {
        if (Looper.getMainLooper() == null) Looper.prepareMainLooper();
        final Intent intent = new Intent("test.login.ROUTE");
        final ResolveInfo receiver = new ResolveInfo();
        receiver.activityInfo = new ActivityInfo();
        receiver.activityInfo.packageName = "test.login";
        receiver.activityInfo.name = "test.login.RouterReceiver";
        final int[] calls = {0};
        Binder binder = new Binder();
        Class<?> serviceClass = Class.forName(
                "top.niunaijun.blackbox.core.system.pm.IBPackageManagerService");
        Object service = Proxy.newProxyInstance(serviceClass.getClassLoader(),
                new Class<?>[]{serviceClass}, (proxy, method, values) -> {
                    if ("asBinder".equals(method.getName())) return binder;
                    if ("queryBroadcastReceivers".equals(method.getName())) {
                        if (values[0] != intent || ((Integer) values[1]) != 0x200
                                || !"test/login".equals(values[2]) || ((Integer) values[3]) != 0) {
                            throw new AssertionError("Query arguments were not preserved");
                        }
                        calls[0]++;
                        return Collections.singletonList(receiver);
                    }
                    throw new AssertionError("Unexpected service call: " + method.getName());
                });
        Field field = BlackManager.class.getDeclaredField("mService");
        field.setAccessible(true);
        Object previous = field.get(BPackageManager.get());
        field.set(BPackageManager.get(), service);
        try {
            Object hook = new IPackageManagerProxy.QueryBroadcastReceivers();
            Method invoke = hook.getClass().getDeclaredMethod(
                    "hook", Object.class, Method.class, Object[].class);
            invoke.setAccessible(true);
            for (Object flags : new Object[]{Integer.valueOf(0x200), Long.valueOf(0x200)}) {
                Object slice = invoke.invoke(hook, null, null,
                        new Object[]{intent, "test/login", flags, Integer.valueOf(0)});
                List<?> receivers = (List<?>) slice.getClass().getMethod("getList").invoke(slice);
                if (receivers.size() != 1 || receivers.get(0) != receiver) {
                    throw new AssertionError("Receiver result lost");
                }
                System.out.println("PASS queryIntentReceivers with " + flags.getClass().getSimpleName());
            }
            if (calls[0] != 2) throw new AssertionError("Query not dispatched");
            System.out.println("Passed 2 receiver query tests.");
        } finally {
            field.set(BPackageManager.get(), previous);
        }
    }
}
