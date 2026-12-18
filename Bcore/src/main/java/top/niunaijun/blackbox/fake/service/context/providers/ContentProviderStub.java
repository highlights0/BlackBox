package top.niunaijun.blackbox.fake.service.context.providers;

import android.os.IInterface;
import android.os.Bundle;

import java.lang.reflect.Method;

import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.app.BActivityThread;
import top.niunaijun.blackbox.fake.hook.ClassInvocationStub;
import top.niunaijun.blackbox.utils.compat.AttributionSourceCompat;
import top.niunaijun.blackbox.utils.compat.BuildCompat;
import top.niunaijun.blackbox.utils.compat.AccountSettingsCompat;

/**
 * Created by Milk on 4/8/21.
 * * ∧＿∧
 * (`･ω･∥
 * 丶　つ０
 * しーＪ
 * 此处无Bug
 */
public class ContentProviderStub extends ClassInvocationStub implements BContentProvider {
    public static final String TAG = "ContentProviderStub";
    private IInterface mBase;
    private String mAppPkg;
    private boolean mVirtualProvider;

    public IInterface wrapperVirtual(IInterface contentProviderProxy, String appPkg) {
        mVirtualProvider = true;
        return wrapper(contentProviderProxy, appPkg);
    }

    public IInterface wrapper(final IInterface contentProviderProxy, final String appPkg) {
        mBase = contentProviderProxy;
        mAppPkg = appPkg;
        injectHook();
        return (IInterface) getProxyInvocation();
    }

    @Override
    protected Object getWho() {
        return mBase;
    }

    @Override
    protected void inject(Object baseInvocation, Object proxyInvocation) {

    }

    @Override
    protected void onBindMethod() {

    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        if ("asBinder".equals(method.getName())) {
            return method.invoke(mBase, args);
        }
        if (!mVirtualProvider) {
            Bundle accountSetting = AccountSettingsCompat.call(method, args);
            if (accountSetting != null) return accountSetting;
        }
        if (args != null && args.length > 0) {
            Object arg = args[0];
            if (arg instanceof String) {
                args[0] = mAppPkg;
            } else if (arg != null && "android.content.AttributionSource".equals(arg.getClass().getName())) {
                // A virtual provider sees the virtual calling uid through BinderHook.
                // Real providers validate the host identity instead. Do not mutate the
                // source cached on Context: the next call may cross the other boundary.
                int uid = mVirtualProvider || !BuildCompat.isUpsideDownCake()
                        ? BActivityThread.getBUid() : BlackBoxCore.getHostUid();
                String packageName = mVirtualProvider ? mAppPkg : BlackBoxCore.getHostPkg();
                args[0] = AttributionSourceCompat.withIdentity(arg, packageName, uid);
            }
        }
        try {
            return method.invoke(mBase, args);
        } catch (Throwable e) {
            throw e.getCause();
        }
    }

    @Override
    public boolean isBadEnv() {
        return false;
    }
}
