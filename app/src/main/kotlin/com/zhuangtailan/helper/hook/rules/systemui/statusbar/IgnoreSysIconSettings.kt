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

import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.zhuangtailan.helper.data.preference.Preferences
import com.zhuangtailan.helper.hook.base.StaticHooker
import com.zhuangtailan.helper.hook.utils.RemotePreferences.get
import com.zhuangtailan.helper.hook.utils.RemotePreferences.lazyGet
import com.zhuangtailan.helper.hook.utils.toTyped

object IgnoreSysIconSettings : StaticHooker() {
    private val ignoreSystem by Preferences.SystemUI.StatusBar.IconTuner.IGNORE_SYS_SETTINGS.lazyGet()
    private val hidePrivacy by Preferences.SystemUI.StatusBar.IconTuner.HIDE_PRIVACY.lazyGet()
    private val showNetSpeed by lazy {
        Preferences.SystemUI.StatusBar.IconTuner.NET_SPEED.get() != 4
    }

    override fun onInit() {
        updateSelfState(ignoreSystem || hidePrivacy)
    }

    override fun onHook() {
        // HyperOS 4：StatusBarIconObserver 已经没有 isIconBlocked 了，dex 里只有
        //   loadStatusBarIcon():String   —— 读 Settings.System "status_bar_hide_icon_slot_name"
        //   statusBarIconShow:StateFlow  —— 唯一消费者是 MiuiPrivacyControllerImpl：
        //        mSettingPrivacy = !s.isEmpty() && s.split(",").contains("privacy")
        //        然后 updateDotVisibility()
        // 也就是说这个系统设置在 OS4 上只管「隐私图标」。所以：
        //   忽略系统隐藏设置 → 返回空串（mSettingPrivacy 恒为 false，隐私点不再被系统设置藏掉）
        //   隐藏隐私图标     → 返回 "privacy"（mSettingPrivacy 恒为 true，隐私点被藏掉）
        val clzObserver = "com.android.systemui.statusbar.policy.StatusBarIconObserver".toClassOrNull()
        if (clzObserver != null && (ignoreSystem || hidePrivacy)) {
            clzObserver.resolve().firstMethodOrNull {
                name = "loadStatusBarIcon"
            }?.hook {
                result(if (hidePrivacy) "privacy" else "")
            }
        }
        if (ignoreSystem) {
            "com.android.systemui.statusbar.policy.NetworkSpeedController".toClassOrNull()?.apply {
                val mShowNetworkSpeed = resolve().firstFieldOrNull {
                    name = "mShowNetworkSpeed"
                }?.toTyped<Boolean>()
                declaredConstructors.firstOrNull { !it.isSynthetic }?.hook {
                    val ori = proceed()
                    mShowNetworkSpeed?.set(thisObject, showNetSpeed)
                    result(ori)
                }
                resolve().firstMethodOrNull {
                    name {
                        it.contains("mupdateVisibility")
                    }
                }?.hook {
                    val networkSpeedController = getArg(0)
                    val tag = getArg(1) as? String
                    if (tag == "show" && networkSpeedController != null) {
                        mShowNetworkSpeed?.set(networkSpeedController, showNetSpeed)
                    }
                    result(proceed())
                }
            }
        }
    }
}