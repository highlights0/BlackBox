import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.os.Binder;
import android.os.Looper;
import android.os.Parcel;
import android.os.Parcelable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.List;

import top.niunaijun.blackbox.fake.frameworks.BPackageManager;
import top.niunaijun.blackbox.fake.frameworks.BlackManager;
import top.niunaijun.blackbox.fake.service.IPackageManagerProxy;

/** Uses the device's real IPackageManager interface, including its return type cast. */
public final class PackageManagerListTest {
    private static int passed;

    private static void check(String name, boolean value) {
        if (!value) throw new AssertionError(name);
        System.out.println("PASS " + name);
        passed++;
    }

    private static Method find(Class<?> type, String name) {
        for (Method method : type.getMethods()) if (name.equals(method.getName())) return method;
        throw new AssertionError("Missing package manager method: " + name);
    }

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
        PackageInfo pkg = new PackageInfo();
        pkg.packageName = "test.virtual.game";
        pkg.applicationInfo = new ApplicationInfo();
        pkg.applicationInfo.packageName = pkg.packageName;
        final boolean[] empty = {false};
        Binder binder = new Binder();
        Class<?> serviceType = Class.forName("top.niunaijun.blackbox.core.system.pm.IBPackageManagerService");
        Object service = Proxy.newProxyInstance(serviceType.getClassLoader(), new Class<?>[]{serviceType},
                (proxy, method, values) -> {
                    if ("asBinder".equals(method.getName())) return binder;
                    if ("getInstalledPackages".equals(method.getName())) {
                        return empty[0] ? Collections.emptyList() : Collections.singletonList(pkg);
                    }
                    if ("getInstalledApplications".equals(method.getName())) {
                        return empty[0] ? Collections.emptyList() : Collections.singletonList(pkg.applicationInfo);
                    }
                    throw new AssertionError("Unexpected virtual PM call: " + method.getName());
                });
        Field field = BlackManager.class.getDeclaredField("mService");
        field.setAccessible(true);
        Object previous = field.get(BPackageManager.get());
        field.set(BPackageManager.get(), service);
        try {
            Class<?> pmType = Class.forName("android.content.pm.IPackageManager");
            Object proxy = Proxy.newProxyInstance(pmType.getClassLoader(), new Class<?>[]{pmType},
                    (target, method, values) -> {
                        Object hook = "getInstalledPackages".equals(method.getName())
                                ? new IPackageManagerProxy.GetInstalledPackages()
                                : new IPackageManagerProxy.GetInstalledApplications();
                        Method invoke = hook.getClass().getDeclaredMethod("hook", Object.class, Method.class, Object[].class);
                        invoke.setAccessible(true);
                        return invoke.invoke(hook, null, method, values);
                    });
            for (String name : new String[]{"getInstalledPackages", "getInstalledApplications"}) {
                Method method = find(pmType, name);
                Object flags = method.getParameterTypes()[0] == long.class ? (Object) Long.valueOf(0) : Integer.valueOf(0);
                Object result = method.invoke(proxy, flags, 0);
                check(name + " matches device return type", method.getReturnType().isInstance(result));
                List<?> list = (List<?>) result.getClass().getMethod("getList").invoke(result);
                check(name + " preserves virtual entries", list.size() == 1);
                Parcel parcel = Parcel.obtain();
                try {
                    ((Parcelable) result).writeToParcel(parcel, 0);
                    parcel.setDataPosition(0);
                    Parcelable.Creator<?> creator = (Parcelable.Creator<?>) result.getClass().getField("CREATOR").get(null);
                    Object restored = creator.createFromParcel(parcel);
                    List<?> restoredList = (List<?>) restored.getClass().getMethod("getList").invoke(restored);
                    Object item = restoredList.get(0);
                    String restoredPackage = item instanceof PackageInfo
                            ? ((PackageInfo) item).packageName : ((ApplicationInfo) item).packageName;
                    check(name + " survives parcel round trip", pkg.packageName.equals(restoredPackage));
                } finally {
                    parcel.recycle();
                }
                empty[0] = true;
                Object emptyResult = method.invoke(proxy, flags, 0);
                check(name + " supports empty space", ((List<?>) emptyResult.getClass().getMethod("getList").invoke(emptyResult)).isEmpty());
                empty[0] = false;
            }
            System.out.println("Passed " + passed + " package manager list tests.");
        } finally {
            field.set(BPackageManager.get(), previous);
        }
    }
}
