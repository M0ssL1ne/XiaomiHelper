package com.zhuangtailan.helper.hook

import com.zhuangtailan.helper.data.Scope
import com.zhuangtailan.helper.data.preference.Preferences
import com.zhuangtailan.helper.hook.base.BaseHooker
import com.zhuangtailan.helper.hook.base.CleanupFailures
import com.zhuangtailan.helper.hook.base.HookParam
import com.zhuangtailan.helper.hook.base.HookSession
import com.zhuangtailan.helper.hook.scopes.SystemUI
import com.zhuangtailan.helper.hook.scopes.SystemUIPlugin
import com.zhuangtailan.helper.hook.utils.HostExecutor
import com.zhuangtailan.helper.hook.utils.RemotePreferences
import com.zhuangtailan.helper.hook.utils.RemotePreferences.get
import com.zhuangtailan.helper.hook.utils.RemotePreferences.observe
import com.zhuangtailan.helper.utils.MLog
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface

class HookEntry : XposedModule() {
    private var isModuleEnabled: Boolean = true
    private lateinit var session: HookSession
    private lateinit var processName: String
    private var isSystemServer: Boolean = false

    override fun onModuleLoaded(param: XposedModuleInterface.ModuleLoadedParam) {
        initializeGeneration(param)
    }

    private fun initializeGeneration(param: XposedModuleInterface.ModuleLoadedParam) {
        // 冷启动与新代共用初始化；热重载不会自动重放 onModuleLoaded，不能只在那个回调里准备服务。
        processName = param.processName
        isSystemServer = param.isSystemServer
        MLog.init(this)
        session = HookSession(this)
        RemotePreferences.init(this)
        Preferences.Module.DEBUG.observe {
            MLog.isDebugEnabled = it
        }
        isModuleEnabled = Preferences.Module.MODULE_ENABLED.get()
        MLog.i { "module loaded: process=$processName enabled=$isModuleEnabled" }
    }

    override fun onPackageLoaded(param: XposedModuleInterface.PackageLoadedParam) {
        val hookParam = HookParam(
            processName = processName,
            packageName = param.packageName,
            isSystemServer = isSystemServer,
            isFirstPackage = param.isFirstPackage,
            isPackageReady = false,
            appInfo = param.applicationInfo
        )
        val host = HookSession.HostRecord(param.packageName, param.defaultClassLoader, hookParam)
        // 无论业务是否启用都先占位。DexKit 创建包上下文可能重入此回调，不能重复绑定或覆盖宿主。
        if (!session.recordHost(host)) return
        MLog.i { "package loaded: ${param.packageName} enabled=$isModuleEnabled" }
        if (isModuleEnabled) getHookerByPackageName(param.packageName)?.let { root ->
            try {
                session.attachRoot(root, host)
                MLog.i { "root attached: ${param.packageName} -> ${root.hookerName}" }
            } catch (failure: Throwable) {
                MLog.e(MLog.DEFAULT_TAG, failure) { "root attach failed: ${param.packageName} -> ${root.hookerName}" }
            }
        }
    }

    override fun onPackageReady(param: XposedModuleInterface.PackageReadyParam) {
        // Ready 提供经过 AppComponentFactory 处理的加载器；只更新记录，不重复安装 Loaded 阶段的规则。
        val updated = try {
            session.markHostReady(
                key = param.packageName,
                defaultClassLoader = param.defaultClassLoader,
                readyClassLoader = param.classLoader,
                isFirstPackage = param.isFirstPackage,
            )
        } catch (failure: Throwable) {
            MLog.e(MLog.DEFAULT_TAG, failure) { "mark ready failed: ${param.packageName}" }
            false
        }
        MLog.i { "package ready: ${param.packageName} updated=$updated" }
        if (updated) return
        // 部分框架对 preload 进程只派发 Ready 而不派发 Loaded，此时 hosts 里没有占位，
        // 规则树永远得不到挂载点；用 Ready 阶段的加载器补出宿主记录。
        val hookParam = HookParam(
            processName = processName,
            packageName = param.packageName,
            isSystemServer = isSystemServer,
            isFirstPackage = param.isFirstPackage,
            isPackageReady = true,
            appInfo = param.applicationInfo
        )
        val host = HookSession.HostRecord(param.packageName, param.defaultClassLoader, hookParam, param.classLoader)
        if (!session.recordHost(host)) return
        MLog.i { "host recorded at ready stage: ${param.packageName}" }
        if (isModuleEnabled) getHookerByPackageName(param.packageName)?.let { root ->
            try {
                session.attachRoot(root, host)
                MLog.i { "root attached (ready-only): ${param.packageName} -> ${root.hookerName}" }
            } catch (failure: Throwable) {
                MLog.e(MLog.DEFAULT_TAG, failure) { "root attach failed (ready-only): ${param.packageName}" }
            }
        }
    }

    override fun onHotReloading(param: XposedModuleInterface.HotReloadingParam): Boolean {
        // 在任何销毁动作之前拒绝未适配的节点，避免检查到一半时已有功能被停止。
        val blockers = session.reloadBlockers()
        if (blockers.isNotEmpty()) {
            MLog.w { "Hot reload requires hooker migration: ${blockers.joinToString()}" }
            return false
        }
        val failures = CleanupFailures()
        var accepted = false
        failures.attempt { accepted = session.retireForReload { param.setSavedInstanceState(it) } }
        if (!session.isActive) {
            // 一旦进入退役，即使节点清理失败也继续关闭公共服务；等待线程退出放在 Session 锁之外。
            failures.attempt { RemotePreferences.close() }
            failures.attempt { check(HostExecutor.shutdown()) { "Module worker threads did not terminate; restart target" } }
        }
        failures.throwIfAny()
        return accepted
    }

    override fun onHotReloaded(param: XposedModuleInterface.HotReloadedParam) {
        initializeGeneration(param)
        try {
            session.beginReload(param.savedInstanceState, param.oldHookHandles)
            // 包加载回调不会重放：使用保存的宿主记录和当前配置，主动重建本代的规则树。
            if (isModuleEnabled) session.recordedHosts().forEach { host ->
                getHookerByPackageName(host.param.packageName)?.let { session.attachRoot(it, host) }
            }
            session.finishReload()
        } catch (failure: Throwable) {
            // 不承诺业务事务回滚；重建失败时尽力清理新资源和旧残留，保留原始失败原因。
            val cleanup = CleanupFailures()
            cleanup.attempt { session.dispose() }
            cleanup.attempt { RemotePreferences.close() }
            cleanup.attempt { check(HostExecutor.shutdown()) { "Module worker threads did not terminate" } }
            try { cleanup.throwIfAny() } catch (t: Throwable) { failure.addSuppressed(t) }
            throw failure
        }
    }

    private fun getHookerByPackageName(pkg: String): BaseHooker? = when(pkg) {
        Scope.SYSTEM_UI -> SystemUI
        Scope.SYSTEM_UI_PLUGIN -> SystemUIPlugin
        else -> null
    }

}
