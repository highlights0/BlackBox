import java.io.File;
import top.niunaijun.blackbox.core.system.accounts.AccountSettingsStore;

public final class AccountSettingsStoreTest {
    private static int passed;

    private static void check(String name, boolean value) {
        if (!value) throw new AssertionError(name);
        System.out.println("PASS " + name);
        passed++;
    }

    public static void main(String[] args) {
        File root = new File("/data/local/tmp/blackbox-account-settings-test-" + android.os.Process.myPid());
        File user0 = new File(root, "0");
        File user1 = new File(root, "1");
        String key = "USERCENTER_ACCOUNT_LOGIN";
        try {
            check("empty space starts logged out", "2".equals(AccountSettingsStore.get(user0, key)));
            check("empty hash has no device value", AccountSettingsStore.get(user0, "USERCENTER_ACCOUNT_TOKEN_HASH") == null);
            AccountSettingsStore.put(user0, key, "1");
            check("login state is persisted", "1".equals(AccountSettingsStore.get(new File(root, "0"), key)));
            check("other space remains logged out", "2".equals(AccountSettingsStore.get(user1, key)));
            AccountSettingsStore.put(user0, "USERCENTER_ACCOUNT_TOKEN_HASH", "123");
            check("hash write preserves login", "1".equals(AccountSettingsStore.get(user0, key)));
            check("hash belongs to its space", "123".equals(AccountSettingsStore.get(user0, "USERCENTER_ACCOUNT_TOKEN_HASH"))
                    && AccountSettingsStore.get(user1, "USERCENTER_ACCOUNT_TOKEN_HASH") == null);
            AccountSettingsStore.put(user0, key, null);
            check("removed login returns logged out", "2".equals(AccountSettingsStore.get(user0, key)));
            boolean rejected = false;
            try { AccountSettingsStore.put(user0, "screen_brightness", "1"); }
            catch (IllegalArgumentException expected) { rejected = true; }
            check("ordinary system settings rejected", rejected);
            System.out.println("Passed " + passed + " virtual account settings tests.");
        } catch (Throwable error) {
            error.printStackTrace();
            System.exit(1);
        } finally {
            new File(user0, ".account-settings.properties").delete();
            user0.delete();
            user1.delete();
            root.delete();
        }
    }
}
