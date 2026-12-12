/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of XiaomiHelper project
 * Copyright (C) 2025 HowieHChen, howie.dev@outlook.com

 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * any later version.

 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.

 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package com.zhuangtailan.helper.hook.rules.systemui.statusbar

import android.telephony.SubscriptionManager
import android.view.View
import android.view.ViewGroup
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.zhuangtailan.helper.data.preference.Preferences
import com.zhuangtailan.helper.hook.base.StaticHooker
import com.zhuangtailan.helper.hook.rules.systemui.compat.CommonClassUtils.clzCoroutineScope
import com.zhuangtailan.helper.hook.rules.systemui.compat.CommonClassUtils.readonlyStateFlowFalse
import com.zhuangtailan.helper.hook.rules.systemui.compat.FlowCompat.cancelJob
import com.zhuangtailan.helper.hook.rules.systemui.compat.FlowCompat.combineFlows
import com.zhuangtailan.helper.hook.rules.systemui.compat.MutableStateFlowCompat
import com.zhuangtailan.helper.hook.rules.systemui.compat.ReadonlyStateFlowCompat
import com.zhuangtailan.helper.hook.utils.HostExecutor
import com.zhuangtailan.helper.hook.utils.RemotePreferences.get
import com.zhuangtailan.helper.hook.utils.RemotePreferences.lazyGet
import com.zhuangtailan.helper.hook.utils.d
import com.zhuangtailan.helper.hook.utils.e
import com.zhuangtailan.helper.hook.utils.extraOf
import com.zhuangtailan.helper.hook.utils.toTyped
import com.zhuangtailan.helper.utils.MLog
import java.util.concurrent.ConcurrentHashMap

object HideCellularIcon : StaticHooker() {
    private var Any.defDataSubIdFlow by extraOf<Any>("KEY_DEF_DATA_CONFIG_FLOW")

    private val enableStackedMobile by Preferences.SystemUI.StatusBar.StackedMobile.ENABLED.lazyGet()
    private val hideSimAuto by lazy {
        Preferences.SystemUI.StatusBar.IconDetail.HIDE_SIM_AUTO.get() && !enableStackedMobile
    }
    private val hideSimOne by lazy {
        Preferences.SystemUI.StatusBar.IconDetail.HIDE_SIM_ONE.get() || enableStackedMobile
    }
    private val hideSimTwo by lazy {
        Preferences.SystemUI.StatusBar.IconDetail.HIDE_SIM_TWO.get() || enableStackedMobile
    }

    private val hideSimJobMap = ConcurrentHashMap<Int, List<Any?>>()

    override fun onInit() {
        updateSelfState(hideSimAuto || hideSimOne || hideSimTwo)
    }

    override fun onHook() {
        val clzMobileIconInteractor = "com.android.systemui.statusbar.pipeline.mobile.domain.interactor.MobileIconInteractor".toClassOrNull()
        if (hideSimAuto) {
            "com.android.systemui.statusbar.pipeline.mobile.domain.interactor.MobileIconsInteractorImpl".toClassOrNull()?.apply {
                val defaultDataSubId = resolve().firstFieldOrNull {
                    name = "defaultDataSubId"
                }?.toTyped<Any>()
                resolve().firstMethodOrNull {
                    name = "getMobileConnectionInteractorForSubId"
                }?.hook {
                    val mobileIconInteractor = proceed()
                    val defaultDataSubIdFlow = defaultDataSubId?.get(thisObject)
                    mobileIconInteractor.defDataSubIdFlow = defaultDataSubIdFlow
                    result(mobileIconInteractor)
                }
            }
        }
        // 隐藏系统单卡改走「block list」这条正道（见 IconManager）：
        // HyperOS 4 的状态栏由 HomeStatusBarIconBlockListInteractor 决定哪些 slot 不建视图，
        // 在这里锁 isVisible / 直接 GONE view 都会被它内部的 flow 回写覆盖，白费力气。
        //
        // 但 block list 只能让图标本体不建视图，OS4 的原生单卡还会留下一个「网络类型文字」
        //（就是那个飘到很左边的 5G），它来自 MiuiMobileIconVMImpl.showName 这个 StateFlow。
        // 这里直接把这个 flow 的值抹空——不改返回对象，避免类型转换出事故。
        if (enableStackedMobile) {
            // OS4 上原生单卡视图被 block 之后，它的「网络类型文字」还会单独留下来
            //（就是那枚飘在状态栏中间的小 5G）。它是 MobileTypeDrawable 这个 Drawable 画的，
            // 直接掐掉它的 draw()，模块自己那套（画进 bitmap）不受影响。
            val clzMobileTypeDrawable = "com.miui.systemui.statusbar.views.MobileTypeDrawable".toClassOrNull()
            val fldMobileType = clzMobileTypeDrawable?.resolve()?.firstFieldOrNull {
                name = "mMobileType"
            }?.toTyped<String>()
            val logged = java.util.concurrent.atomic.AtomicBoolean(false)
            val ok = clzMobileTypeDrawable?.resolve()?.firstMethodOrNull {
                name = "draw"
                parameterCount = 1
            }?.hook {
                if (logged.compareAndSet(false, true)) {
                    MLog.i { "diag HideCellular: skipTypeDraw hooked=${fldMobileType != null}" }
                }
                result(null)
            } != null
            MLog.i { "diag HideCellular: typeDrawHook=$ok" }

            // 锁屏那三个信号图标：keyguard 的 IconManager 走的是另一条链路，
            // 原生单卡 / 模块单卡槽位有时不会按 block list 被拦掉。这里双保险：
            // ① 系统每次刷新图标组之后 ② 容器每次新加子视图时，
            // 把这些槽位强制 setBlocked(true) + GONE。
            val nativeMobileSlots = setOf(
                "mobile", "demo_mobile", "mobile_1", "mobile_2",
            )
            // 模块自己的单卡槽位跟着「隐藏 SIM1 / SIM2」开关走（开堆叠时本来就是强制隐藏）
            val forceHideSlots = buildSet {
                addAll(nativeMobileSlots)
                if (hideSimOne) add("single_mobile_sim1")
                if (hideSimTwo) add("single_mobile_sim2")
            }
            val clzDisplayable = "com.android.systemui.statusbar.StatusIconDisplayable".toClassOrNull()
            val metGetSlot = clzDisplayable?.resolve()?.firstMethodOrNull {
                name = "getSlot"
            }?.toTyped<String>()
            val metSetBlocked = clzDisplayable?.resolve()?.firstMethodOrNull {
                name = "setBlocked"
            }?.toTyped<Unit>()
            val fldGroup = "com.android.systemui.statusbar.phone.ui.IconManager".toClassOrNull()
                ?.resolve()?.firstFieldOrNull {
                    name = "mGroup"
                }?.toTyped<ViewGroup>()
            val clzContainer = "com.android.systemui.statusbar.views.MiuiStatusIconContainer".toClassOrNull()
            // 光 GONE 是不够的：MiuiStatusIconContainer 的 onMeasure / onLayout 是自己写的，
            // 只认它内部的 ignoredSlots，被 GONE 的图标照样量宽度 —— 于是图标没了、位置还空着，
            // 更糟的是这段空白会吃掉宽度预算，把模块的堆叠图标挤出去（underflow）。
            // 所以要把槽位塞进 ignoredSlots，容器才会彻底跳过它们。
            val fldIgnoredSlots = clzContainer?.resolve()?.firstFieldOrNull {
                name = "ignoredSlots"
            }?.toTyped<List<String>>()
            val metAddIgnoredSlots = clzContainer?.resolve()?.firstMethodOrNull {
                name = "addIgnoredSlots"
            }?.toTyped<Unit>()
            val refreshLogCount = java.util.concurrent.atomic.AtomicInteger(0)
            val ensureIgnored: (ViewGroup?) -> Unit = { group ->
                if (group != null && clzContainer?.isInstance(group) == true) {
                    val current = runCatching { fldIgnoredSlots?.get(group) }.getOrNull()
                    if (current != null && forceHideSlots.any { !current.contains(it) }) {
                        runCatching { metAddIgnoredSlots?.invoke(group, forceHideSlots.toList()) }
                        if (refreshLogCount.getAndIncrement() < 6) {
                            MLog.i { "diag ignoreSlots applied before=$current after=$forceHideSlots" }
                        }
                    }
                }
            }
            val forceBlock: (ViewGroup?) -> Unit = { group ->
                if (group != null) {
                    ensureIgnored(group)
                    val slotList = mutableListOf<String>()
                    for (i in 0 until group.childCount) {
                        val child = group.getChildAt(i) ?: continue
                        if (clzDisplayable?.isInstance(child) != true) continue
                        val slot = runCatching { metGetSlot?.invoke(child) }.getOrNull()
                        slotList.add(slot ?: "?")
                        if (slot in forceHideSlots) {
                            runCatching { metSetBlocked?.invoke(child, true) }
                            runCatching { child.visibility = View.GONE }
                        }
                    }
                    if (refreshLogCount.get() < 6) {
                        MLog.i { "diag forceBlock group=${group.javaClass.simpleName} children=$slotList" }
                    }
                }
            }
            val okRefresh = "com.android.systemui.statusbar.phone.ui.StatusBarIconControllerImpl".toClassOrNull()
                ?.resolve()?.firstMethodOrNull {
                    name = "refreshIconGroup"
                }?.hook {
                    val ori = proceed()
                    val iconManager = getArg(0)
                    val group = runCatching { fldGroup?.get(iconManager) as? ViewGroup }.getOrNull()
                    forceBlock(group)
                    result(ori)
                } != null
            // 光在 addView / refresh 时压一次是不够的：锁屏那条链路会在之后用状态回调
            // 把 setBlocked(false) 和 visibility=VISIBLE 再写回去。所以直接在容器的
            // measure / layout / addView 三个入口持续压制，保证最后一帧是我们说了算。
            val hookedMethods = mutableListOf<String>()
            listOf("onMeasure", "onLayout", "onViewAdded").forEach { methodName ->
                val ok = clzContainer?.resolve()?.firstMethodOrNull {
                    name = methodName
                }?.hook {
                    val ori = proceed()
                    forceBlock(thisObject as? ViewGroup)
                    result(ori)
                } != null
                if (ok) hookedMethods.add(methodName)
            }
            MLog.i { "diag forceBlock refresh=$okRefresh container=${clzContainer != null} methods=$hookedMethods displayable=${clzDisplayable != null} group=${fldGroup != null}" }
        }
        "com.android.systemui.statusbar.pipeline.mobile.ui.viewmodel.MobileIconViewModel".toClassOrNull()?.apply {
            val subscriptionId = resolve().firstFieldOrNull {
                name = "subscriptionId"
            }?.toTyped<Int>()
            val isVisible = resolve().firstFieldOrNull {
                name = "isVisible"
            }?.toTyped<Any>()
            MLog.i { "diag HideCellular: subIdField=${subscriptionId != null} isVisibleField=${isVisible != null} ctors=${declaredConstructors.size} stack=$enableStackedMobile one=$hideSimOne two=$hideSimTwo" }
            declaredConstructors.forEach { c ->
                MLog.i { "diag hideCellular ctor " + c.parameterTypes.joinToString(",", "(", ")") { it.simpleName } + " synthetic=" + c.isSynthetic }
            }
            // HyperOS 4 上这个 ViewModel 的反射构造器列表是空的（拿不到任何 <init>），
            // 所以改成 hook isVisible() 取值器：每次读取时决定返回原值还是「永远不可见」。
            resolve().firstMethodOrNull {
                name = "isVisible"
                parameterCount = 0
            }?.hook {
                    val ori = proceed()
                    val subId = subscriptionId?.get(thisObject)
                    val slotIndex = subId?.let { SubscriptionManager.getSlotIndex(it) }
                    MLog.i { "diag HideCellular ctor fired: subId=$subId slot=$slotIndex" }
                    hideSimJobMap.remove(subId)?.forEach {
                        cancelJob(it)
                    }
                    if (enableStackedMobile) {
                        MLog.i { "diag HideCellular hide slot=$slotIndex viaGetter" }
                        return@hook result(readonlyStateFlowFalse)
                    } else if (hideSimAuto && subId != null) {
                    val coroutineScope = args.firstOrNull { clzCoroutineScope?.isInstance(it) == true } ?: return@hook result(ori)
                    val mobileIconInteractor = args.firstOrNull { clzMobileIconInteractor?.isInstance(it) == true } ?: return@hook result(ori)
                    val defaultDataSubIdFlow = mobileIconInteractor.defDataSubIdFlow?.let {
                        ReadonlyStateFlowCompat<Int?>().of(it)
                    } ?: return@hook result(ori)
                    val oriVisibleFlow = isVisible?.get(thisObject)?.let {
                        ReadonlyStateFlowCompat<Boolean>().of(it)
                    } ?: return@hook result(ori)
                    val proxyStateFlow = MutableStateFlowCompat(false)
                    val jobs = combineFlows(
                        coroutineScope,
                        oriVisibleFlow,
                        false,
                        defaultDataSubIdFlow,
                        -1,
                        proxyStateFlow
                    ) { a, b ->
                        return@combineFlows a && (b == subId)
                    }
                    hideSimJobMap[subId] = jobs
                    isVisible.set(thisObject, proxyStateFlow.toReadonlyStateFlow())
                } else if ((slotIndex == 0 && hideSimOne) || (slotIndex == 1 && hideSimTwo)) {
                    isVisible?.set(thisObject, readonlyStateFlowFalse)
                } else if (slotIndex == -1 && (hideSimOne || hideSimTwo)) {
                    val coroutineScope = args.firstOrNull { clzCoroutineScope?.isInstance(it) == true } ?: return@hook result(ori)
                    val oriVisibleFlow = isVisible?.get(thisObject)?.let {
                        ReadonlyStateFlowCompat<Boolean>().of(it)
                    } ?: return@hook result(ori)
                    val slotIndexCheckFlow = MutableStateFlowCompat(false)
                    val proxyStateFlow = MutableStateFlowCompat(false)
                    val jobs = combineFlows(
                        coroutineScope,
                        oriVisibleFlow,
                        false,
                        slotIndexCheckFlow,
                        false,
                        proxyStateFlow
                    ) { a, b ->
                        return@combineFlows a && b
                    }
                    hideSimJobMap[subId] = jobs
                    isVisible.set(thisObject, proxyStateFlow.toReadonlyStateFlow())
                    HostExecutor.execute(
                        tag = "CheckSlotIndex_${subId}",
                        backgroundTask = {
                            var slot = -1
                            var currentDelayMs = 200L
                            val maxRetries = 8

                            for (i in 0 until maxRetries) {
                                try {
                                    Thread.sleep(currentDelayMs)
                                } catch (t: InterruptedException) {
                                    e(t) { "Canceled!" }
                                    Thread.currentThread().interrupt()
                                    return@execute -1
                                }

                                slot = SubscriptionManager.getSlotIndex(subId)

                                if (slot != -1) {
                                    d { "MobileIconViewModel: Slot resolved! subId=$subId, slotIndex=$slot, attempts=${i + 1}" }
                                    break
                                }
                                currentDelayMs *= 2
                            }

                            return@execute slot
                        },
                        runOnMain = true,
                        onResult = { slot ->
                            val shouldHide = (slot == 0 && hideSimOne) || (slot == 1 && hideSimTwo)
                            if (!shouldHide) {
                                slotIndexCheckFlow.setValue(true)
                            }
                        }
                    )
                }
                result(ori)
            }
        }
    }
}
