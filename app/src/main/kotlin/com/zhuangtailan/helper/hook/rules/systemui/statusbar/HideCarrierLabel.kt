/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of XiaomiHelper project
 * Copyright (C) 2025 HowieHChen, howie.dev@outlook.com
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

import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.zhuangtailan.helper.data.preference.Preferences
import com.zhuangtailan.helper.hook.base.StaticHooker
import com.zhuangtailan.helper.hook.utils.RemotePreferences.lazyGet
import com.zhuangtailan.helper.hook.utils.toTyped
import com.zhuangtailan.helper.utils.MLog

/**
 * 隐藏控制中心 / 锁屏的运营商文字。
 *
 * HyperOS 4 适配说明（重要，之前这里会让 SystemUI 无限崩溃）：
 *  - OS4 的回调签名是 `onCarrierTextChanged(int, String, int)`，而旧代码按 OS3 的签名
 *    往第 3 个参数（int）里塞 `""`，类型不匹配直接抛异常，SystemUI 起来就崩，
 *    表现为「开了开关就进不去桌面」。现在文本参数的下标按签名动态查找，绝不写死。
 *  - 旧代码靠 hook `MiuiCarrierTextLayout` 的双参构造器来标记「这是锁屏还是控制中心」，
 *    但 OS4 上这个类只剩单参构造器，标记永远失败，于是锁屏的开关会落到控制中心分支。
 *    现在直接读 `ControlCenterCarrierText.isKeyguardLayout`（布局 inflate 时由
 *    `setKeyguardLayout()` 写入）和 `innerCarrierSlotId`（0 = 卡一，1 = 卡二）。
 *  - 整个 hook 体包在 runCatching 里：即便以后系统再改签名，也只会「不生效」，
 *    不会把 SystemUI 拖崩。
 */
object HideCarrierLabel : StaticHooker() {
    private val controlCenterHideSimOne by Preferences.SystemUI.ControlCenter.HIDE_CARRIER_ONE.lazyGet()
    private val controlCenterHideSimTwo by Preferences.SystemUI.ControlCenter.HIDE_CARRIER_TWO.lazyGet()
    private val controlCenterHideCarrierHD by Preferences.SystemUI.ControlCenter.HIDE_CARRIER_HD.lazyGet()
    private val lockscreenHideSimOne by Preferences.SystemUI.LockScreen.HIDE_CARRIER_ONE.lazyGet()
    private val lockscreenHideSimTwo by Preferences.SystemUI.LockScreen.HIDE_CARRIER_TWO.lazyGet()

    private val clzControlCenterCarrierText by "com.android.systemui.controlcenter.shade.ControlCenterCarrierText".lazyClassOrNull()

    private val needCarrierHook: Boolean
        get() = controlCenterHideSimOne || controlCenterHideSimTwo ||
            lockscreenHideSimOne || lockscreenHideSimTwo

    override fun onInit() {
        updateSelfState(controlCenterHideCarrierHD || needCarrierHook)
    }

    override fun onHook() {
        if (controlCenterHideCarrierHD) {
            clzControlCenterCarrierText?.apply {
                resolve().firstMethodOrNull {
                    name = "updateHDText"
                }?.hook {
                    val newArgs = runCatching {
                        val copy = args.toTypedArray()
                        if (copy.size >= 2) {
                            copy[0] = false // hd
                            copy[1] = false // plus
                        }
                        copy
                    }.getOrNull()
                    if (newArgs != null) result(proceed(newArgs)) else result(proceed())
                }
            }
        }
        if (needCarrierHook) {
            val clzCarrierText = "com.android.systemui.controlcenter.shade.ControlCenterCarrierText".toClassOrNull()
            val fldIsKeyguard = clzCarrierText?.resolve()?.firstFieldOrNull {
                name = "isKeyguardLayout"
            }?.toTyped<Boolean>()
            val fldSlotId = clzCarrierText?.resolve()?.firstFieldOrNull {
                name = "innerCarrierSlotId"
            }?.toTyped<Int>()
            val clzCallback = $$"com.android.systemui.controlcenter.shade.ControlCenterCarrierText$mCarrierTextCallback$1".toClassOrNull()
            val fldOuter = clzCallback?.resolve()?.firstFieldOrNull {
                name = "this$0"
            }?.toTyped<Any>()
            // 文本参数的下标按真实签名找：OS4 是 (int, String, int) -> 1；旧系统是别的排法。
            val textIndex = clzCallback?.declaredMethods
                ?.firstOrNull { it.name == "onCarrierTextChanged" }
                ?.parameterTypes
                ?.indexOfFirst { it == String::class.java } ?: -1
            val hooked = clzCallback?.resolve()?.firstMethodOrNull {
                name = "onCarrierTextChanged"
            }?.hook {
                val newArgs = runCatching {
                    val outer = fldOuter?.get(thisObject)
                    val isKeyguard = fldIsKeyguard?.get(outer) == true
                    val slot = fldSlotId?.get(outer) ?: -1
                    val hide = if (isKeyguard) {
                        (lockscreenHideSimOne && slot == 0) || (lockscreenHideSimTwo && slot == 1)
                    } else {
                        (controlCenterHideSimOne && slot == 0) || (controlCenterHideSimTwo && slot == 1)
                    }
                    if (hide && textIndex in args.indices) {
                        val copy = args.toTypedArray()
                        copy[textIndex] = ""
                        copy
                    } else {
                        null
                    }
                }.getOrNull()
                if (newArgs != null) result(proceed(newArgs)) else result(proceed())
            } != null
            MLog.i {
                "diag HideCarrierLabel: hooked=$hooked textIndex=$textIndex keyguardField=${fldIsKeyguard != null} " +
                    "slotField=${fldSlotId != null} cc=$controlCenterHideSimOne/$controlCenterHideSimTwo " +
                    "lock=$lockscreenHideSimOne/$lockscreenHideSimTwo"
            }
        }
    }
}
