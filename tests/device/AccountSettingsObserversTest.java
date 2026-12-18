import android.net.Uri;
import android.os.Binder;
import android.os.IInterface;
import android.provider.Settings;

import java.lang.reflect.Proxy;

import top.niunaijun.blackbox.core.system.accounts.AccountSettingsObservers;

public final class AccountSettingsObserversTest {
    private static int passed;

    private static void check(String name, boolean value) {
        if (!value) throw new AssertionError(name);
        System.out.println("PASS " + name);
        passed++;
    }

    private static Binder observer(int[] calls, Uri[] lastUri, int[] lastUser) throws Exception {
        Class<?> type = Class.forName("android.database.IContentObserver");
        Binder binder = new Binder();
        IInterface callback = (IInterface) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, values) -> {
                    if ("asBinder".equals(method.getName())) return binder;
                    if ("onChange".equals(method.getName())) {
                        calls[0]++;
                        lastUri[0] = (Uri) values[1];
                        lastUser[0] = (Integer) values[2];
                        return null;
                    }
                    throw new AssertionError("Unexpected observer call: " + method.getName());
                });
        binder.attachInterface(callback, "android.database.IContentObserver");
        return binder;
    }

    public static void main(String[] args) {
        try {
            AccountSettingsObservers observers = new AccountSettingsObservers();
            String login = "USERCENTER_ACCOUNT_LOGIN";
            String hash = "USERCENTER_ACCOUNT_TOKEN_HASH";
            int[] calls0 = {0}, calls1 = {0}, user0 = {-1}, user1 = {-1};
            Uri[] uri0 = {null}, uri1 = {null};
            Binder observer0 = observer(calls0, uri0, user0);
            Binder observer1 = observer(calls1, uri1, user1);
            observers.register(0, login, observer0);
            observers.register(0, hash, observer0);
            observers.register(1, login, observer1);
            observers.notifyChange(0, login);
            check("login invalidates its space cache", calls0[0] == 1 && user0[0] == 0);
            check("callback uses original settings URI", Settings.System.getUriFor(login).equals(uri0[0]));
            check("other space receives no callback", calls1[0] == 0);
            observers.notifyChange(0, hash);
            check("one observer can watch multiple keys", calls0[0] == 2 && Settings.System.getUriFor(hash).equals(uri0[0]));
            observers.unregister(0, observer0);
            observers.notifyChange(0, login);
            observers.notifyChange(0, hash);
            check("unregister removes all watched keys", calls0[0] == 2);
            observers.notifyChange(1, login);
            check("unregister preserves other spaces", calls1[0] == 1 && user1[0] == 1);
            observers.unregister(1, observer1);
            System.out.println("Passed " + passed + " account observer tests.");
        } catch (Throwable error) {
            error.printStackTrace();
            System.exit(1);
        }
    }
}
