/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of XiaomiHelper project
 * Copyright (C) 2023 HowieHChen, howie.dev@outlook.com
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package com.zhuangtailan.helper.hook.rules.systemui.statusbar

import android.annotation.SuppressLint
import android.content.Context
import android.os.SystemClock
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.kavaref.condition.type.Modifiers
import com.zhuangtailan.helper.data.preference.Preferences
import com.zhuangtailan.helper.hook.base.StaticHooker
import com.zhuangtailan.helper.hook.utils.CommonGesture
import com.zhuangtailan.helper.hook.utils.RemotePreferences.get
import com.zhuangtailan.helper.hook.utils.extraOf
import com.zhuangtailan.helper.hook.utils.toTyped
import com.zhuangtailan.helper.utils.MLog

/**
 * 单击 / 双击状态栏空白区域触发动作。
 *
 * HyperOS 4 适配说明：
 *  - 链路本身是通的：`QuickSettingsControllerImpl.handleTouch()` 在触点位于状态栏高度内时会把事件
 *    喂给 `StatusBarLongPressGestureDetector`，它的 `onSingleTapConfirmed` / `onDoubleTapEvent`
 *    会调用 `StatusBarClickTool.invokeInputManager(boolean)`，所以 hook 这个方法就够了。
 *  - 真正让它「没反应」的是拿不到 Context：OS4 的 `SystemUIApplicationImpl` 已经没有 `sContext`
 *    静态字段，模块原来取 Context 的路直接返回 null，动作被静默丢弃；而备用的
 *    `ActivityThread.currentActivityThread()` 在 Android 17 上还会撞隐藏 API 限制。
 *    现在改为从 Application 实例 / 状态栏 View 上直接抓 Context 并缓存。
 *  - 开关改成「每次点击时读配置」，这样不用重启 SystemUI 也能切换手势。
 */
object StatusBarTapGesture : StaticHooker() {
    private var View.gestureDetector by extraOf<GestureDetector>("SIMPLE_GESTURE_DETRCTOR")

    private val doubleTapGesture: Int
        get() = Preferences.SystemUI.StatusBar.DOUBLE_TAP_GESTURE.get()
    private val singleTapGesture: Int
        get() = Preferences.SystemUI.StatusBar.SINGLE_TAP_GESTURE.get()

    private val clzStatusBarClickTool by "com.miui.systemui.statusbar.StatusBarClickTool".lazyClassOrNull()

    @Volatile
    private var cachedContext: Context? = null

    private val fldApplication by lazy {
        listOf(
            "com.android.systemui.application.impl.SystemUIApplicationImpl",
            "com.android.systemui.SystemUIApplication"
        ).firstNotNullOfOrNull { className ->
            className.toClassOrNull()?.resolve()?.firstFieldOrNull {
                name = "sContext"
                modifiers(Modifiers.STATIC)
            }?.toTyped<Context>()
        }
    }

    @SuppressLint("PrivateApi")
    private fun systemContext(): Context? {
        return try {
            val activityThread = Class.forName("android.app.ActivityThread")
            val current = activityThread.getMethod("currentActivityThread").invoke(null)
            activityThread.getMethod("getSystemContext").invoke(current) as? Context
        } catch (_: Throwable) {
            null
        }
    }

    private fun resolveContext(): Context? =
        cachedContext
            ?: (fldApplication?.get(null) as? Context)?.applicationContext
            ?: systemContext()

    override fun onInit() {
        // 始终挂载：手势开关在点击时才读，Context 也要提前缓存好。
        updateSelfState(true)
    }

    override fun onHook() {
        val contextSources = mutableListOf<String>()
        // Application 实例本身就是 Context，最稳
        val okApp = "com.android.systemui.application.impl.SystemUIApplicationImpl".toClassOrNull()
            ?.resolve()?.firstMethodOrNull {
                name = "onCreate"
                parameterCount = 0
            }?.hook {
                (thisObject as? Context)?.applicationContext?.let { cachedContext = it }
                result(proceed())
            } != null
        if (okApp) contextSources.add("application.onCreate")
        // 状态栏 View 的 context 兜底
        val okView = "com.android.systemui.statusbar.phone.MiuiPhoneStatusBarView".toClassOrNull()
            ?.resolve()?.firstMethodOrNull {
                name = "onFinishInflate"
            }?.hook {
                (thisObject as? View)?.context?.applicationContext?.let { cachedContext = it }
                result(proceed())
            } != null
        if (okView) contextSources.add("statusBarView.onFinishInflate")

        if (clzStatusBarClickTool != null) {
            var lastClickTime = 0L
            val hooked = "com.miui.systemui.statusbar.StatusBarClickTool".toClassOrNull()
                ?.resolve()?.firstMethodOrNull {
                    name = "invokeInputManager"
                }?.hook {
                    val isDoubleTap = runCatching { getArg(0) as? Boolean }.getOrNull() ?: false
                    val action = if (isDoubleTap) doubleTapGesture else singleTapGesture
                    if (action == 0) {
                        return@hook result(proceed())
                    }
                    val currentTime = SystemClock.elapsedRealtime()
                    if (currentTime - lastClickTime < 600L) {
                        return@hook result(null)
                    }
                    lastClickTime = currentTime
                    val context = resolveContext()
                    MLog.i { "diag tapGesture double=$isDoubleTap action=$action ctx=${context != null}" }
                    if (context != null) {
                        runCatching { CommonGesture.doAction(context, action) }
                    }
                    result(null)
                } != null
            MLog.i { "diag tapGesture: clickToolHooked=$hooked contextSources=$contextSources" }
        } else {
            val hooked = "com.android.systemui.statusbar.phone.MiuiPhoneStatusBarView".toClassOrNull()
                ?.resolve()?.firstMethodOrNull {
                    name = "onFinishInflate"
                }?.hook {
                    val view = thisObject as? ViewGroup
                    if (view != null && view.gestureDetector == null) {
                        val detector = GestureDetector(view.context, object : GestureDetector.SimpleOnGestureListener() {
                            override fun onDown(e: MotionEvent): Boolean {
                                return true
                            }

                            override fun onDoubleTap(e: MotionEvent): Boolean {
                                CommonGesture.doAction(view.context.applicationContext, doubleTapGesture)
                                return true
                            }

                            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                                CommonGesture.doAction(view.context.applicationContext, singleTapGesture)
                                return true
                            }
                        })
                        view.gestureDetector = detector
                        @SuppressLint("ClickableViewAccessibility")
                        view.setOnTouchListener { _, event ->
                            detector.onTouchEvent(event)
                            false
                        }
                    }
                    result(proceed())
                } != null
            MLog.i { "diag tapGesture: fallbackViewHooked=$hooked contextSources=$contextSources" }
        }
    }
}
