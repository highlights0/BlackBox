package top.niunaijun.blackbox.utils.compat;

import android.net.Uri;
import android.os.Bundle;
import android.os.IInterface;

import java.lang.reflect.Method;

import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.app.BActivityThread;
import top.niunaijun.blackbox.core.env.AppSystemEnv;
import top.niunaijun.blackbox.core.system.accounts.AccountSettingsStore;
import top.niunaijun.blackbox.proxy.ProxyManifest;
import top.niunaijun.blackbox.utils.provider.ProviderCall;

public final class AccountSettingsCompat {
    public static final String METHOD = "_B_account_settings_";
    public static final String ACCOUNT_PACKAGE = "com.oplus.account";

    private AccountSettingsCompat() {
    }

    private static boolean isVirtualAccount() {
        return BActivityThread.isThreadInit() && BActivityThread.getAppConfig() != null
                && !AppSystemEnv.isHostPackage(ACCOUNT_PACKAGE)
                && BlackBoxCore.getBPackageManager().isInstalled(ACCOUNT_PACKAGE, BActivityThread.getUserId());
    }

    public static Bundle call(Method method, Object[] args) {
        if (!"call".equals(method.getName()) || args == null) return null;
        for (int i = 0; i + 1 < args.length; i++) {
            Object operation = args[i];
            if (!("GET_system".equals(operation) || "PUT_system".equals(operation)
                    || "DELETE_system".equals(operation))) continue;
            if (!(args[i + 1] instanceof String)
                    || !AccountSettingsStore.contains((String) args[i + 1]) || !isVirtualAccount()) return null;
            Bundle request = new Bundle();
            request.putString("operation", (String) operation);
            if (i + 2 < args.length && args[i + 2] instanceof Bundle) {
                request.putString("value", ((Bundle) args[i + 2]).getString("value"));
            }
            Bundle result = ProviderCall.callSafely(ProxyManifest.getBindProvider(), METHOD,
                    (String) args[i + 1], request);
            if (result == null) throw new IllegalStateException("Virtual account settings unavailable");
            return result;
        }
        return null;
    }

    public static boolean registerObserver(Uri uri, IInterface observer) {
        if (uri == null || !"settings".equals(uri.getAuthority())
                || uri.getPathSegments().size() != 2 || !"system".equals(uri.getPathSegments().get(0))
                || !AccountSettingsStore.contains(uri.getLastPathSegment()) || !isVirtualAccount()) return false;
        observerCall("REGISTER", uri.getLastPathSegment(), observer);
        return true;
    }

    public static void unregisterObserver(IInterface observer) {
        if (isVirtualAccount()) observerCall("UNREGISTER", null, observer);
    }

    private static void observerCall(String operation, String key, IInterface observer) {
        if (observer == null) return;
        Bundle request = new Bundle();
        request.putString("operation", operation);
        request.putBinder("observer", observer.asBinder());
        if (ProviderCall.callSafely(ProxyManifest.getBindProvider(), METHOD, key, request) == null) {
            throw new IllegalStateException("Virtual account observer unavailable");
        }
    }
}
