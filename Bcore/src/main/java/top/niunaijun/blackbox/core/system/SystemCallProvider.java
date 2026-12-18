package top.niunaijun.blackbox.core.system;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.IOException;

import top.niunaijun.blackbox.core.env.BEnvironment;
import top.niunaijun.blackbox.core.system.accounts.AccountSettingsObservers;
import top.niunaijun.blackbox.core.system.accounts.AccountSettingsStore;
import top.niunaijun.blackbox.utils.Slog;
import top.niunaijun.blackbox.utils.compat.AccountSettingsCompat;
import top.niunaijun.blackbox.utils.compat.BundleCompat;

/**
 * Created by Milk on 3/31/21.
 * * ∧＿∧
 * (`･ω･∥
 * 丶　つ０
 * しーＪ
 * 此处无Bug
 */
public class SystemCallProvider extends ContentProvider {
    public static final String TAG = "SystemCallProvider";
    private final AccountSettingsObservers mAccountObservers = new AccountSettingsObservers();

    @Override
    public boolean onCreate() {
        return initSystem();
    }

    private boolean initSystem() {
        BlackBoxSystem.getSystem().startup();
        return true;
    }

    @Nullable
    @Override
    public Bundle call(@NonNull String method, @Nullable String arg, @Nullable Bundle extras) {
        if (AccountSettingsCompat.METHOD.equals(method)) {
            ProcessRecord caller = BProcessManagerService.get().findProcessByPid(Binder.getCallingPid());
            if (caller == null || extras == null) {
                throw new SecurityException("Unknown virtual account settings caller");
            }
            String operation = extras.getString("operation");
            Bundle result = new Bundle();
            if ("UNREGISTER".equals(operation)) {
                mAccountObservers.unregister(caller.userId, extras.getBinder("observer"));
                return result;
            }
            if (!AccountSettingsStore.contains(arg)) throw new IllegalArgumentException("Unsupported account setting");
            if ("REGISTER".equals(operation)) {
                mAccountObservers.register(caller.userId, arg, extras.getBinder("observer"));
                return result;
            }
            try {
                if ("GET_system".equals(operation)) {
                    result.putString("value", AccountSettingsStore.get(
                            BEnvironment.getDataDir(AccountSettingsCompat.ACCOUNT_PACKAGE, caller.userId), arg));
                } else if ("PUT_system".equals(operation) || "DELETE_system".equals(operation)) {
                    String value = "PUT_system".equals(operation) ? extras.getString("value") : null;
                    AccountSettingsStore.put(BEnvironment.getDataDir(AccountSettingsCompat.ACCOUNT_PACKAGE, caller.userId), arg, value);
                    result.putInt("rows", 1);
                    mAccountObservers.notifyChange(caller.userId, arg);
                } else {
                    throw new IllegalArgumentException("Unsupported account settings operation");
                }
            } catch (IOException e) {
                throw new IllegalStateException("Cannot persist virtual account settings", e);
            }
            return result;
        }
        Slog.d(TAG, "call: " + method + ", " + extras);
        if ("VM".equals(method)) {
            Bundle bundle = new Bundle();
            if (extras != null) {
                String name = extras.getString("_B_|_server_name_");
                BundleCompat.putBinder(bundle, "_B_|_server_", ServiceManager.getService(name));
            }
            return bundle;
        }
        return super.call(method, arg, extras);
    }

    @Nullable
    @Override
    public Cursor query(@NonNull Uri uri, @Nullable String[] projection, @Nullable String selection, @Nullable String[] selectionArgs, @Nullable String sortOrder) {
        return null;
    }

    @Nullable
    @Override
    public String getType(@NonNull Uri uri) {
        return null;
    }

    @Nullable
    @Override
    public Uri insert(@NonNull Uri uri, @Nullable ContentValues values) {
        return null;
    }

    @Override
    public int delete(@NonNull Uri uri, @Nullable String selection, @Nullable String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(@NonNull Uri uri, @Nullable ContentValues values, @Nullable String selection, @Nullable String[] selectionArgs) {
        return 0;
    }
}
