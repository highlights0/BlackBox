package top.niunaijun.blackbox.fake.service;

import android.os.IInterface;

import java.lang.reflect.Method;

import black.android.bluetooth.BRIBluetoothManagerStub;
import black.android.os.BRServiceManager;
import top.niunaijun.blackbox.fake.hook.BinderInvocationStub;
import top.niunaijun.blackbox.fake.hook.MethodHook;
import top.niunaijun.blackbox.fake.hook.ProxyMethod;

/**
 * Created by BlackBox.
 *
 * <p>Virtualizes the {@code bluetooth_manager} service so that the {@code IBluetooth}
 * handle returned by {@code registerAdapter} can be wrapped. The wrapped handle rewrites
 * {@code AttributionSource} arguments before they reach the real Bluetooth service,
 * otherwise Android 14+ rejects the call with
 * {@code SecurityException: Calling uid ... doesn't match source uid ...}.</p>
 */
public class IBluetoothManagerProxy extends BinderInvocationStub {
    public static final String TAG = "BluetoothManagerStub";
    public static final String SERVICE_NAME = "bluetooth_manager";

    public IBluetoothManagerProxy() {
        super(BRServiceManager.get().getService(SERVICE_NAME));
    }

    @Override
    protected Object getWho() {
        return BRIBluetoothManagerStub.get().asInterface(BRServiceManager.get().getService(SERVICE_NAME));
    }

    @Override
    protected void inject(Object baseInvocation, Object proxyInvocation) {
        replaceSystemService(SERVICE_NAME);
    }

    @Override
    public boolean isBadEnv() {
        return false;
    }

    @ProxyMethod("registerAdapter")
    public static class RegisterAdapter extends MethodHook {
        @Override
        protected Object hook(Object who, Method method, Object[] args) throws Throwable {
            IInterface bluetooth = (IInterface) method.invoke(who, args);
            if (bluetooth == null) {
                return null;
            }
            IBluetoothProxy proxy = new IBluetoothProxy(bluetooth);
            proxy.injectHook();
            return proxy.getProxyInvocation();
        }
    }
}
