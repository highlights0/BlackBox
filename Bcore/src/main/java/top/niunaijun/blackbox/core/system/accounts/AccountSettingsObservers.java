package top.niunaijun.blackbox.core.system.accounts;

import android.database.IContentObserver;
import android.os.IBinder;
import android.os.RemoteCallbackList;
import android.os.RemoteException;
import android.provider.Settings;

import java.util.HashMap;
import java.util.Map;

/** Delivers the original settings URI so SDK caches invalidate after login/logout. */
public final class AccountSettingsObservers {
    private final Map<Integer, Map<String, RemoteCallbackList<IContentObserver>>> mUsers = new HashMap<>();

    public synchronized void register(int userId, String key, IBinder observer) {
        if (!AccountSettingsStore.contains(key) || observer == null) return;
        Map<String, RemoteCallbackList<IContentObserver>> settings = mUsers.get(userId);
        if (settings == null) {
            settings = new HashMap<>();
            mUsers.put(userId, settings);
        }
        RemoteCallbackList<IContentObserver> callbacks = settings.get(key);
        if (callbacks == null) {
            callbacks = new RemoteCallbackList<>();
            settings.put(key, callbacks);
        }
        callbacks.register(IContentObserver.Stub.asInterface(observer));
    }

    public synchronized void unregister(int userId, IBinder observer) {
        Map<String, RemoteCallbackList<IContentObserver>> settings = mUsers.get(userId);
        if (settings == null || observer == null) return;
        IContentObserver callback = IContentObserver.Stub.asInterface(observer);
        for (RemoteCallbackList<IContentObserver> callbacks : settings.values()) callbacks.unregister(callback);
    }

    public synchronized void notifyChange(int userId, String key) {
        Map<String, RemoteCallbackList<IContentObserver>> settings = mUsers.get(userId);
        if (settings == null) return;
        RemoteCallbackList<IContentObserver> callbacks = settings.get(key);
        if (callbacks == null) return;
        int count = callbacks.beginBroadcast();
        try {
            for (int i = 0; i < count; i++) {
                try {
                    callbacks.getBroadcastItem(i).onChange(false, Settings.System.getUriFor(key), userId);
                } catch (RemoteException ignored) {
                    // RemoteCallbackList removes dead clients.
                }
            }
        } finally {
            callbacks.finishBroadcast();
        }
    }
}
