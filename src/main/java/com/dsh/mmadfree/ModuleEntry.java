package com.dsh.mmadfree;

import android.app.Activity;
import android.util.Log;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam;

/**
 * 萌喵漫画·广告跳过（libxposed API 102）
 *
 * 适用：萌喵漫画 com.documenterltg.app.krl 2.6.8（versionCode 114）
 *
 * 行为：
 *   1. 认到广告页后先等应用自己的起播回调 onRewardedVideoAdPlayStart（最多 1.2 秒）；
 *   2. 起播确认后 300ms 触发 TopOn adapter 自身的 onReward()，走 SDK 原上报链路；
 *   3. 再 500ms 结束广告页。
 *
 * 要点：萌喵漫画套有娜迦 SecShell，真实 dex 运行时才解密，因此钩子不在
 * onPackageLoaded 装，而是等第一次 Activity.onResume 后，用该 Activity 的
 * ClassLoader 重试安装（最多约 16 秒）。
 *
 * Release 版不含任何调试回传（无剪贴板写入、无 Toast 捕获、无弹窗），
 * 只通过框架 log() 留痕，可在 LSPosed 日志页查看 TAG=MMAdFree。
 */
public final class ModuleEntry extends XposedModule {

    private static final String TAG = "MMAdFree";
    private static final String TARGET = "com.documenterltg.app.krl";
    private static final String APP_CODE = "com.starapp.";
    private static final String BUILD = "2.6.8";

    /** 起播确认 → 触发奖励 */
    private static final long REWARD_DELAY_MS = 300L;
    /** 广告页出现后等起播回调的上限 */
    private static final long PLAYSTART_WAIT_MS = 1200L;
    /** 触发奖励 → 关闭广告页 */
    private static final long CLOSE_DELAY_MS = 500L;
    /** 装钩子重试间隔与次数（400ms × 40 ≈ 16s） */
    private static final long ARM_RETRY_MS = 400L;
    private static final int ARM_RETRIES = 40;

    private volatile Activity topActivity;
    private volatile Object adapterListener;
    private volatile boolean armed;
    private volatile long playStartAt;
    private final Set<Activity> handled = Collections.newSetFromMap(new IdentityHashMap<Activity, Boolean>());

    @Override
    public void onPackageLoaded(PackageLoadedParam param) {
        if (!TARGET.equals(param.getPackageName())) return;
        log(Log.INFO, TAG, "loaded " + BUILD + " api=" + getApiVersion());
        try {
            hookActivity();
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "activity hook failed: " + t);
        }
    }

    /** 主触发点：系统类，任何时候都能挂上，不受加固影响。 */
    private void hookActivity() throws Throwable {
        Method onResume = Activity.class.getDeclaredMethod("onResume");
        hook(onResume).setPriority(XposedInterface.PRIORITY_DEFAULT).intercept(new XposedInterface.Hooker() {
            @Override
            public Object intercept(XposedInterface.Chain chain) throws Throwable {
                Object result = chain.proceed();
                Object self = chain.getThisObject();
                if (!(self instanceof Activity)) return result;
                Activity a = (Activity) self;
                topActivity = a;
                if (!armed) {
                    armed = true;
                    startArmer(a.getClassLoader());
                }
                if (isAdPage(a.getClass().getName())) onAdPage(a);
                return result;
            }
        });
    }

    /** 等应用把真实 dex 解出来，用 Activity 的 ClassLoader 反复尝试装 SDK 钩子。 */
    private void startArmer(final ClassLoader cl) {
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                Throwable last = null;
                for (int i = 0; i < ARM_RETRIES; i++) {
                    try {
                        hookAdapter(cl);
                        hookVendor(cl);
                        log(Log.INFO, TAG, "armed");
                        return;
                    } catch (Throwable e) {
                        last = e;
                        sleep(ARM_RETRY_MS);
                    }
                }
                log(Log.ERROR, TAG, "arm failed: " + (last == null ? "?" : last.toString()));
            }
        }, "mmadfree-arm");
        t.setDaemon(true);
        t.start();
    }

    /** TopOn 聚合层 adapter 的奖励入口，实例留着手动触发。 */
    private void hookAdapter(ClassLoader cl) throws Throwable {
        Class<?> adapterCls = Class.forName("com.anythink.rewardvideo.a.e", false, cl);
        for (final Constructor<?> ctor : adapterCls.getDeclaredConstructors()) {
            hook(ctor).setPriority(XposedInterface.PRIORITY_DEFAULT).intercept(new XposedInterface.Hooker() {
                @Override
                public Object intercept(XposedInterface.Chain chain) throws Throwable {
                    Object result = chain.proceed();
                    adapterListener = chain.getThisObject();
                    return result;
                }
            });
        }
    }

    /** 应用自己的起播回调：记录时间，并保证广告页一旦出现就进入处理。 */
    private void hookVendor(ClassLoader cl) throws Throwable {
        Class<?> adInfo = Class.forName("com.anythink.core.api.ATAdInfo", false, cl);
        Class<?> vendor = Class.forName("com.starapp.mccms.ads.TakuRewardAd$VendorListener", false, cl);
        Method playStart = vendor.getDeclaredMethod("onRewardedVideoAdPlayStart", adInfo);
        hook(playStart).setPriority(XposedInterface.PRIORITY_DEFAULT).intercept(new XposedInterface.Hooker() {
            @Override
            public Object intercept(XposedInterface.Chain chain) throws Throwable {
                Object result = chain.proceed();
                playStartAt = System.currentTimeMillis();
                Activity a = topActivity;
                if (a != null && isAdPage(a.getClass().getName())) onAdPage(a);
                return result;
            }
        });
    }

    private void onAdPage(final Activity a) {
        if (!handled.add(a)) return;
        log(Log.INFO, TAG, "ad page: " + a.getClass().getSimpleName());
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                long start = System.currentTimeMillis();
                boolean seen = start - playStartAt < 1500L;
                long end = start + PLAYSTART_WAIT_MS;
                while (!seen && System.currentTimeMillis() < end) {
                    sleep(50L);
                    seen = playStartAt >= start;
                }
                if (!seen) log(Log.WARN, TAG, "playStart timeout, fallback fire");
                sleep(REWARD_DELAY_MS);
                fireReward();
                sleep(CLOSE_DELAY_MS);
                finish(a);
            }
        }, "mmadfree-ad");
        t.setDaemon(true);
        t.start();
    }

    private void fireReward() {
        Object listener = adapterListener;
        if (listener == null) {
            log(Log.WARN, TAG, "no adapter listener, skip reward");
            return;
        }
        try {
            listener.getClass().getMethod("onReward").invoke(listener);
            log(Log.INFO, TAG, "reward fired");
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "reward failed: " + t);
        }
    }

    private void finish(final Activity a) {
        try {
            a.runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        a.finish();
                        log(Log.INFO, TAG, "ad closed");
                    } catch (Throwable t) {
                        log(Log.ERROR, TAG, "finish failed: " + t);
                    }
                }
            });
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "finish dispatch failed: " + t);
        }
    }

    /** 既不属于应用、也不是系统页面，就当广告页处理。 */
    private static boolean isAdPage(String name) {
        if (name == null) return false;
        if (name.startsWith(APP_CODE) || name.startsWith(TARGET)) return false;
        if (name.startsWith("android.") || name.startsWith("com.android.")) return false;
        return true;
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (Throwable ignored) {
        }
    }
}
