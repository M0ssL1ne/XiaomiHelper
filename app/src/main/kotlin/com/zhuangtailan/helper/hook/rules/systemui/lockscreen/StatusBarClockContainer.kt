/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of XiaomiHelper project
 * Copyright (C) 2026 HowieHChen, howie.dev@outlook.com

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

package com.zhuangtailan.helper.hook.rules.systemui.lockscreen

import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.zhuangtailan.helper.data.preference.Preferences
import com.zhuangtailan.helper.hook.base.StaticHooker
import com.zhuangtailan.helper.hook.rules.systemui.compat.CommonClassUtils.clzMiuiKeyguardStatusBarView
import com.zhuangtailan.helper.hook.utils.RemotePreferences.get
import com.zhuangtailan.helper.hook.utils.toTyped

object StatusBarClockContainer : StaticHooker() {
    override fun onInit() {
        updateSelfState(Preferences.SystemUI.LockScreen.KEEP_START_CONTAINER.get())
    }

    override fun onHook() {
        clzMiuiKeyguardStatusBarView?.apply {
            resolve().optional().firstMethodOrNull {
                name = "animateClockContainer"
            }?.hook {
                result(null)
            }
            resolve().optional().firstMethodOrNull {
                name = "animateKeyguardLeftSideContainer"
            }?.hook {
                result(null)
            }
            // HyperOS 4 把时钟容器的显隐动画并进了 animateViewFadeIn / animateViewFadeOut(View)，
            // animateClockContainer 已经不存在。只拦 mKeyguardClock，运营商和闹钟的动画照常。
            val fldKeyguardClock = resolve().optional(true).firstFieldOrNull {
                name = "mKeyguardClock"
            }?.toTyped<Any>()
            listOf("animateViewFadeOut", "animateViewFadeIn").forEach { methodName ->
                resolve().optional().firstMethodOrNull {
                    name = methodName
                }?.hook {
                    runCatching {
                        val target = getArg(0)
                        val clock = fldKeyguardClock?.get(thisObject)
                        if (clock != null && clock === target) {
                            return@hook result(null)
                        }
                    }
                    result(proceed())
                }
            }
        }
    }
}