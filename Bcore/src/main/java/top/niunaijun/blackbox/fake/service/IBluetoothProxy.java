package top.niunaijun.blackbox.fake.service;

import android.os.IInterface;

import java.lang.reflect.Method;

import top.niunaijun.blackbox.fake.hook.BinderInvocationStub;
import top.niunaijun.blackbox.fake.hook.MethodHook;
import top.niunaijun.blackbox.fake.hook.ProxyMethod;
import top.niunaijun.blackbox.utils.MethodParameterUtils;

/**
 * Created by BlackBox.
 *
 * <p>Wraps an {@code IBluetooth} interface and rewrites any {@code AttributionSource}
 * argument to the host identity before forwarding. Chromium's audio initialization calls
 * {@code BluetoothAdapter.getProfileConnectionState}, which otherwise carries the guest's
 * virtual uid and crashes on Android 14+ with an AttributionSource mismatch.</p>
 */
public class IBluetoothProxy extends BinderInvocationStub {
    public static final String TAG = "BluetoothStub";

    private final IInterface mBluetooth;

    public IBluetoothProxy(IInterface bluetooth) {
        super(bluetooth.asBinder());
        mBluetooth = bluetooth;
    }

    @Override
    protected Object getWho() {
        return mBluetooth;
    }

    @Override
    protected void inject(Object baseInvocation, Object proxyInvocation) {
    }

    @Override
    public boolean isBadEnv() {
        return false;
    }

    @Override
    public Object getProxyInvocation() {
        return super.getProxyInvocation();
    }

    @ProxyMethod("getProfileConnectionState")
    public static class GetProfileConnectionState extends MethodHook {
        @Override
        protected Object hook(Object who, Method method, Object[] args) throws Throwable {
            MethodParameterUtils.fixAttributionSourceArgs(args);
            return method.invoke(who, args);
        }
    }
}
