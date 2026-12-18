package top.niunaijun.blackbox.core.system.accounts;

import android.util.AtomicFile;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Properties;

/** Vendor account state belongs to a virtual user, like the account database. */
public final class AccountSettingsStore {
    private AccountSettingsStore() {
    }

    public static boolean contains(String key) {
        return "USERCENTER_ACCOUNT_LOGIN".equals(key)
                || "USERCENTER_ACCOUNT_TOKEN_HASH".equals(key)
                || "USERCENTER_ACCOUNT_USERINFO_HASH".equals(key)
                || "USERCENTER_ACCOUNT_SERVER_DIFF_TIME".equals(key)
                || "SETTINGS_ACCOUNT_SDK_CONFIG_KEY".equals(key)
                || "SETTINGS_ACCOUNT_SDK_TRACK_VERSION".equals(key);
    }

    private static AtomicFile file(File userDir) {
        return new AtomicFile(new File(userDir, ".account-settings.properties"));
    }

    private static Properties read(AtomicFile file) throws IOException {
        Properties values = new Properties();
        if (file.getBaseFile().exists() || new File(file.getBaseFile() + ".bak").exists()) {
            try (FileInputStream input = file.openRead()) {
                values.load(input);
            }
        }
        return values;
    }

    public static synchronized String get(File userDir, String key) throws IOException {
        if (!contains(key)) throw new IllegalArgumentException("Unsupported account setting");
        String fallback = "USERCENTER_ACCOUNT_LOGIN".equals(key) ? "2" : null;
        return read(file(userDir)).getProperty(key, fallback);
    }

    public static synchronized void put(File userDir, String key, String value) throws IOException {
        if (!contains(key)) throw new IllegalArgumentException("Unsupported account setting");
        if (!userDir.isDirectory() && !userDir.mkdirs()) {
            throw new IOException("Cannot create virtual user directory");
        }
        AtomicFile file = file(userDir);
        Properties values = read(file);
        if (value == null) values.remove(key);
        else values.setProperty(key, value);
        FileOutputStream output = file.startWrite();
        try {
            values.store(output, "Virtual account settings");
            file.finishWrite(output);
        } catch (IOException | RuntimeException e) {
            file.failWrite(output);
            throw e;
        }
    }
}
